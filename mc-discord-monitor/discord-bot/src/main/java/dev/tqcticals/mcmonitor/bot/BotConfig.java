package dev.tqcticals.mcmonitor.bot;

import dev.tqcticals.mcmonitor.bot.protocol.Payloads;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The on-disk shape of {@code config.json}.
 *
 * <p>Deliberately a plain mutable POJO so Gson can round-trip it and so slash commands such as
 * {@code /setchannel} can edit one field and ask {@link ConfigStore} to persist the whole file.
 *
 * <p><b>No secrets live here.</b> The Discord token and the TLS keystore password are read from
 * environment variables; this file is safe to commit to a private repo or copy between machines.
 */
public final class BotConfig {

    /** Bumped if the config shape ever changes in a way that needs migration. */
    public int configVersion = 1;

    public Discord discord = new Discord();
    public Server server = new Server();
    public Monitoring monitoring = new Monitoring();
    public Notifications notifications = new Notifications();
    public ChatFilterConfig chatFilter = new ChatFilterConfig();
    public Limits limits = new Limits();
    public Payloads.Privacy privacy = Payloads.Privacy.defaults();

    /** Discord identity and permissions. */
    public static final class Discord {
        /**
         * REQUIRED -- your own Discord user id (Developer Mode -> right-click yourself -> Copy User ID).
         * The owner can always run every command and can never be locked out.
         */
        public String ownerUserId = "PUT-YOUR-DISCORD-USER-ID-HERE";

        /** Guilds the bot will answer in. Empty means "any guild it has been invited to". */
        public List<String> allowedGuildIds = new ArrayList<>();

        /** Guild ids to register slash commands into instantly. Empty means global (up to 1h delay). */
        public List<String> commandGuildIds = new ArrayList<>();

        /** Role ids allowed to run management commands (monitoring, privacy, pairing, revoke). */
        public List<String> managerRoleIds = new ArrayList<>();

        /** Extra user ids allowed to run management commands. */
        public List<String> managerUserIds = new ArrayList<>();

        /** Role ids allowed to run read-only commands. Empty means "same as managers". */
        public List<String> viewerRoleIds = new ArrayList<>();

        /** Extra user ids allowed to run read-only commands. */
        public List<String> viewerUserIds = new ArrayList<>();

        /** Channel that receives status updates, chat relay and screenshots. Set via /setchannel. */
        public String statusChannelId = "";

        /** Optional separate channel for the command audit trail. Empty disables channel auditing. */
        public String auditChannelId = "";

        /** When true, every command reply is ephemeral (only the invoker sees it). */
        public boolean ephemeralReplies = true;
    }

    /** WebSocket listener settings. */
    public static final class Server {
        /** Interface to bind. Keep 127.0.0.1 unless the mod runs on a different machine. */
        public String bindHost = "127.0.0.1";
        public int port = 8467;

        /** TLS. Required whenever bindHost is not a loopback address; the bot refuses to start otherwise. */
        public boolean tlsEnabled = false;

        /** PKCS#12 keystore holding the server certificate. See README for the keytool command. */
        public String keystorePath = "config/mcmonitor-keystore.p12";

        /** Environment variable holding the keystore password. The password itself is never stored here. */
        public String keystorePasswordEnv = "MCMONITOR_KEYSTORE_PASSWORD";

        /** Seconds without a pong before the connection is considered dead. */
        public int connectionLostTimeoutSeconds = 30;

        /** Maximum simultaneously connected clients. */
        public int maxClients = 4;

        /** Pairing codes expire this many seconds after /pair is run. */
        public int pairingCodeTtlSeconds = 300;
    }

    /** The monitoring master switch and screenshot cadence. */
    public static final class Monitoring {
        /**
         * Master switch. While false the bot refuses to forward any client data to Discord and the
         * mod is told to stop collecting. Toggle with /monitoring enable|disable.
         */
        public boolean enabled = false;

        /** How often the mod pushes a status snapshot, in seconds. */
        public int statusIntervalSeconds = 60;

