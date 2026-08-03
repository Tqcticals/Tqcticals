package dev.tqcticals.mcmonitor.bot;

import dev.tqcticals.mcmonitor.bot.discord.AuditLogger;
import dev.tqcticals.mcmonitor.bot.discord.CommandHandler;
import dev.tqcticals.mcmonitor.bot.discord.DiscordBot;
import dev.tqcticals.mcmonitor.bot.discord.PermissionManager;
import dev.tqcticals.mcmonitor.bot.notify.ChatFilter;
import dev.tqcticals.mcmonitor.bot.notify.EventPublisher;
import dev.tqcticals.mcmonitor.bot.pairing.PairingManager;
import dev.tqcticals.mcmonitor.bot.state.ClientStateCache;
import dev.tqcticals.mcmonitor.bot.util.Redaction;
import dev.tqcticals.mcmonitor.bot.util.Secrets;
import dev.tqcticals.mcmonitor.bot.ws.MonitorServer;
import dev.tqcticals.mcmonitor.bot.ws.TlsFactory;
import net.dv8tion.jda.api.JDA;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Entry point. Wires the components together, starts both servers, and installs a shutdown hook.
 *
 * <h2>Startup order</h2>
 * <ol>
 *   <li>load config (creating a default file if missing);</li>
 *   <li>validate the security-critical settings and refuse to start on anything unsafe;</li>
 *   <li>load paired clients;</li>
 *   <li>start the WebSocket listener so a mod that is already running can reconnect immediately;</li>
 *   <li>connect to Discord and register commands.</li>
 * </ol>
 *
 * <p>The bot exits with a clear message rather than a stack trace for the two mistakes people
 * actually make: no token in the environment, and TLS disabled while listening on a public
 * interface.
 */
public final class Main {

    private static final Logger LOG = LoggerFactory.getLogger(Main.class);

    private Main() {
    }

