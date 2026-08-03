package dev.tqcticals.mcmonitor.bot;

import com.google.gson.JsonObject;
import dev.tqcticals.mcmonitor.bot.discord.AuditLogger;
import dev.tqcticals.mcmonitor.bot.discord.Embeds;
import dev.tqcticals.mcmonitor.bot.notify.ChatFilter;
import dev.tqcticals.mcmonitor.bot.notify.EventPublisher;
import dev.tqcticals.mcmonitor.bot.notify.NotifyEvent;
import dev.tqcticals.mcmonitor.bot.pairing.PairedClient;
import dev.tqcticals.mcmonitor.bot.pairing.PairingManager;
import dev.tqcticals.mcmonitor.bot.protocol.Envelope;
import dev.tqcticals.mcmonitor.bot.protocol.Payloads;
import dev.tqcticals.mcmonitor.bot.protocol.Protocol;
import dev.tqcticals.mcmonitor.bot.state.ClientStateCache;
import dev.tqcticals.mcmonitor.bot.util.DiscordText;
import dev.tqcticals.mcmonitor.bot.util.Redaction;
import dev.tqcticals.mcmonitor.bot.ws.ClientEventListener;
import dev.tqcticals.mcmonitor.bot.ws.ClientSession;
import dev.tqcticals.mcmonitor.bot.ws.MonitorServer;
import dev.tqcticals.mcmonitor.bot.ws.RateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

/**
 * The application layer: everything that happens between "a validated frame arrived" and
 * "something appears in Discord", plus the operations slash commands invoke on the client.
 *
 * <p>It owns no I/O of its own. {@link MonitorServer} hands it authenticated frames,
 * {@link EventPublisher} owns Discord output, {@link ClientStateCache} owns the in-memory history,
 * and command handling calls the {@code request*} methods here. That separation is what lets the
 * WebSocket layer stay entirely unaware of Discord and vice versa.
 */
public final class MonitorService implements ClientEventListener {

    private static final Logger LOG = LoggerFactory.getLogger(MonitorService.class);

    private final ConfigStore configStore;
    private final PairingManager pairing;
    private final ClientStateCache cache;
    private final ChatFilter chatFilter;
    private final EventPublisher publisher;
    private final AuditLogger audit;
    private final RateLimiter screenshotLimiter;

    private volatile MonitorServer server;

    /** Remembers the previous snapshot so transitions (dimension, death, health) can be detected. */
    private volatile Payloads.Status previousStatus;

    public MonitorService(ConfigStore configStore,
                          PairingManager pairing,
                          ClientStateCache cache,
                          ChatFilter chatFilter,
                          EventPublisher publisher,
                          AuditLogger audit) {
        this.configStore = configStore;
        this.pairing = pairing;
        this.cache = cache;
        this.chatFilter = chatFilter;
        this.publisher = publisher;
        this.audit = audit;
        this.screenshotLimiter = new RateLimiter(configStore.get().limits.screenshotsPer10Minutes, 600);
    }

    public void attachServer(MonitorServer server) {
        this.server = server;
    }

    private BotConfig config() {
        return configStore.get();
    }

    // ---- ClientEventListener -----------------------------------------------------------------

    @Override
    public void onClientAuthenticated(ClientSession session) {
        cache.setOnline(session.clientId(), true);
        audit.client(session.clientId(), "connected", "authenticated over WebSocket");

        String label = pairing.find(session.clientId()).map(c -> c.label).orElse(session.clientId());
        publisher.publish(NotifyEvent.CLIENT_CONNECTED,
                "Minecraft client **" + DiscordText.sanitize(label, 64) + "** connected.",
                Embeds.OK);

        // Bring the client in line with the current server-side settings straight away, so a mod
        // that was offline while /monitoring or /privacy changed does not act on stale config.
        pushSettings();
    }

    @Override
    public void onClientDisconnected(ClientSession session, String reason) {
        String clientId = session.clientId();
        cache.setOnline(clientId, false);
        audit.client(clientId, "disconnected", reason);

        String label = pairing.find(clientId).map(c -> c.label).orElse(clientId);
        publisher.publish(NotifyEvent.CLIENT_DISCONNECTED,
                "Minecraft client **" + DiscordText.sanitize(label, 64) + "** disconnected ("
                        + DiscordText.sanitize(reason, 100) + ").",
                Embeds.NEUTRAL);
        publisher.resetLowHealthCooldown();
        previousStatus = null;
    }

    @Override
    public void onClientMessage(ClientSession session, Envelope envelope) {
        try {
            switch (envelope.type) {
                case Protocol.STATUS_UPDATE -> handleStatus(session, envelope);
                case Protocol.CHAT -> handleChat(session, envelope);
                case Protocol.EVENT -> handleEvent(session, envelope);
                case Protocol.SCREENSHOT -> handleScreenshot(session, envelope);
                default -> LOG.debug("Unhandled message type {}", envelope.type);
            }
        } catch (RuntimeException ex) {
            LOG.error("Failed to process {} from {}: {}", envelope.type, session.clientId(),
                    Redaction.scrub(String.valueOf(ex)));
        }
    }