        /** Automatic screenshot cadence in seconds. Set 0 (or screenshotsEnabled=false) to disable. */
        public int screenshotIntervalSeconds = 0;

        /** Hard off-switch for screenshots, independent of the interval. */
        public boolean screenshotsEnabled = false;

        /** Minimum seconds between any two screenshots, including manual /screenshot requests. */
        public int minScreenshotIntervalSeconds = 10;
    }

    /** Which automatic status updates get posted. */
    public static final class Notifications {
        public boolean clientConnected = true;
        public boolean clientDisconnected = true;
        public boolean joinedServer = true;
        public boolean leftServer = true;
        public boolean dimensionChanged = true;
        public boolean death = true;
        public boolean respawn = false;
        public boolean lowHealth = true;
        public boolean screenshotInterval = true;
        public boolean importantChat = true;
        public boolean relayAllChat = false;

        /** Health at or below this (in half-hearts, 20 = full) triggers a low-health warning. */
        public int lowHealthThreshold = 6;

        /** Minimum seconds between two low-health warnings. */
        public int lowHealthCooldownSeconds = 120;
    }

    /** Keeps ordinary chat from flooding the channel. */
    public static final class ChatFilterConfig {
        /** Case-insensitive substrings that mark a line as important. Your username is added automatically. */
        public List<String> keywords = new ArrayList<>(List.of("help", "@everyone"));

        /** Full regular expressions; a match marks the line important. Invalid patterns are skipped with a warning. */
        public List<String> regexes = new ArrayList<>();

        /** Treat any line mentioning the client's own username as important. */
        public boolean matchOwnUsername = true;

        /** Treat whispers / direct messages as important. */
        public boolean matchWhispers = true;

        /** Drop lines from these senders entirely (bots, server spam). */
        public List<String> ignoredSenders = new ArrayList<>();

        /** Substrings that suppress a line entirely, even if it would otherwise be important. */
        public List<String> mutedSubstrings = new ArrayList<>();

        /** Upper bound on chat lines posted to Discord per minute; the rest are counted and summarised. */
        public int maxChatMessagesPerMinute = 10;

        /** Identical consecutive lines within this window are collapsed. */
        public int duplicateSuppressSeconds = 30;

        /** How many recent lines /chatlog can page through. */
        public int historySize = 200;
    }

    /** Abuse limits. All of these are enforced, not advisory. */
    public static final class Limits {
        /** Protocol frames a single client may send per 10 seconds. */
        public int clientMessagesPer10s = 40;

        /** Slash commands one Discord user may run per minute. */
        public int commandsPerUserPerMinute = 20;

        /** Screenshots delivered to Discord per 10 minutes, across all requesters. */
        public int screenshotsPer10Minutes = 20;

        /** Pairing attempts accepted per 10 minutes, across all sources. */
        public int pairAttemptsPer10Minutes = 10;

        /** Largest screenshot the bot will accept and upload, in bytes. */
        public int maxScreenshotBytes = 7 * 1024 * 1024;

        /** Seconds a slash command waits for the mod to answer before giving up. */
        public int commandTimeoutSeconds = 15;
    }