    public static void main(String[] args) {
        Path configDir = Path.of(System.getProperty("mcmonitor.configDir", "config"));
        Path logDir = Path.of(System.getProperty("mcmonitor.logDir", "logs"));

        ConfigStore configStore = new ConfigStore(configDir.resolve("config.json"));
        BotConfig config;
        try {
            config = configStore.load();
        } catch (IOException ex) {
            fail("Could not read the configuration: " + ex.getMessage());
            return;
        }

        if (!validate(config, configStore)) {
            return;
        }

        PairingManager pairing = new PairingManager(
                configDir.resolve("clients.json"), config.server.pairingCodeTtlSeconds);
        try {
            pairing.load();
        } catch (IOException ex) {
            fail("Could not read paired clients: " + Redaction.scrub(ex.getMessage()));
            return;
        }
        Secrets.hardenDirectory(configDir);

        ClientStateCache cache = new ClientStateCache(config.chatFilter.historySize);
        ChatFilter chatFilter = new ChatFilter(config);
        EventPublisher publisher = new EventPublisher(configStore::get);
        AuditLogger audit = new AuditLogger(logDir.resolve("audit.log"), configStore::get);
        PermissionManager permissions = new PermissionManager(configStore::get);

        MonitorService service = new MonitorService(configStore, pairing, cache, chatFilter, publisher, audit);
        MonitorServer server = new MonitorServer(config, configStore::get, pairing, service);
        service.attachServer(server);

        // ---- WebSocket listener ---------------------------------------------------------------
        if (config.server.tlsEnabled) {
            try {
                TlsFactory.Tls tls = TlsFactory.build(config.server);
                server.enableTls(tls.context());
                LOG.info("TLS enabled. Certificate SHA-256 fingerprint:");
                LOG.info("    {}", tls.fingerprint());
                LOG.info("Put that value in the mod's serverFingerprintSha256 setting if you are using "
                        + "a self-signed certificate.");
            } catch (IOException ex) {
                fail("TLS setup failed: " + ex.getMessage());
                return;
            }
        } else {
            LOG.warn("TLS is DISABLED. This is only acceptable because the listener is bound to {}, "
                    + "which never leaves this machine.", config.server.bindHost);
        }

        try {
            server.start();
        } catch (RuntimeException ex) {
            fail("Could not start the WebSocket listener on " + config.server.bindHost + ":"
                    + config.server.port + " -- " + ex.getMessage()
                    + "\nIs another copy of the bot already running, or is the port in use?");
            return;
        }

        // ---- Discord ---------------------------------------------------------------------------
        CommandHandler commandHandler = new CommandHandler(configStore, service, permissions, audit);
        DiscordBot bot = new DiscordBot(config, commandHandler);
        JDA jda;
        try {
            jda = bot.start();
        } catch (IllegalStateException ex) {
            stopQuietly(server);
            fail(ex.getMessage());
            return;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            stopQuietly(server);
            fail("Interrupted while connecting to Discord.");
            return;
        } catch (RuntimeException ex) {
            stopQuietly(server);
            fail("Could not connect to Discord: " + Redaction.scrub(String.valueOf(ex.getMessage()))
                    + "\nCheck that the token is current and that this machine can reach discord.com.");
            return;
        }

        publisher.attach(jda);
        audit.attach(jda);
        audit.security("startup", "bot started, monitoring="
                + (config.monitoring.enabled ? "enabled" : "disabled"));

        // ---- housekeeping ----------------------------------------------------------------------
        ScheduledExecutorService housekeeping = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "mcmonitor-housekeeping");
            t.setDaemon(true);
            return t;
        });
        housekeeping.scheduleWithFixedDelay(() -> {
            try {
                service.housekeeping();
            } catch (RuntimeException ex) {
                LOG.warn("Housekeeping tick failed: {}", Redaction.scrub(String.valueOf(ex)));
            }
        }, 60, 60, TimeUnit.SECONDS);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOG.info("Shutting down...");
            housekeeping.shutdownNow();
            audit.security("shutdown", "bot stopping");
            stopQuietly(server);
            bot.shutdown();
        }, "mcmonitor-shutdown"));

        LOG.info("Ready. Monitoring is currently {}.", config.monitoring.enabled ? "ENABLED" : "disabled");
        if (pairing.all().isEmpty()) {
            LOG.info("No Minecraft client is paired yet. In Discord, run: /pair new");
        }
    }

    /**
     * Refuses to start on a configuration that would be unsafe or plainly broken.
     * Each failure explains the fix rather than just naming the problem.
     */
    private static boolean validate(BotConfig config, ConfigStore store) {
        if (config.discord.ownerUserId == null || !config.discord.ownerUserId.matches("\\d{5,25}")) {
            fail("discord.ownerUserId is not set in " + store.path().toAbsolutePath() + ".\n"
                    + "In Discord: Settings -> Advanced -> Developer Mode, then right-click your name -> "
                    + "Copy User ID, and paste it into that field.");
            return false;
        }
        if (!config.server.tlsEnabled && !TlsFactory.isLoopback(config.server.bindHost)) {
            fail("server.tlsEnabled is false but server.bindHost is '" + config.server.bindHost + "'.\n"
                    + "Without TLS the pairing exchange, chat and screenshots would cross the network in "
                    + "the clear. Either bind to 127.0.0.1, or enable TLS (see 'Enabling TLS' in the README).");
            return false;
        }
        if (config.server.tlsEnabled) {
            String password = System.getenv(config.server.keystorePasswordEnv);
            if (password == null || password.isEmpty()) {
                fail("server.tlsEnabled is true but the environment variable "
                        + config.server.keystorePasswordEnv + " is not set.\n"
                        + "It must hold the password of " + config.server.keystorePath + ".");
                return false;
            }
        }
        return true;
    }

    private static void stopQuietly(MonitorServer server) {
        try {
            server.stop(2000);
        } catch (Exception ignored) {
            // Shutting down anyway.
        }
    }

    /** Prints a human-readable failure to stderr and exits non-zero. */
    private static void fail(String message) {
        System.err.println();
        System.err.println("=== mcmonitor could not start ===");
        for (String line : message.split("\n")) {
            System.err.println("  " + line);
        }
        System.err.println();
        System.exit(1);
    }
}
