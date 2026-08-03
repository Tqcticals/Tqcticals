package dev.tqcticals.mcmonitor.client.protocol;

/**
 * Wire-protocol constants shared by the Discord bot and the Fabric mod.
 *
 * <p>The two halves of this project are separate Gradle builds (the mod is remapped by Fabric Loom,
 * the bot is a plain shaded jar), so this small file is intentionally duplicated verbatim on both
 * sides rather than shared through a library. If you change anything here, change it in
 * {@code discord-bot/.../bot/protocol/Protocol.java} too and bump {@link #VERSION}.
 */
public final class Protocol {

    private Protocol() {
    }

    /** Bumped whenever the message shapes change incompatibly. Mismatches are rejected at handshake. */
    public static final int VERSION = 1;

    /** How far a message timestamp may drift from the receiver's clock before it is rejected (ms). */
    public static final long MAX_CLOCK_SKEW_MS = 120_000L;

    /** How long a message id (nonce) is remembered for replay detection (ms). Must exceed the skew window. */
    public static final long NONCE_TTL_MS = 300_000L;

    /** Hard ceiling on a single decoded WebSocket message. Guards against memory exhaustion. */
    public static final int MAX_MESSAGE_BYTES = 12 * 1024 * 1024;

    /** Hard ceiling on an encoded screenshot before base64. Discord's default upload limit is 10 MiB. */
    public static final int MAX_SCREENSHOT_BYTES = 7 * 1024 * 1024;

    // ---- mod -> bot -------------------------------------------------------------------------

    /** Unauthenticated. Exchanges a one-time pairing code for a long-lived API key. */
    public static final String PAIR_REQUEST = "pair_request";
    /** Unauthenticated. Proves possession of the API key against the server's challenge nonce. */
    public static final String AUTH = "auth";
    /** Periodic snapshot of client state (privacy-filtered by the mod before it is sent). */
    public static final String STATUS_UPDATE = "status_update";
    /** A single Minecraft chat or system message. */
    public static final String CHAT = "chat";
    /** A notable state transition (join, death, dimension change, ...). */
    public static final String EVENT = "event";
    /** A base64 PNG/JPEG of the Minecraft window only. */
    public static final String SCREENSHOT = "screenshot";
    /** Reply to a {@link #CMD_REQUEST}, correlated by {@code corr}. */
    public static final String CMD_RESPONSE = "cmd_response";
    /** Graceful shutdown notice (game closing, user unpaired). */
    public static final String BYE = "bye";

    // ---- bot -> mod -------------------------------------------------------------------------

    /** First frame the server sends. Carries the challenge nonce for {@link #AUTH}. */
    public static final String CHALLENGE = "challenge";
    /** Result of {@link #PAIR_REQUEST}: carries the freshly minted clientId and API key. */
    public static final String PAIR_RESULT = "pair_result";
    /** Result of {@link #AUTH}: carries server-side settings the mod must honour. */
    public static final String AUTH_OK = "auth_ok";
    /** A slash command asking the mod to do or report something. See {@link Command}. */
    public static final String CMD_REQUEST = "cmd_request";
    /** Server-initiated settings change (monitoring toggled, interval changed, privacy edited). */
    public static final String CONFIG_PUSH = "config_push";
    /** Terminal error. The {@code data.code} field carries an {@link ErrorCode}. */
    public static final String ERROR = "error";

    /** Command verbs carried in {@code cmd_request.data.command}. Deliberately a closed set. */
    public static final class Command {
        private Command() {
        }

        public static final String GET_STATUS = "get_status";
        public static final String GET_INVENTORY = "get_inventory";
        public static final String TAKE_SCREENSHOT = "take_screenshot";
        public static final String GET_LOCATION = "get_location";
        public static final String GET_SERVER_INFO = "get_server_info";
        public static final String SET_MONITORING = "set_monitoring";
        public static final String SET_SCREENSHOT_INTERVAL = "set_screenshot_interval";
        public static final String SET_PRIVACY = "set_privacy";
        public static final String GET_PRIVACY = "get_privacy";
        public static final String DISCONNECT = "disconnect";
        public static final String REVOKE = "revoke";
    }

    /** Stable error codes so both sides can react without string matching on human text. */
    public static final class ErrorCode {
        private ErrorCode() {
        }

        public static final String PROTOCOL_VERSION = "protocol_version";
        public static final String BAD_PAIRING_CODE = "bad_pairing_code";
        public static final String UNAUTHORIZED = "unauthorized";
        public static final String REVOKED = "revoked";
        public static final String REPLAY = "replay";
        public static final String CLOCK_SKEW = "clock_skew";
        public static final String RATE_LIMIT = "rate_limit";
        public static final String MALFORMED = "malformed";
        public static final String TOO_LARGE = "too_large";
        public static final String MONITORING_DISABLED = "monitoring_disabled";
        public static final String PRIVACY_BLOCKED = "privacy_blocked";
        public static final String INTERNAL = "internal";
    }
}