    /** Fills in anything a hand-edited config left out, so a partial file still boots. */
    public void applyDefaults() {
        if (discord == null) discord = new Discord();
        if (server == null) server = new Server();
        if (monitoring == null) monitoring = new Monitoring();
        if (notifications == null) notifications = new Notifications();
        if (chatFilter == null) chatFilter = new ChatFilterConfig();
        if (limits == null) limits = new Limits();
        if (privacy == null) privacy = Payloads.Privacy.defaults();

        if (discord.allowedGuildIds == null) discord.allowedGuildIds = new ArrayList<>();
        if (discord.commandGuildIds == null) discord.commandGuildIds = new ArrayList<>();
        if (discord.managerRoleIds == null) discord.managerRoleIds = new ArrayList<>();
        if (discord.managerUserIds == null) discord.managerUserIds = new ArrayList<>();
        if (discord.viewerRoleIds == null) discord.viewerRoleIds = new ArrayList<>();
        if (discord.viewerUserIds == null) discord.viewerUserIds = new ArrayList<>();
        if (chatFilter.keywords == null) chatFilter.keywords = new ArrayList<>();
        if (chatFilter.regexes == null) chatFilter.regexes = new ArrayList<>();
        if (chatFilter.ignoredSenders == null) chatFilter.ignoredSenders = new ArrayList<>();
        if (chatFilter.mutedSubstrings == null) chatFilter.mutedSubstrings = new ArrayList<>();

        // Clamp anything that would be nonsensical or dangerous.
        server.port = clamp(server.port, 1, 65535);
        server.maxClients = clamp(server.maxClients, 1, 32);
        server.pairingCodeTtlSeconds = clamp(server.pairingCodeTtlSeconds, 30, 3600);
        server.connectionLostTimeoutSeconds = clamp(server.connectionLostTimeoutSeconds, 10, 600);
        monitoring.statusIntervalSeconds = clamp(monitoring.statusIntervalSeconds, 5, 3600);
        monitoring.minScreenshotIntervalSeconds = clamp(monitoring.minScreenshotIntervalSeconds, 5, 3600);
        if (monitoring.screenshotIntervalSeconds != 0) {
            monitoring.screenshotIntervalSeconds = clamp(monitoring.screenshotIntervalSeconds,
                    monitoring.minScreenshotIntervalSeconds, 86400);
        }
        notifications.lowHealthThreshold = clamp(notifications.lowHealthThreshold, 1, 20);
        notifications.lowHealthCooldownSeconds = clamp(notifications.lowHealthCooldownSeconds, 10, 3600);
        chatFilter.maxChatMessagesPerMinute = clamp(chatFilter.maxChatMessagesPerMinute, 0, 120);
        chatFilter.duplicateSuppressSeconds = clamp(chatFilter.duplicateSuppressSeconds, 0, 600);
        chatFilter.historySize = clamp(chatFilter.historySize, 10, 1000);
        limits.clientMessagesPer10s = clamp(limits.clientMessagesPer10s, 5, 500);
        limits.commandsPerUserPerMinute = clamp(limits.commandsPerUserPerMinute, 1, 120);
        limits.screenshotsPer10Minutes = clamp(limits.screenshotsPer10Minutes, 1, 200);
        limits.pairAttemptsPer10Minutes = clamp(limits.pairAttemptsPer10Minutes, 1, 100);
        limits.maxScreenshotBytes = clamp(limits.maxScreenshotBytes, 64 * 1024, 8 * 1024 * 1024);
        limits.commandTimeoutSeconds = clamp(limits.commandTimeoutSeconds, 3, 120);
    }

    /** Snapshot of privacy flags as a plain map, for rendering in {@code /privacy view}. */
    public Map<String, Boolean> privacyAsMap() {
        Map<String, Boolean> map = new LinkedHashMap<>();
        map.put("shareCoordinates", privacy.shareCoordinates);
        map.put("shareDimension", privacy.shareDimension);
        map.put("shareServerAddress", privacy.shareServerAddress);
        map.put("shareUsername", privacy.shareUsername);
        map.put("shareHealth", privacy.shareHealth);
        map.put("shareInventory", privacy.shareInventory);
        map.put("shareHeldItem", privacy.shareHeldItem);
        map.put("shareScreenName", privacy.shareScreenName);
        map.put("shareScreenDetail", privacy.shareScreenDetail);
        map.put("sharePerformance", privacy.sharePerformance);
        map.put("shareChat", privacy.shareChat);
        map.put("shareOutgoingChat", privacy.shareOutgoingChat);
        map.put("shareScreenshots", privacy.shareScreenshots);
        return map;
    }

    /** Sets one privacy flag by name. Returns false for an unknown key (invalid input). */
    public boolean setPrivacyFlag(String key, boolean value) {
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

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