    // ---- inbound handlers --------------------------------------------------------------------

    private void handleStatus(ClientSession session, Envelope envelope) {
        Payloads.Status status = Envelope.GSON.fromJson(envelope.data, Payloads.Status.class);
        if (status == null) {
            return;
        }
        cache.putStatus(session.clientId(), status);
        detectTransitions(status);
        previousStatus = status;
    }

    /**
     * Derives events by comparing consecutive snapshots.
     *
     * <p>The mod also sends explicit {@code event} frames for things it can observe directly
     * (death screen shown, server join). Deriving here as well means a dropped event frame does not
     * lose the notification, and the two paths are deduplicated by the mod tagging its own events.
     */
    private void detectTransitions(Payloads.Status current) {
        Payloads.Status previous = this.previousStatus;
        BotConfig config = config();

        if (previous != null) {
            if (current.dimension != null && previous.dimension != null
                    && !current.dimension.equals(previous.dimension)) {
                publisher.publish(NotifyEvent.DIMENSION_CHANGED,
                        "Moved from " + Embeds.formatDimension(previous.dimension)
                                + " to " + Embeds.formatDimension(current.dimension) + ".",
                        Embeds.INFO);
            }
            boolean wasOnServer = previous.serverAddress != null;
            boolean isOnServer = current.serverAddress != null;
            if (!wasOnServer && isOnServer) {
                publisher.publish(NotifyEvent.JOINED_SERVER,
                        "Joined " + Embeds.inlineCode(current.serverAddress, 120) + ".", Embeds.OK);
            } else if (wasOnServer && !isOnServer) {
                publisher.publish(NotifyEvent.LEFT_SERVER,
                        "Left " + Embeds.inlineCode(previous.serverAddress, 120) + ".", Embeds.NEUTRAL);
            }
        }

        if (current.health != null) {
            float threshold = config.notifications.lowHealthThreshold;
            boolean lowNow = current.health > 0 && current.health <= threshold;
            boolean wasLow = previous != null && previous.health != null
                    && previous.health > 0 && previous.health <= threshold;
            if (lowNow && publisher.shouldWarnLowHealth()) {
                publisher.publish(NotifyEvent.LOW_HEALTH,
                        String.format("⚠️ Health is down to **%.1f** hearts-worth of HP.", current.health),
                        Embeds.WARN);
            } else if (!lowNow && wasLow) {
                publisher.resetLowHealthCooldown();
            }
        }
    }

    private void handleChat(ClientSession session, Envelope envelope) {
        Payloads.Chat chat = Envelope.GSON.fromJson(envelope.data, Payloads.Chat.class);
        if (chat == null || chat.message == null) {
            return;
        }
        Payloads.Status status = cache.status(session.clientId());
        String username = status == null ? null : status.username;

        ChatFilter.Decision decision = chatFilter.evaluate(chat, username);
        if (decision.verdict() == ChatFilter.Verdict.DROP) {
            return;
        }

        cache.addChat(session.clientId(), new ClientStateCache.ChatLine(
                chat.sender,
                chat.message,
                chat.kind == null ? "system" : chat.kind,
                chat.timestamp == null ? System.currentTimeMillis() : chat.timestamp,
                decision.important()));

        if (decision.verdict() == ChatFilter.Verdict.POST) {
            publisher.publishChat(chat.sender, chat.message, decision.important());
        }
    }

    private void handleEvent(ClientSession session, Envelope envelope) {
        Payloads.Event event = Envelope.GSON.fromJson(envelope.data, Payloads.Event.class);
        if (event == null) {
            return;
        }
        NotifyEvent kind = NotifyEvent.fromWire(event.kind);
        if (kind == null) {
            LOG.debug("Ignoring unknown event kind '{}'", Redaction.preview(event.kind, 40));
            return;
        }
        String detail = event.detail == null ? "" : DiscordText.sanitize(event.detail, 500);
        Color color = switch (kind) {
            case DEATH -> Embeds.DANGER;
            case LOW_HEALTH -> Embeds.WARN;
            case CLIENT_DISCONNECTED, LEFT_SERVER -> Embeds.NEUTRAL;
            default -> Embeds.INFO;
        };
        publisher.publish(kind, detail.isEmpty() ? kind.title() : detail, color);
        audit.client(session.clientId(), "event", kind.wireName());
    }

