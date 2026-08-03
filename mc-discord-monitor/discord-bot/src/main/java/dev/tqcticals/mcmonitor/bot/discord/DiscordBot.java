package dev.tqcticals.mcmonitor.bot.discord;

import dev.tqcticals.mcmonitor.bot.BotConfig;
import dev.tqcticals.mcmonitor.bot.util.Redaction;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.entities.Activity;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.utils.ChunkingFilter;
import net.dv8tion.jda.api.utils.MemberCachePolicy;
import net.dv8tion.jda.api.utils.cache.CacheFlag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumSet;
import java.util.List;

/**
 * Owns the JDA connection and slash-command registration.
 *
 * <h2>Token handling</h2>
 * The token is read from an environment variable ({@code DISCORD_BOT_TOKEN} by default) and is
 * never written to the config file, never logged, and never echoed in an error message. If it is
 * missing the bot refuses to start with an instruction rather than a stack trace.
 *
 * <h2>Intents</h2>
 * Only {@link GatewayIntent#GUILD_MEMBERS} is requested, and only so role-based permission checks
 * work in servers where members are not cached. Message Content is deliberately <em>not</em>
 * requested: this bot reads slash commands, not conversations, and cannot see what people say in
 * your Discord server.
 */
public final class DiscordBot {

    private static final Logger LOG = LoggerFactory.getLogger(DiscordBot.class);

    /** Environment variable holding the bot token. */
    public static final String TOKEN_ENV = "DISCORD_BOT_TOKEN";

    private final BotConfig config;
    private final ListenerAdapter commandHandler;
    private JDA jda;

    public DiscordBot(BotConfig config, ListenerAdapter commandHandler) {
        this.config = config;
        this.commandHandler = commandHandler;
    }

    /**
     * Connects to Discord and blocks until the gateway is ready.
     *
     * @throws IllegalStateException if the token is absent
     * @throws InterruptedException  if interrupted while waiting for the gateway
     */
    public JDA start() throws InterruptedException {
        String token = System.getenv(TOKEN_ENV);
        if (token == null || token.isBlank()) {
            throw new IllegalStateException(
                    "The " + TOKEN_ENV + " environment variable is not set.\n"
                            + "Create a bot at https://discord.com/developers/applications, copy its token, and run:\n"
                            + "  export " + TOKEN_ENV + "='your-token-here'\n"
                            + "Never put the token in config.json.");
        }

        jda = JDABuilder.createLight(token, EnumSet.of(GatewayIntent.GUILD_MEMBERS))
                .setMemberCachePolicy(MemberCachePolicy.NONE)
                .setChunkingFilter(ChunkingFilter.NONE)
                .disableCache(EnumSet.allOf(CacheFlag.class))
                .setStatus(OnlineStatus.ONLINE)
                .setActivity(Activity.watching("a Minecraft client"))
                .addEventListeners(commandHandler)
                .build();

        jda.awaitReady();
        LOG.info("Connected to Discord as {}.", jda.getSelfUser().getName());
        registerCommands();
        return jda;
    }

    /**
     * Registers the slash commands.
     *
     * <p>Guild registration (via {@code discord.commandGuildIds}) applies within seconds, which is
     * what you want while setting up. Global registration can take up to an hour to propagate, so
     * it is only used when no guild ids are configured.
     */
    private void registerCommands() {
        List<net.dv8tion.jda.api.interactions.commands.build.CommandData> commands = SlashCommands.all();

        if (config.discord.commandGuildIds.isEmpty()) {
            jda.updateCommands().addCommands(commands).queue(
                    ok -> LOG.info("Registered {} global slash command(s). "
                            + "Global commands can take up to an hour to appear -- set "
                            + "discord.commandGuildIds in config.json for instant registration.", commands.size()),
                    err -> LOG.error("Failed to register global commands: {}",
                            Redaction.scrub(err.getMessage())));
            return;
        }

        for (String guildId : config.discord.commandGuildIds) {
            Guild guild = jda.getGuildById(guildId);
            if (guild == null) {
                LOG.warn("Cannot register commands in guild {} -- the bot is not a member of it.", guildId);
                continue;
            }
            guild.updateCommands().addCommands(commands).queue(
                    ok -> LOG.info("Registered {} slash command(s) in '{}'.", commands.size(), guild.getName()),
                    err -> LOG.error("Failed to register commands in {}: {}",
                            guildId, Redaction.scrub(err.getMessage())));
        }
    }

    public JDA jda() {
        return jda;
    }

    /** Closes the gateway connection cleanly. */
    public void shutdown() {
        if (jda == null) {
            return;
        }
        try {
            jda.shutdown();
            if (!jda.awaitShutdown(java.time.Duration.ofSeconds(10))) {
                jda.shutdownNow();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            jda.shutdownNow();
        }
    }
}
