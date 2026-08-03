package dev.tqcticals.mcmonitor.bot.ws;

import com.google.gson.JsonObject;
import dev.tqcticals.mcmonitor.bot.BotConfig;
import dev.tqcticals.mcmonitor.bot.pairing.PairedClient;
import dev.tqcticals.mcmonitor.bot.pairing.PairingManager;
import dev.tqcticals.mcmonitor.bot.protocol.Envelope;
import dev.tqcticals.mcmonitor.bot.protocol.Protocol;
import dev.tqcticals.mcmonitor.bot.protocol.ProtocolException;
import dev.tqcticals.mcmonitor.bot.protocol.Signer;
import dev.tqcticals.mcmonitor.bot.util.Redaction;
import org.java_websocket.WebSocket;
import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.DefaultSSLWebSocketServerFactory;
import org.java_websocket.server.WebSocketServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLContext;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The WebSocket endpoint the Minecraft mod connects to.
 *
 * <h2>Why WebSockets</h2>
 * <ul>
 *   <li><b>The mod dials out.</b> A gaming PC sits behind NAT with no forwarded ports, so the
 *       machine that must be reachable is the bot's. WebSocket is a client-initiated upgrade over
 *       an ordinary HTTPS connection, so the mod can reach the bot from anywhere without the user
 *       touching their router.</li>
 *   <li><b>Bidirectional and push-based.</b> {@code /screenshot} needs the bot to ask the client
 *       for something <em>right now</em>, and status events need the client to push without being
 *       asked. HTTP polling would add latency in one direction and wasted traffic in the other;
 *       long-polling reinvents WebSocket badly.</li>
 *   <li><b>Message framing is built in.</b> Screenshots are megabytes; raw TCP would require a
 *       hand-rolled length-prefixed framing layer that is easy to get subtly wrong. WebSocket gives
 *       us fragmentation, reassembly and size limits for free.</li>
 *   <li><b>Liveness is built in.</b> Ping/pong control frames detect a half-open connection (laptop
 *       lid closed, Wi-Fi dropped) within seconds, which is what drives the "client disconnected"
 *       notification and the mod's reconnect loop.</li>
 *   <li><b>TLS is the same TLS.</b> {@code wss://} is HTTPS underneath, so certificate handling,
 *       ALPN and modern cipher suites come from the JDK rather than from us.</li>
 * </ul>
 *
 * <h2>Handshake</h2>
 * <ol>
 *   <li>Mod connects; server immediately sends {@code challenge} with a random per-connection nonce.</li>
 *   <li>If the mod has no credentials it sends {@code pair_request} with the one-time code; the
 *       server replies {@code pair_result} carrying a new clientId and API key.</li>
 *   <li>The mod sends {@code auth} with {@code HMAC(apiKey, nonce|clientId)}. Because the nonce is
 *       fresh per connection, a captured proof is worthless later.</li>
 *   <li>Server replies {@code auth_ok}; from here every frame in both directions is signed.</li>
 * </ol>
 */
public final class MonitorServer extends WebSocketServer {

    private static final Logger LOG = LoggerFactory.getLogger(MonitorServer.class);

    /** Socket attribute key for the session object. */
    private final Map<WebSocket, ClientSession> sessions = new ConcurrentHashMap<>();

    private final Supplier<BotConfig> configSupplier;
    private final PairingManager pairing;
    private final ClientEventListener listener;

    private final RateLimiter messageLimiter;
    private final RateLimiter pairLimiter;

    private volatile boolean running;

    public MonitorServer(BotConfig config,
                         Supplier<BotConfig> configSupplier,
                         PairingManager pairing,
                         ClientEventListener listener) {
        super(new InetSocketAddress(config.server.bindHost, config.server.port),
                Math.max(2, Runtime.getRuntime().availableProcessors() / 2),
                // A custom draft is used purely to cap the frame size. The empty-string subprotocol
                // must be in the accepted list: with an empty list, Draft_6455 matches no client at
                // all and every handshake is answered with an HTTP 404.
                Collections.singletonList(new Draft_6455(
                        Collections.emptyList(),
                        Collections.singletonList(new org.java_websocket.protocols.Protocol("")),
                        Protocol.MAX_MESSAGE_BYTES)));
        this.configSupplier = configSupplier;
        this.pairing = pairing;
        this.listener = listener;
        this.messageLimiter = new RateLimiter(config.limits.clientMessagesPer10s, 10);
        this.pairLimiter = new RateLimiter(config.limits.pairAttemptsPer10Minutes, 600);
        setReuseAddr(true);
        setConnectionLostTimeout(config.server.connectionLostTimeoutSeconds);
        setTcpNoDelay(true);
    }

    /** Wraps the listener in TLS. Must be called before {@link #start()}. */
    public void enableTls(SSLContext context) {
        setWebSocketFactory(new DefaultSSLWebSocketServerFactory(context));
    }

    private BotConfig config() {
        return configSupplier.get();
    }

    // ---- WebSocketServer callbacks -----------------------------------------------------------

    @Override
    public void onStart() {
        running = true;
        LOG.info("Monitor WebSocket server listening on {}:{}",
                getAddress().getHostString(), getPort());
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        BotConfig cfg = config();
        if (sessions.size() >= cfg.server.maxClients) {
            LOG.warn("Refusing connection from {}: client limit ({}) reached.",
                    remote(conn), cfg.server.maxClients);
            conn.close(1013, "server busy");
            return;
        }

        ClientSession session = new ClientSession(conn);
        sessions.put(conn, session);

        JsonObject data = new JsonObject();
        data.addProperty("nonce", session.challengeNonce());
        data.addProperty("serverTime", System.currentTimeMillis());
        data.addProperty("protocolVersion", Protocol.VERSION);
        session.sendUnsigned(Envelope.of(Protocol.CHALLENGE, data));

        LOG.info("Client connected from {} -- awaiting handshake.", remote(conn));
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        ClientSession session = sessions.get(conn);
        if (session == null) {
            conn.close(1011, "no session");
            return;
        }

        // Cheap guard before parsing: reject anything absurd outright.
        if (message.length() > Protocol.MAX_MESSAGE_BYTES) {
            session.closeWithError(Protocol.ErrorCode.TOO_LARGE, "frame exceeds the size limit");
            return;
        }

        try {
            Envelope envelope = Envelope.parse(message);
            handle(session, envelope);
        } catch (ProtocolException ex) {
            LOG.warn("Rejected frame from {}: {} ({})", remote(conn), ex.code(),
                    Redaction.scrub(ex.getMessage()));
            session.closeWithError(ex.code(), "frame rejected");
        } catch (RuntimeException ex) {
            // Never let a malformed payload take the server down.
            LOG.error("Unexpected failure handling a frame from {}: {}",
                    remote(conn), Redaction.scrub(String.valueOf(ex)));
            session.closeWithError(Protocol.ErrorCode.INTERNAL, "internal error");
        }
    }

    @Override
    public void onMessage(WebSocket conn, java.nio.ByteBuffer message) {
        // The protocol is JSON text only. Binary frames are not part of it, so refuse them rather
        // than trying to guess what they are.
        ClientSession session = sessions.get(conn);
        if (session != null) {
            session.closeWithError(Protocol.ErrorCode.MALFORMED, "binary frames are not supported");
        } else {
            conn.close(1003, "text frames only");
        }
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        ClientSession session = sessions.remove(conn);
        if (session == null) {
            return;
        }
        session.failAllPending("client disconnected");
        String why = (reason == null || reason.isBlank()) ? ("code " + code) : Redaction.scrub(reason);
        if (session.isAuthenticated()) {
            LOG.info("Client {} disconnected ({}).", session.clientId(), why);
            safeListener(() -> listener.onClientDisconnected(session, why));
        } else {
            LOG.info("Unauthenticated connection from {} closed ({}).", remote(conn), why);
        }
    }

    @Override
    public void onError(WebSocket conn, Exception ex) {
        if (conn == null) {
            LOG.error("WebSocket server error: {}", Redaction.scrub(String.valueOf(ex)));
        } else {
            LOG.warn("WebSocket error on {}: {}", remote(conn), Redaction.scrub(String.valueOf(ex)));
        }
    }

    // ---- frame handling ----------------------------------------------------------------------

    private void handle(ClientSession session, Envelope envelope) throws ProtocolException {
        if (envelope.v != Protocol.VERSION) {
            session.closeWithError(Protocol.ErrorCode.PROTOCOL_VERSION,
                    "server speaks protocol v" + Protocol.VERSION);
            return;
        }

        if (!session.isAuthenticated()) {
            handleHandshake(session, envelope);
            return;
        }

        // ---- authenticated path: every check applies to every frame --------------------------
        String limiterKey = session.clientId();
        if (!messageLimiter.tryAcquire(limiterKey)) {
            LOG.warn("Rate limiting client {} ({} frames/10s exceeded).",
                    session.clientId(), config().limits.clientMessagesPer10s);
            session.closeWithError(Protocol.ErrorCode.RATE_LIMIT, "too many frames");
            return;
        }
        if (!NonceCache.timestampAcceptable(envelope.ts)) {
            session.closeWithError(Protocol.ErrorCode.CLOCK_SKEW,
                    "timestamp outside the accepted window; check the system clock on both machines");
            return;
        }
        if (!session.nonces().checkAndRecord(envelope.id)) {
            LOG.warn("Replayed frame id from client {} -- dropping the connection.", session.clientId());
            session.closeWithError(Protocol.ErrorCode.REPLAY, "duplicate message id");
            return;
        }
        if (!session.verify(envelope)) {
            LOG.warn("Bad signature from client {} -- dropping the connection.", session.clientId());
            session.closeWithError(Protocol.ErrorCode.UNAUTHORIZED, "signature mismatch");
            return;
        }
        // A client may only ever speak for itself.
        if (!session.clientId().equals(envelope.clientId)) {
            session.closeWithError(Protocol.ErrorCode.UNAUTHORIZED, "clientId mismatch");
            return;
        }
        // Re-check revocation on every frame so /revoke takes effect immediately, not at next connect.
        Optional<PairedClient> record = pairing.find(session.clientId());
        if (record.isEmpty() || record.get().revoked) {
            session.closeWithError(Protocol.ErrorCode.REVOKED, "this client has been revoked");
            return;
        }

        switch (envelope.type) {
            case Protocol.CMD_RESPONSE -> session.completeResponse(envelope);
            case Protocol.BYE -> {
                LOG.info("Client {} said goodbye.", session.clientId());
                session.socket().close(1000, "client shutting down");
            }
            case Protocol.STATUS_UPDATE, Protocol.CHAT, Protocol.EVENT, Protocol.SCREENSHOT ->
                    safeListener(() -> listener.onClientMessage(session, envelope));
            default -> LOG.debug("Ignoring unexpected frame type '{}' from {}",
                    envelope.type, session.clientId());
        }
    }

    /** Handles the two frames a client may send before it is authenticated. */
    private void handleHandshake(ClientSession session, Envelope envelope) {
        if (session.bumpHandshakeAttempts() > 6) {
            session.closeWithError(Protocol.ErrorCode.UNAUTHORIZED, "too many handshake attempts");
            return;
        }
        if (!NonceCache.timestampAcceptable(envelope.ts)) {
            session.closeWithError(Protocol.ErrorCode.CLOCK_SKEW, "timestamp outside the accepted window");
            return;
        }

        switch (envelope.type) {
            case Protocol.PAIR_REQUEST -> handlePairRequest(session, envelope);
            case Protocol.AUTH -> handleAuth(session, envelope);
            default -> session.closeWithError(Protocol.ErrorCode.UNAUTHORIZED,
                    "expected pair_request or auth");
        }
    }

    private void handlePairRequest(ClientSession session, Envelope envelope) {
        String remote = remote(session.socket());
        if (!pairLimiter.tryAcquire("pairing")) {
            LOG.warn("Pairing attempt from {} refused: rate limit.", remote);
            session.closeWithError(Protocol.ErrorCode.RATE_LIMIT,
                    "too many pairing attempts; wait a few minutes");
            return;
        }

        String code = str(envelope.data, "pairingCode", 64);
        String label = str(envelope.data, "clientName", 64);
        String modVersion = str(envelope.data, "modVersion", 32);
        String mcVersion = str(envelope.data, "minecraftVersion", 32);

        PairingManager.PairResult result = pairing.redeem(code, label, modVersion, mcVersion);
        if (!result.ok()) {
            LOG.warn("Pairing from {} rejected: {}", remote, result.reason());
            session.closeWithError(Protocol.ErrorCode.BAD_PAIRING_CODE, result.reason());
            return;
        }

        PairedClient client = result.client();
        JsonObject data = new JsonObject();
        data.addProperty("clientId", client.clientId);
        data.addProperty("apiKey", client.apiKey);
        // Handing the key over is the one moment it crosses the wire. That is why TLS is mandatory
        // for any non-loopback bind, and why the code that authorised it was single-use.
        session.sendUnsigned(Envelope.reply(envelope, Protocol.PAIR_RESULT, data));
        LOG.info("Issued credentials to new client {} from {}.", client.clientId, remote);
        // The mod now continues with an `auth` frame on this same connection.
    }

    private void handleAuth(ClientSession session, Envelope envelope) {
        String clientId = str(envelope.data, "clientId", 64);
        String proof = str(envelope.data, "proof", 128);
        if (clientId == null || proof == null) {
            session.closeWithError(Protocol.ErrorCode.MALFORMED, "auth requires clientId and proof");
            return;
        }

        Optional<PairedClient> record = pairing.find(clientId);
        if (record.isEmpty()) {
            LOG.warn("Auth attempt for unknown client id from {}.", remote(session.socket()));
            session.closeWithError(Protocol.ErrorCode.UNAUTHORIZED, "unknown client");
            return;
        }
        if (record.get().revoked) {
            LOG.warn("Auth attempt from revoked client {}.", clientId);
            session.closeWithError(Protocol.ErrorCode.REVOKED,
                    "this client was revoked; re-pair with a new code");
            return;
        }

        byte[] key = Signer.decodeKey(record.get().apiKey);
        String expected = Signer.authProof(key, session.challengeNonce(), clientId);
        if (!Signer.constantTimeEquals(expected, proof)) {
            LOG.warn("Bad auth proof for client {} from {}.", clientId, remote(session.socket()));
            session.closeWithError(Protocol.ErrorCode.UNAUTHORIZED, "invalid proof");
            return;
        }

        // Only one live connection per paired client: a second one displaces the first, which keeps
        // a stale half-open socket from silently swallowing commands.
        for (Map.Entry<WebSocket, ClientSession> entry : sessions.entrySet()) {
            ClientSession other = entry.getValue();
            if (other != session && clientId.equals(other.clientId())) {
                LOG.info("Replacing an existing connection for client {}.", clientId);
                other.failAllPending("replaced by a newer connection");
                other.socket().close(1000, "replaced by a newer connection");
            }
        }

        session.authenticate(clientId, key);
        pairing.touch(clientId, str(envelope.data, "modVersion", 32),
                str(envelope.data, "minecraftVersion", 32));

        BotConfig cfg = config();
        JsonObject data = new JsonObject();
        data.addProperty("sessionId", session.challengeNonce());
        data.addProperty("monitoringEnabled", cfg.monitoring.enabled);
        data.addProperty("statusIntervalSeconds", cfg.monitoring.statusIntervalSeconds);
        data.addProperty("screenshotsEnabled", cfg.monitoring.screenshotsEnabled);
        data.addProperty("screenshotIntervalSeconds", cfg.monitoring.screenshotIntervalSeconds);
        data.addProperty("minScreenshotIntervalSeconds", cfg.monitoring.minScreenshotIntervalSeconds);
        data.addProperty("maxScreenshotBytes", cfg.limits.maxScreenshotBytes);
        data.add("privacy", Envelope.GSON.toJsonTree(cfg.privacy).getAsJsonObject());
        session.send(Envelope.reply(envelope, Protocol.AUTH_OK, data));

        LOG.info("Client {} authenticated from {}.", clientId, remote(session.socket()));
        safeListener(() -> listener.onClientAuthenticated(session));
    }

    // ---- outward API -------------------------------------------------------------------------

    /** Every currently authenticated session. */
    public List<ClientSession> authenticatedSessions() {
        List<ClientSession> list = new ArrayList<>();
        for (ClientSession s : sessions.values()) {
            if (s.isAuthenticated()) {
                list.add(s);
            }
        }
        return list;
    }

    /** The single active client, if exactly one is connected. */
    public Optional<ClientSession> primarySession() {
        List<ClientSession> list = authenticatedSessions();
        return list.size() == 1 ? Optional.of(list.get(0)) : Optional.empty();
    }

    public Optional<ClientSession> sessionFor(String clientId) {
        return authenticatedSessions().stream()
                .filter(s -> s.clientId().equals(clientId))
                .findFirst();
    }

    /** Pushes updated settings to every connected client. */
    public void broadcastConfig(JsonObject settings) {
        for (ClientSession session : authenticatedSessions()) {
            try {
                session.send(Envelope.of(Protocol.CONFIG_PUSH, settings.deepCopy()));
            } catch (RuntimeException ex) {
                LOG.warn("Could not push config to {}: {}", session.clientId(),
                        Redaction.scrub(String.valueOf(ex)));
            }
        }
    }

    /** Closes a client's connection, e.g. after {@code /disconnect} or {@code /revoke}. */
    public boolean disconnectClient(String clientId, String reason) {
        Optional<ClientSession> session = sessionFor(clientId);
        if (session.isEmpty()) {
            return false;
        }
        session.get().closeWithError(Protocol.ErrorCode.UNAUTHORIZED, reason);
        return true;
    }

    /** Periodic housekeeping: bound the memory used by limiter and nonce state. */
    public void housekeeping() {
        messageLimiter.sweep();
        pairLimiter.sweep();
        long now = System.currentTimeMillis();
        for (ClientSession s : sessions.values()) {
            s.nonces().purge(now);
        }
    }

    public boolean isRunning() {
        return running;
    }

    // ---- helpers -----------------------------------------------------------------------------

    /**
     * Reads a string field with a hard length cap. Returns null when absent, empty or over-long --
     * callers treat null as "not supplied" and reject rather than truncating silently.
     */
    private static String str(JsonObject data, String key, int maxLength) {
        if (data == null || !data.has(key) || !data.get(key).isJsonPrimitive()) {
            return null;
        }
        String value = data.get(key).getAsString();
        if (value.isEmpty() || value.getBytes(StandardCharsets.UTF_8).length > maxLength) {
            return null;
        }
        return value;
    }

    private static String remote(WebSocket conn) {
        try {
            InetSocketAddress address = conn.getRemoteSocketAddress();
            return address == null ? "unknown" : address.getHostString();
        } catch (RuntimeException ex) {
            return "unknown";
        }
    }

    /** Listener callbacks must never be able to kill a WebSocket worker thread. */
    private void safeListener(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            LOG.error("Listener threw: {}", Redaction.scrub(String.valueOf(ex)), ex);
        }
    }
}
