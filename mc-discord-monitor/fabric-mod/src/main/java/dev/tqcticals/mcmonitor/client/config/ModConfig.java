package dev.tqcticals.mcmonitor.client.config;

import dev.tqcticals.mcmonitor.client.protocol.Payloads;

/**
 * The mod's own settings, stored as readable JSON at {@code .minecraft/config/mcmonitor.json}.
 *
 * <p>Nothing secret lives in this file -- credentials go in a separate, permission-restricted file
 * (see {@link Credentials}) so this one can be shared, diffed or posted in a bug report safely.
 *
 * <p><b>Privacy settings appear in two places on purpose.</b> The bot can push its copy down, but
 * the mod keeps its own and always applies the <em>stricter</em> of the two. That means turning
 * something off locally cannot be overridden from Discord: the client is the final authority on
 * what leaves this machine.
 */
public final class ModConfig {

    public int configVersion = 1;

    /**
     * CUSTOMISE: the bot's WebSocket URL, e.g. {@code wss://127.0.0.1:8467}.
     * Left empty until you run {@code /mcmonitor connect <url>} in game.
     */
    public String serverUrl = "";

    /**
     * CUSTOMISE (only for a self-signed certificate): the bot prints this fingerprint on startup.
     * When set, the mod accepts exactly that certificate and nothing else -- which is strictly
     * stronger than trusting a public CA, and far stronger than disabling verification.
     * Leave empty when the bot uses a certificate from a normal CA (e.g. Let's Encrypt).
     */
    public String serverFingerprintSha256 = "";

    /** A friendly name for this client, shown in Discord. */
    public String clientName = "My Minecraft client";

    /** Master switch on the mod side. While false the mod does not even connect. */
    public boolean enabled = true;

    /** Reconnect automatically after an interrupted connection. */
    public boolean autoReconnect = true;

    /** Seconds between status snapshots. The bot can lower this; the mod clamps it. */
    public int statusIntervalSeconds = 60;

    /** Never send status more often than this, whatever the bot asks for. */
    public int minStatusIntervalSeconds = 5;

    /**
     * Local screenshot switch. If this is false, no screenshot is ever captured, no matter what
     * the bot requests -- {@code /screenshot} in Discord will simply be refused.
     */
    public boolean allowScreenshots = false;

    /** Local floor on screenshot frequency, independent of the bot's setting. */
    public int minScreenshotIntervalSeconds = 10;

    /** Longest edge of an outgoing screenshot in pixels. Larger captures are downscaled. */
    public int maxScreenshotDimension = 1600;

    /** Hard cap on the encoded screenshot. Above this the mod re-encodes as JPEG, then gives up. */
    public int maxScreenshotBytes = 4 * 1024 * 1024;

    /** JPEG quality used when a PNG would exceed the byte cap. */
    public float jpegQuality = 0.75f;

    /** Show the on-screen "monitoring active" indicator. Forced on while monitoring is enabled. */
    public boolean showHudIndicator = true;

    /** Where the indicator sits: TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT. */
    public String hudPosition = "TOP_RIGHT";

    /** Print connection and monitoring changes into the in-game chat. */
    public boolean chatNotifications = true;

    /** Per-field sharing switches, enforced locally before anything is sent. */
    public Payloads.Privacy privacy = Payloads.Privacy.defaults();

    /** Extra keywords that mark an incoming chat line important, on top of the bot's list. */
    public java.util.List<String> importantChatKeywords = new java.util.ArrayList<>();

    /** Health at or below this triggers the mod's own low-health event. */
    public int lowHealthThreshold = 6;

    /** Fills in anything missing and clamps everything into a sane range. */
    public void applyDefaults() {
        if (privacy == null) {
            privacy = Payloads.Privacy.defaults();
        }
        if (importantChatKeywords == null) {
            importantChatKeywords = new java.util.ArrayList<>();
        }
        if (clientName == null || clientName.isBlank()) {
            clientName = "My Minecraft client";
        }
        if (clientName.length() > 48) {
            clientName = clientName.substring(0, 48);
        }
        if (hudPosition == null || !hudPosition.matches("TOP_LEFT|TOP_RIGHT|BOTTOM_LEFT|BOTTOM_RIGHT")) {
            hudPosition = "TOP_RIGHT";
        }
        minStatusIntervalSeconds = clamp(minStatusIntervalSeconds, 1, 600);
        statusIntervalSeconds = clamp(statusIntervalSeconds, minStatusIntervalSeconds, 3600);
        minScreenshotIntervalSeconds = clamp(minScreenshotIntervalSeconds, 5, 3600);
        maxScreenshotDimension = clamp(maxScreenshotDimension, 320, 3840);
        maxScreenshotBytes = clamp(maxScreenshotBytes, 64 * 1024, 7 * 1024 * 1024);
        jpegQuality = Math.max(0.3f, Math.min(0.95f, jpegQuality));
        lowHealthThreshold = clamp(lowHealthThreshold, 1, 20);

        // Any null privacy flag means "not written in the file"; default it to off, because the
        // safe reading of a missing switch is "do not share".
        if (privacy.shareCoordinates == null) privacy.shareCoordinates = false;
        if (privacy.shareDimension == null) privacy.shareDimension = false;
        if (privacy.shareServerAddress == null) privacy.shareServerAddress = false;
        if (privacy.shareUsername == null) privacy.shareUsername = false;
        if (privacy.shareHealth == null) privacy.shareHealth = false;
        if (privacy.shareInventory == null) privacy.shareInventory = false;
        if (privacy.shareHeldItem == null) privacy.shareHeldItem = false;
        if (privacy.shareScreenName == null) privacy.shareScreenName = false;
        if (privacy.shareScreenDetail == null) privacy.shareScreenDetail = false;
        if (privacy.sharePerformance == null) privacy.sharePerformance = false;
        if (privacy.shareChat == null) privacy.shareChat = false;
        if (privacy.shareOutgoingChat == null) privacy.shareOutgoingChat = false;
        if (privacy.shareScreenshots == null) privacy.shareScreenshots = false;
    }

    /** True when the URL looks usable. */
    public boolean hasServerUrl() {
        return serverUrl != null && (serverUrl.startsWith("ws://") || serverUrl.startsWith("wss://"));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
