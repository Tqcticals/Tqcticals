package dev.tqcticals.mcmonitor.client;

import com.google.gson.JsonObject;
import dev.tqcticals.mcmonitor.client.collect.InventoryCollector;
import dev.tqcticals.mcmonitor.client.collect.ScreenshotService;
import dev.tqcticals.mcmonitor.client.collect.StatusCollector;
import dev.tqcticals.mcmonitor.client.collect.Versions;
import dev.tqcticals.mcmonitor.client.command.McMonitorCommand;
import dev.tqcticals.mcmonitor.client.config.ConfigManager;
import dev.tqcticals.mcmonitor.client.config.ModConfig;
import dev.tqcticals.mcmonitor.client.event.EventTracker;
import dev.tqcticals.mcmonitor.client.net.ConnectionListener;
import dev.tqcticals.mcmonitor.client.net.MonitorConnection;
import dev.tqcticals.mcmonitor.client.protocol.Envelope;
import dev.tqcticals.mcmonitor.client.protocol.Payloads;
import dev.tqcticals.mcmonitor.client.protocol.Protocol;
import dev.tqcticals.mcmonitor.client.ui.MonitorHud;
import dev.tqcticals.mcmonitor.client.ui.Notifier;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

/**
 * The mod entry point, and the only class that knows about both Minecraft and the network layer.
 *
 * <h2>Responsibilities</h2>
 * <ul>
 *   <li>load config, open the connection, register the in-game command and the HUD;</li>
 *   <li>drive the periodic status snapshot and the screenshot interval from the client tick;</li>
 *   <li>translate Fabric events (chat received, world joined, world left) into protocol messages;</li>
 *   <li>answer {@code cmd_request} frames from the bot.</li>
 * </ul>
 *
 * <h2>The monitoring switch</h2>
 * Monitoring is <em>off</em> until switched on from Discord, and every collection path checks
 * {@link #isMonitoringEnabled()} first. When it turns on, the player is told in chat and the HUD
 * indicator appears; the indicator cannot be hidden while it is on.
 *
 * <h2>Threading</h2>
 * All Minecraft state is read on the client thread. Network callbacks arrive on the connection's
 * own thread and immediately hop back via {@code client.execute}. Screenshot encoding runs on its
 * own worker so it never stalls a frame.
 */
public final class McMonitorClient implements ClientModInitializer, ConnectionListener {

    private static final Logger LOG = LoggerFactory.getLogger("mcmonitor");

    private final ConfigManager configManager = new ConfigManager();
    private final StatusCollector statusCollector = new StatusCollector();
    private final ScreenshotService screenshots = new ScreenshotService();

    private MonitorConnection connection;
    private EventTracker eventTracker;

    /** Server-side settings received at auth and refreshed by {@code config_push}. */
    private volatile boolean monitoringEnabled;
    private volatile int statusIntervalSeconds = 60;
    private volatile boolean serverScreenshotsEnabled;
    private volatile int screenshotIntervalSeconds;
    private volatile Payloads.Privacy serverPrivacy = new Payloads.Privacy();

    private long lastStatusSentMs;
    private long lastScreenshotMs;
    private long joinedWorldAtMs;
    private int tickCounter;

    @Override
    public void onInitializeClient() {
        ModConfig config = configManager.load();
        LOG.info("Minecraft client monitor loaded. Config: {}", configManager.configPath());

        connection = new MonitorConnection(configManager, this);
        eventTracker = new EventTracker(this::sendEvent);

        McMonitorCommand.register(this);
        registerHud();
        registerLifecycle();
        registerChat();

        if (config.enabled && config.hasServerUrl()) {
            connection.start();
        } else if (!config.hasServerUrl()) {
            LOG.info("No bot URL configured yet. Run /mcmonitor connect wss://host:port in game.");
        }
    }

    // ---- registration ------------------------------------------------------------------------