    private void handleScreenshot(ClientSession session, Envelope envelope) {
        Payloads.Screenshot shot = Envelope.GSON.fromJson(envelope.data, Payloads.Screenshot.class);
        if (shot == null || shot.image == null) {
            return;
        }
        if (!screenshotLimiter.tryAcquire("screenshots")) {
            LOG.warn("Dropping an interval screenshot: upload rate limit reached.");
            return;
        }
        byte[] bytes = decodeImage(shot);
        if (bytes == null) {
            return;
        }
        String caption = String.format("%s screenshot • %s",
                "requested".equals(shot.reason) ? "Requested" : "Interval",
                describeContext(cache.status(session.clientId())));
        publisher.publishScreenshot(bytes, shot.format, caption);
    }

    /** Decodes and size-checks an incoming screenshot. Returns null if it fails any check. */
    private byte[] decodeImage(Payloads.Screenshot shot) {
        int limit = config().limits.maxScreenshotBytes;
        // Base64 inflates by 4/3; reject before allocating if it cannot possibly fit.
        if (shot.image.length() > (limit / 3) * 4 + 16) {
            LOG.warn("Rejecting an oversized screenshot ({} base64 chars).", shot.image.length());
            return null;
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(shot.image);
        } catch (IllegalArgumentException ex) {
            LOG.warn("Rejecting a screenshot with invalid base64.");
            return null;
        }
        if (bytes.length == 0 || bytes.length > limit) {
            LOG.warn("Rejecting a screenshot of {} bytes (limit {}).", bytes.length, limit);
            return null;
        }
        if (!looksLikeImage(bytes)) {
            LOG.warn("Rejecting a screenshot whose bytes are not a PNG or JPEG.");
            return null;
        }
        return bytes;
    }

    /**
     * Magic-number check. The mod only ever produces PNG or JPEG; refusing anything else means a
     * misbehaving or tampered-with client cannot get an arbitrary file uploaded to the channel.
     */
    private static boolean looksLikeImage(byte[] bytes) {
        if (bytes.length < 8) {
            return false;
        }
        boolean png = (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
        boolean jpeg = (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
        return png || jpeg;
    }

    private static String describeContext(Payloads.Status status) {
        if (status == null) {
            return "no status yet";
        }
        StringBuilder sb = new StringBuilder();
        if (status.username != null) {
            sb.append(DiscordText.sanitize(status.username, 32));
        }
        if (status.dimension != null) {
            if (sb.length() > 0) {
                sb.append(" in ");
            }
            sb.append(Embeds.formatDimension(status.dimension));
        }
        return sb.length() == 0 ? "screenshot" : sb.toString();
    }

    // ---- operations invoked by slash commands ------------------------------------------------

    /** The connected client to act on. Empty when none (or more than one) is connected. */
    public Optional<ClientSession> activeSession() {
        MonitorServer s = this.server;
        if (s == null) {
            return Optional.empty();
        }
        List<ClientSession> sessions = s.authenticatedSessions();
        if (sessions.isEmpty()) {
            return Optional.empty();
        }
        // With several clients, prefer the one that has sent a status most recently.
        return sessions.stream().max(java.util.Comparator.comparingLong(
                session -> cache.lastSeenMs(session.clientId())));
    }

    public List<ClientSession> connectedSessions() {
        MonitorServer s = this.server;
        return s == null ? List.of() : s.authenticatedSessions();
    }

    /** Sends a command to the client and waits, with the configured timeout. */
    public CompletableFuture<Envelope> ask(String command, JsonObject args) {
        Optional<ClientSession> session = activeSession();
        if (session.isEmpty()) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("No Minecraft client is connected."));
        }
        return session.get().request(command, args)
                .orTimeout(config().limits.commandTimeoutSeconds, TimeUnit.SECONDS);
    }

    /** Convenience: ask for a payload of a specific type. */
    public <T> CompletableFuture<T> askFor(String command, JsonObject args, Class<T> type) {
        return ask(command, args).thenApply(response -> {
            if (response.data != null && response.data.has("error")) {
                throw new CompletionException(new IllegalStateException(
                        DiscordText.sanitize(response.data.get("error").getAsString(), 200)));
            }
            return Envelope.GSON.fromJson(response.data, type);
        });
    }