    private void registerHud() {
        MonitorHud hud = new MonitorHud(
                configManager::config,
                this::isMonitoringEnabled,
                () -> connection != null && connection.isAuthenticated(),
                this::areScreenshotsActive);
        // Minecraft 26.x replaced the old immediate-mode HUD hook: Fabric API no longer has
        // HudRenderCallback, and an overlay is instead a HudElement registered in the HUD element
        // list. addLast puts the indicator on top of every vanilla element, so nothing can cover it.
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(Versions.MOD_ID, "monitor_indicator"), hud);
    }

    private void registerLifecycle() {
        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            joinedWorldAtMs = System.currentTimeMillis();
            eventTracker.onJoinedServer(client, config(), isMonitoringEnabled());
            if (isMonitoringEnabled()) {
                Notifier.monitoringOn("Monitoring is active: this client is reporting status to Discord.");
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            eventTracker.onLeftServer(isMonitoringEnabled());
            joinedWorldAtMs = 0;
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            LOG.info("Game closing -- disconnecting from the bot.");
            screenshots.shutdown();
            if (connection != null) {
                connection.shutdown();
            }
        });
    }

    private void registerChat() {
        // Incoming player chat.
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) -> {
            if (!isMonitoringEnabled() || !Boolean.TRUE.equals(config().privacy.shareChat)) {
                return;
            }
            String senderName = sender != null ? sender.name() : null;
            sendChat(senderName, message, "player");
        });

        // System / server messages (join notices, command output, death messages).
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) {
                // Action-bar text is transient UI noise, not chat.
                return;
            }
            if (!isMonitoringEnabled() || !Boolean.TRUE.equals(config().privacy.shareChat)) {
                return;
            }
            sendChat(null, message, "system");
        });

        // Outgoing chat, off by default: this is the player's own typing.
        ClientSendMessageEvents.CHAT.register(message -> {
            if (!isMonitoringEnabled() || !Boolean.TRUE.equals(config().privacy.shareOutgoingChat)) {
                return;
            }
            Minecraft client = Minecraft.getInstance();
            String username = client.player == null ? "me" : client.player.getGameProfile().name();
            Payloads.Chat chat = new Payloads.Chat();
            chat.sender = username;
            chat.message = truncate(message);
            chat.kind = "outgoing";
            chat.timestamp = System.currentTimeMillis();
            chat.important = false;
            send(Protocol.CHAT, chat);
        });
    }

    // ---- tick --------------------------------------------------------------------------------

    private void onClientTick(Minecraft client) {
        if (connection == null || !connection.isAuthenticated()) {
            return;
        }
        eventTracker.tick(client, config(), isMonitoringEnabled());

        // Everything below is once a second at most.
        if (++tickCounter < 20) {
            return;
        }
        tickCounter = 0;

        if (!isMonitoringEnabled()) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastStatusSentMs >= effectiveStatusInterval() * 1000L) {
            lastStatusSentMs = now;
            sendStatus(client);
        }

        if (areScreenshotsActive() && screenshotIntervalSeconds > 0
                && now - lastScreenshotMs >= screenshotIntervalSeconds * 1000L) {
            lastScreenshotMs = now;
            captureAndSend("interval");
        }
    }

    private int effectiveStatusInterval() {
        // Honour the cadence the bot asked for, but never faster than the local floor.
        return Math.max(config().minStatusIntervalSeconds, statusIntervalSeconds);
    }

    // ---- outbound ----------------------------------------------------------------------------

    private void sendStatus(Minecraft client) {
        try {
            Payloads.Status status = statusCollector.collect(client, config(), isMonitoringEnabled());
            status.screenshotIntervalSeconds = areScreenshotsActive() ? screenshotIntervalSeconds : 0;
            send(Protocol.STATUS_UPDATE, status);
        } catch (RuntimeException ex) {
            LOG.warn("Could not collect status: {}", ex.toString());
        }
    }

    private void sendChat(String sender, Component message, String kind) {
        Payloads.Chat chat = new Payloads.Chat();
        chat.sender = sender;
        chat.message = truncate(message.getString());
        chat.kind = kind;
        chat.timestamp = System.currentTimeMillis();
        chat.important = isImportant(chat.message, sender);
        send(Protocol.CHAT, chat);
    }

    private void sendEvent(Payloads.Event event) {
        send(Protocol.EVENT, event);
    }

    /** Serialises a payload into an envelope and hands it to the connection. */
    private void send(String type, Object payload) {
        if (connection == null || !connection.isAuthenticated()) {
            return;
        }
        JsonObject data = Envelope.GSON.toJsonTree(payload).getAsJsonObject();
        connection.sendSigned(Envelope.of(type, data));
    }

    private void captureAndSend(String reason) {
        Minecraft client = Minecraft.getInstance();
        screenshots.capture(client, config(), isMonitoringEnabled(), reason)
                .whenComplete((shot, error) -> {
                    if (error != null) {
                        LOG.debug("Interval screenshot skipped: {}", error.getMessage());
                        return;
                    }
                    Notifier.important("A screenshot of the game window was sent to Discord.");
                    send(Protocol.SCREENSHOT, shot);
                });
    }

    // ---- ConnectionListener --------------------------------------------------------------------

    @Override
    public void onAuthenticated(JsonObject settings) {
        applySettings(settings);
        Notifier.info("Connected to the Discord bot"
                + (monitoringEnabled ? " — monitoring is ACTIVE." : " — monitoring is off."));
        // Send one snapshot straight away so Discord is not blank until the first interval.
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> {
            if (isMonitoringEnabled()) {
                sendStatus(client);
            }
        });
    }

    @Override
    public void onSettings(JsonObject settings) {
        boolean wasEnabled = monitoringEnabled;
        boolean hadScreenshots = areScreenshotsActive();
        applySettings(settings);

        if (monitoringEnabled && !wasEnabled) {
            Notifier.monitoringOn("Monitoring was ENABLED from Discord. "
                    + "Status, chat and events from this client are now being reported.");
        } else if (!monitoringEnabled && wasEnabled) {
            Notifier.monitoringOff("Monitoring was disabled from Discord. Nothing is being sent.");
        }
        boolean nowScreenshots = areScreenshotsActive();
        if (nowScreenshots && !hadScreenshots) {
            Notifier.important("Screenshots of the game window are now being taken every "
                    + screenshotIntervalSeconds + "s.");
        } else if (!nowScreenshots && hadScreenshots) {
            Notifier.monitoringOff("Screenshots have been turned off.");
        }
    }

    /**
     * Applies settings pushed by the bot.
     *
     * <p>Privacy is merged rather than replaced: a field is shared only if <em>both</em> the local
     * config and the bot allow it. That is the rule that makes the local config authoritative --
     * the bot can restrict further, never loosen.
     */
    private void applySettings(JsonObject settings) {
        if (settings == null) {
            return;
        }
        monitoringEnabled = bool(settings, "monitoringEnabled", false);
        statusIntervalSeconds = Math.max(5, integer(settings, "statusIntervalSeconds", 60));
        serverScreenshotsEnabled = bool(settings, "screenshotsEnabled", false);
        screenshotIntervalSeconds = Math.max(0, integer(settings, "screenshotIntervalSeconds", 0));

        if (settings.has("privacy") && settings.get("privacy").isJsonObject()) {
            serverPrivacy = Envelope.GSON.fromJson(settings.getAsJsonObject("privacy"), Payloads.Privacy.class);
            if (serverPrivacy == null) {
                serverPrivacy = new Payloads.Privacy();
            }
            configManager.update(config -> mergePrivacy(config.privacy, serverPrivacy));
        }
    }

    /** {@code local = local AND remote} for every flag; a null remote flag leaves the local one alone. */
    private static void mergePrivacy(Payloads.Privacy local, Payloads.Privacy remote) {
        local.shareCoordinates = and(local.shareCoordinates, remote.shareCoordinates);
        local.shareDimension = and(local.shareDimension, remote.shareDimension);
        local.shareServerAddress = and(local.shareServerAddress, remote.shareServerAddress);
        local.shareUsername = and(local.shareUsername, remote.shareUsername);
        local.shareHealth = and(local.shareHealth, remote.shareHealth);
        local.shareInventory = and(local.shareInventory, remote.shareInventory);
        local.shareHeldItem = and(local.shareHeldItem, remote.shareHeldItem);
        local.shareScreenName = and(local.shareScreenName, remote.shareScreenName);
        local.shareScreenDetail = and(local.shareScreenDetail, remote.shareScreenDetail);
        local.sharePerformance = and(local.sharePerformance, remote.sharePerformance);
        local.shareChat = and(local.shareChat, remote.shareChat);
        local.shareOutgoingChat = and(local.shareOutgoingChat, remote.shareOutgoingChat);
        local.shareScreenshots = and(local.shareScreenshots, remote.shareScreenshots);
    }

    private static Boolean and(Boolean local, Boolean remote) {
        if (remote == null) {
            return local;
        }
        return Boolean.TRUE.equals(local) && Boolean.TRUE.equals(remote);
    }

    @Override
    public void onCommand(Envelope request) {
        String command = request.data.has("command") && request.data.get("command").isJsonPrimitive()
                ? request.data.get("command").getAsString() : "";
        Minecraft client = Minecraft.getInstance();

        // Commands that need game state must run on the client thread.
        switch (command) {
            case Protocol.Command.GET_STATUS, Protocol.Command.GET_LOCATION ->
                    client.execute(() -> respond(request,
                            statusCollector.collect(client, config(), isMonitoringEnabled())));
            case Protocol.Command.GET_INVENTORY -> client.execute(() -> {
                Payloads.Inventory inventory = InventoryCollector.collect(client.player, config());
                if (inventory == null) {
                    respondError(request, "Inventory sharing is disabled on the client.");
                } else {
                    respond(request, inventory);
                }
            });
            case Protocol.Command.GET_SERVER_INFO -> client.execute(() -> respond(request,
                    statusCollector.collectServerInfo(client, config(), joinedWorldAtMs)));
            case Protocol.Command.TAKE_SCREENSHOT -> handleScreenshotRequest(request, client);
            case Protocol.Command.GET_PRIVACY -> respond(request, config().privacy);
            case Protocol.Command.DISCONNECT -> {
                respondOk(request, "disconnecting");
                Notifier.important("Discord asked this client to disconnect.");
                Minecraft.getInstance().execute(() -> connection.stop("requested from Discord"));
            }
            case Protocol.Command.REVOKE -> {
                respondOk(request, "revoked");
                unpair();
            }
            case Protocol.Command.SET_MONITORING, Protocol.Command.SET_SCREENSHOT_INTERVAL,
                 Protocol.Command.SET_PRIVACY -> {
                // These arrive as config_push in normal operation; accept them here too.
                onSettings(request.data);
                respondOk(request, "applied");
            }
            default -> respondError(request, "Unsupported command.");
        }
    }

    private void handleScreenshotRequest(Envelope request, Minecraft client) {
        screenshots.capture(client, config(), isMonitoringEnabled(), "requested")
                .whenComplete((shot, error) -> {
                    if (error != null) {
                        Throwable cause = error.getCause() == null ? error : error.getCause();
                        respondError(request, cause.getMessage() == null
                                ? "Screenshot refused." : cause.getMessage());
                        return;
                    }
                    Notifier.important("A screenshot of the game window was requested from Discord and sent.");
                    respond(request, shot);
                });
    }

    private void respond(Envelope request, Object payload) {
        if (connection == null || !connection.isAuthenticated()) {
            return;
        }
        JsonObject data = payload == null
                ? new JsonObject()
                : Envelope.GSON.toJsonTree(payload).getAsJsonObject();
        connection.sendSigned(Envelope.reply(request, Protocol.CMD_RESPONSE, data));
    }

    private void respondOk(Envelope request, String message) {
        JsonObject data = new JsonObject();
        data.addProperty("ok", true);
        data.addProperty("message", message);
        connection.sendSigned(Envelope.reply(request, Protocol.CMD_RESPONSE, data));
    }

    private void respondError(Envelope request, String message) {
        JsonObject data = new JsonObject();
        data.addProperty("error", message);
        connection.sendSigned(Envelope.reply(request, Protocol.CMD_RESPONSE, data));
    }

    @Override
    public void onDisconnected(String reason, boolean willRetry) {
        if (config().chatNotifications) {
            Notifier.info("Disconnected from the Discord bot"
                    + (willRetry ? " — retrying automatically." : "."));
        }
    }

    @Override
    public void onNotice(String message, boolean isError) {
        if (isError) {
            Notifier.error(message);
        } else {
            Notifier.important(message);
        }
    }

    // ---- API used by the in-game command --------------------------------------------------------

    public ConfigManager configManager() {
        return configManager;
    }

    public ModConfig config() {
        return configManager.config();
    }

    public MonitorConnection connection() {
        return connection;
    }

    public boolean isMonitoringEnabled() {
        return monitoringEnabled && connection != null && connection.isAuthenticated();
    }

    /** True when screenshots are permitted by every switch involved. */
    public boolean areScreenshotsActive() {
        ModConfig config = config();
        return isMonitoringEnabled()
                && config.allowScreenshots
                && Boolean.TRUE.equals(config.privacy.shareScreenshots)
                && serverScreenshotsEnabled;
    }

    public int screenshotIntervalSeconds() {
        return screenshotIntervalSeconds;
    }

    public void setServerUrl(String url) {
        configManager.update(config -> config.serverUrl = url);
        connection.reconnectNow();
    }

    public boolean setPrivacy(String key, boolean value) {
        final boolean[] ok = {false};
        configManager.update(config -> ok[0] = setPrivacyFlag(config.privacy, key, value));
        if (ok[0]) {
            publishSettings();
        }
        return ok[0];
    }

    /** Tells the bot what this client is currently willing to share. */
    public void publishSettings() {
        if (connection != null && connection.isAuthenticated()) {
            send(Protocol.EVENT, privacyChangedEvent());
        }
    }

    private Payloads.Event privacyChangedEvent() {
        Payloads.Event event = new Payloads.Event();
        event.kind = "monitoring_changed";
        event.detail = "The client's local privacy or screenshot settings changed.";
        event.timestamp = System.currentTimeMillis();
        return event;
    }

    /** Deletes the credentials and stops reconnecting. */
    public void unpair() {
        configManager.clearCredentials();
        if (connection != null) {
            connection.stop("unpaired");
        }
        monitoringEnabled = false;
        Notifier.monitoringOff("This client is no longer paired. Monitoring has stopped.");
    }

    public void disconnect(String reason) {
        if (connection != null) {
            connection.stop(reason);
        }
        monitoringEnabled = false;
    }

    /** Re-reads the config file, e.g. after hand-editing it. */
    public void reloadConfig() {
        configManager.load();
        if (connection != null) {
            connection.reconnectNow();
        }
    }

    // ---- helpers -----------------------------------------------------------------------------

    private static boolean setPrivacyFlag(Payloads.Privacy privacy, String key, boolean value) {
        switch (key) {
            case "shareCoordinates": privacy.shareCoordinates = value; return true;
            case "shareDimension": privacy.shareDimension = value; return true;
            case "shareServerAddress": privacy.shareServerAddress = value; return true;
            case "shareUsername": privacy.shareUsername = value; return true;
            case "shareHealth": privacy.shareHealth = value; return true;
            case "shareInventory": privacy.shareInventory = value; return true;
            case "shareHeldItem": privacy.shareHeldItem = value; return true;
            case "shareScreenName": privacy.shareScreenName = value; return true;
            case "shareScreenDetail": privacy.shareScreenDetail = value; return true;
            case "sharePerformance": privacy.sharePerformance = value; return true;
            case "shareChat": privacy.shareChat = value; return true;
            case "shareOutgoingChat": privacy.shareOutgoingChat = value; return true;
            case "shareScreenshots": privacy.shareScreenshots = value; return true;
            default: return false;
        }
    }

    /** Marks a chat line important if it mentions the player or matches a configured keyword. */
    private boolean isImportant(String message, String sender) {
        if (message == null) {
            return false;
        }
        String lower = message.toLowerCase(Locale.ROOT);
        Minecraft client = Minecraft.getInstance();
        String username = client.player == null ? null : client.player.getGameProfile().name();
        if (username != null && !username.equalsIgnoreCase(sender)
                && lower.contains(username.toLowerCase(Locale.ROOT))) {
            return true;
        }
        for (String keyword : config().importantChatKeywords) {
            if (keyword != null && !keyword.isBlank() && lower.contains(keyword.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /** Chat lines are capped before they ever enter a payload. */
    private static String truncate(String message) {
        if (message == null) {
            return "";
        }
        return message.length() <= 512 ? message : message.substring(0, 512);
    }

    private static boolean bool(JsonObject object, String key, boolean fallback) {
        return object.has(key) && object.get(key).isJsonPrimitive()
                ? object.get(key).getAsBoolean() : fallback;
    }

    private static int integer(JsonObject object, String key, int fallback) {
        try {
            return object.has(key) && object.get(key).isJsonPrimitive()
                    ? object.get(key).getAsInt() : fallback;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