    /**
     * Requests a screenshot on demand. Enforces the same rate limit as interval screenshots plus
     * the "screenshots disabled" switch, so {@code /screenshot} cannot be used to bypass either.
     */
    public CompletableFuture<Payloads.Screenshot> requestScreenshot() {
        BotConfig config = config();
        if (!config.monitoring.enabled) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Monitoring is disabled. Enable it with `/monitoring enable`."));
        }
        if (!config.monitoring.screenshotsEnabled || !Boolean.TRUE.equals(config.privacy.shareScreenshots)) {
            return CompletableFuture.failedFuture(new IllegalStateException(
                    "Screenshots are disabled. Turn them on with "
                            + "`/setscreenshotinterval seconds:<n>` or `/privacy set key:shareScreenshots value:true`."));
        }
        if (!screenshotLimiter.tryAcquire("screenshots")) {
            long retry = screenshotLimiter.retryAfterSeconds("screenshots");
            return CompletableFuture.failedFuture(new IllegalStateException(
                    "Screenshot rate limit reached. Try again in " + retry + "s."));
        }
        JsonObject args = new JsonObject();
        args.addProperty("reason", "requested");
        return askFor(Protocol.Command.TAKE_SCREENSHOT, args, Payloads.Screenshot.class);
    }

    /** Decodes and validates a screenshot payload for direct reply to a slash command. */
    public byte[] validateScreenshot(Payloads.Screenshot shot) {
        return decodeImage(shot);
    }

    /** Pushes the current monitoring/privacy settings to every connected client. */
    public void pushSettings() {
        MonitorServer s = this.server;
        if (s == null) {
            return;
        }
        BotConfig config = config();
        JsonObject settings = new JsonObject();
        settings.addProperty("monitoringEnabled", config.monitoring.enabled);
        settings.addProperty("statusIntervalSeconds", config.monitoring.statusIntervalSeconds);
        settings.addProperty("screenshotsEnabled", config.monitoring.screenshotsEnabled);
        settings.addProperty("screenshotIntervalSeconds", config.monitoring.screenshotIntervalSeconds);
        settings.addProperty("minScreenshotIntervalSeconds", config.monitoring.minScreenshotIntervalSeconds);
        settings.addProperty("maxScreenshotBytes", config.limits.maxScreenshotBytes);
        settings.add("privacy", Envelope.GSON.toJsonTree(config.privacy).getAsJsonObject());
        s.broadcastConfig(settings);
    }

    /** Turns monitoring on or off, persists it, tells the client, and announces it. */
    public void setMonitoring(boolean enabled, String byUserTag) {
        configStore.update(c -> c.monitoring.enabled = enabled);
        pushSettings();
        publisher.publishAlways(NotifyEvent.MONITORING_CHANGED,
                (enabled ? "🟢 Monitoring **enabled**" : "🔴 Monitoring **disabled**")
                        + " by " + DiscordText.sanitize(byUserTag, 64)
                        + (enabled ? ". The in-game overlay will show that monitoring is active." : "."),
                enabled ? Embeds.OK : Embeds.NEUTRAL);
        audit.security("monitoring", (enabled ? "enabled" : "disabled") + " by " + byUserTag);
    }

    /** Changes the screenshot cadence. 0 disables screenshots entirely. */
    public void setScreenshotInterval(int seconds) {
        configStore.update(c -> {
            if (seconds <= 0) {
                c.monitoring.screenshotIntervalSeconds = 0;
                c.monitoring.screenshotsEnabled = false;
            } else {
                c.monitoring.screenshotIntervalSeconds = seconds;
                c.monitoring.screenshotsEnabled = true;
            }
        });
        pushSettings();
    }

    /** Sets one privacy flag. Returns false for an unknown key. */
    public boolean setPrivacy(String key, boolean value) {
        final boolean[] ok = {false};
        configStore.update(c -> ok[0] = c.setPrivacyFlag(key, value));
        if (ok[0]) {
            pushSettings();
        }
        return ok[0];
    }

    /** Disconnects a client without revoking its credentials -- it may reconnect. */
    public boolean disconnectClient(String clientId, String reason) {
        MonitorServer s = this.server;
        if (s == null) {
            return false;
        }
        audit.client(clientId, "disconnect_requested", reason);
        return s.disconnectClient(clientId, reason);
    }

    /** Revokes a client's credentials, drops its connection, and forgets its cached data. */
    public boolean revokeClient(String clientId, String reason) {
        boolean revoked = pairing.revoke(clientId, reason);
        if (revoked) {
            MonitorServer s = this.server;
            if (s != null) {
                s.disconnectClient(clientId, "credentials revoked");
            }
            cache.forget(clientId);
            audit.security("revoke", "client=" + clientId + " reason=" + reason);
        }
        return revoked;
    }

    /** Periodic tick: flush the "n lines suppressed" summary and sweep limiter state. */
    public void housekeeping() {
        int suppressed = chatFilter.drainSuppressedCount();
        publisher.publishSuppressedSummary(suppressed);
        screenshotLimiter.sweep();
        MonitorServer s = this.server;
        if (s != null) {
            s.housekeeping();
        }
    }

    public ClientStateCache cache() {
        return cache;
    }

    public PairingManager pairing() {
        return pairing;
    }

    public EventPublisher publisher() {
        return publisher;
    }

    /** Friendly label for a client id, falling back to the id itself. */
    public String labelFor(String clientId) {
        return pairing.find(clientId).map(c -> c.label).orElse(clientId);
    }

    public Optional<PairedClient> clientRecord(String clientId) {
        return pairing.find(clientId);
    }
}
