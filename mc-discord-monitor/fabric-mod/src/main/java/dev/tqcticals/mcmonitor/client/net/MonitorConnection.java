package dev.tqcticals.mcmonitor.client.net;

import com.google.gson.JsonObject;
import dev.tqcticals.mcmonitor.client.config.ConfigManager;
import dev.tqcticals.mcmonitor.client.config.Credentials;
import dev.tqcticals.mcmonitor.client.config.ModConfig;
import dev.tqcticals.mcmonitor.client.protocol.Envelope;
import dev.tqcticals.mcmonitor.client.protocol.Protocol;
import dev.tqcticals.mcmonitor.client.protocol.ProtocolException;
import dev.tqcticals.mcmonitor.client.protocol.Signer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The mod's side of the link: a WebSocket client built on the JDK's own
 * {@link java.net.http.WebSocket}.
 *
 * <h2>Why the JDK client rather than a library</h2>
 * Adding a WebSocket library to a Fabric mod means bundling it with jar-in-jar, where it can clash
 * with another mod's copy of the same classes. Java 11+ ships a perfectly good WebSocket client, so
 * the mod has <em>zero</em> third-party dependencies: WebSocket from the JDK, Gson and SLF4J from
 * Minecraft's own classpath.
 *
 * <h2>Threading</h2>
 * Callbacks arrive on the HttpClient's executor, never on the Minecraft client thread. Everything
 * here is thread-safe on its own, and {@link ConnectionListener} implementations are responsible
 * for hopping back to the client thread before touching the game.
 *
 * <h2>Reconnection</h2>
 * Any drop that is not a deliberate shutdown schedules a retry with exponential backoff and jitter
 * (5s, 10s, 20s, 40s, capped at 60s). Two conditions stop retrying permanently, because retrying
 * would be pointless and noisy: credentials were revoked, and the certificate pin does not match.
 *
 * <h2>Fragmentation</h2>
 * Screenshots are megabytes of base64. Outgoing frames are split into 16 KiB fragments so a large
 * send never allocates a second full copy of the payload, and incoming fragments are reassembled
 * with a hard size cap so a hostile server cannot make the client allocate without bound.
 */
public final class MonitorConnection {

    private static final Logger LOG = LoggerFactory.getLogger("mcmonitor/net");

    /** Outgoing text is split into fragments of this size. */
    private static final int SEND_FRAGMENT_CHARS = 16 * 1024;

    /** Backoff schedule in milliseconds; the last entry repeats. */
    private static final long[] BACKOFF_MS = {5_000, 10_000, 20_000, 40_000, 60_000};

    public enum State {
        DISCONNECTED,
        CONNECTING,
        HANDSHAKING,
        AUTHENTICATED,
        WAITING_TO_RECONNECT,
        STOPPED
    }

    private final ConfigManager configManager;
    private final ConnectionListener listener;
    private final ScheduledExecutorService scheduler;

    private volatile HttpClient httpClient;
    private volatile WebSocket webSocket;
    private volatile State state = State.DISCONNECTED;
    private volatile String challengeNonce;
    private volatile byte[] apiKey;
    private volatile String clientId;
    private volatile String lastError;

    /** Set by {@code /mcmonitor pair <code>}; consumed by the next handshake. */
    private volatile String pendingPairingCode;

    /** True once the user has asked to stop; suppresses all reconnection. */
    private final AtomicBoolean shuttingDown = new AtomicBoolean(false);

    private final AtomicInteger attempt = new AtomicInteger();

    /** Reassembly buffer for fragmented inbound text. */
    private final StringBuilder inbound = new StringBuilder();

    /** Serialises sends: the JDK forbids a second sendText before the previous one completes. */
    private final Object sendLock = new Object();
    private CompletableFuture<?> sendChain = CompletableFuture.completedFuture(null);

    /** Replay protection for server-to-client frames, mirroring what the bot does to us. */
    private final Map<String, Long> seenIds = new ConcurrentHashMap<>();

    public MonitorConnection(ConfigManager configManager, ConnectionListener listener) {
        this.configManager = configManager;
        this.listener = listener;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "mcmonitor-net");
            thread.setDaemon(true);
            return thread;
        });
    }

    public State state() {
        return state;
    }

    public boolean isAuthenticated() {
        return state == State.AUTHENTICATED;
    }

    public String lastError() {
        return lastError;
    }

    public String clientId() {
        return clientId;
    }

    /** Stages a pairing code for the next connection attempt, then (re)connects immediately. */
    public void pairWith(String code) {
        this.pendingPairingCode = code;
        shuttingDown.set(false);
        attempt.set(0);
        reconnectNow();
    }

    /** Drops any current connection and connects again straight away. */
    public void reconnectNow() {
        closeSocket("reconnecting");
        scheduler.execute(this::connect);
    }

    /** Starts the connection loop. Safe to call more than once. */
    public void start() {
        shuttingDown.set(false);
        scheduler.execute(this::connect);
    }

    /**
     * Stops connecting: sends a goodbye, closes the socket, and suppresses reconnection.
     *
     * <p>The scheduler is deliberately left running so a later {@link #pairWith(String)} or
     * {@link #start()} can bring the connection back up in the same game session -- unpairing and
     * pairing again must not require a restart. Use {@link #shutdown()} when the game is closing.
     */
    public void stop(String reason) {
        if (!shuttingDown.compareAndSet(false, true)) {
            return;
        }
        state = State.STOPPED;
        WebSocket socket = this.webSocket;
        if (socket != null && isAuthenticated()) {
            try {
                JsonObject data = new JsonObject();
                data.addProperty("reason", reason);
                sendSigned(Envelope.of(Protocol.BYE, data));
            } catch (RuntimeException ignored) {
                // Best effort -- we are closing regardless.
            }
        }
        closeSocket(reason);
    }

    /** Stops and releases the scheduler thread. Called once, when Minecraft is shutting down. */
    public void shutdown() {
        stop("Minecraft is closing");
        scheduler.shutdownNow();
    }

    // ---- connection --------------------------------------------------------------------------

    private void connect() {
        if (shuttingDown.get()) {
            return;
        }
        ModConfig config = configManager.config();
        if (!config.enabled) {
            state = State.DISCONNECTED;
            return;
        }
        if (!config.hasServerUrl()) {
            state = State.DISCONNECTED;
            lastError = "No bot URL configured. Run /mcmonitor connect wss://host:port";
            return;
        }

        URI uri;
        try {
            uri = URI.create(config.serverUrl);
        } catch (IllegalArgumentException ex) {
            fatal("The configured bot URL is not valid: " + config.serverUrl);
            return;
        }
        if (!"ws".equalsIgnoreCase(uri.getScheme()) && !"wss".equalsIgnoreCase(uri.getScheme())) {
            fatal("The bot URL must start with ws:// or wss://");
            return;
        }
        if ("ws".equalsIgnoreCase(uri.getScheme()) && !isLoopback(uri.getHost())) {
            fatal("Refusing to connect: ws:// is unencrypted and " + uri.getHost()
                    + " is not this machine. Use wss:// for anything off-box.");
            return;
        }

        state = State.CONNECTING;
        synchronized (inbound) {
            inbound.setLength(0);
        }

        try {
            HttpClient.Builder builder = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10));
            if ("wss".equalsIgnoreCase(uri.getScheme())) {
                builder.sslContext(PinnedTrust.build(config.serverFingerprintSha256));
            }
            httpClient = builder.build();

            LOG.info("Connecting to {}…", uri);
            httpClient.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(15))
                    .buildAsync(uri, new SocketListener())
                    .whenComplete((socket, error) -> {
                        if (error != null) {
                            handleConnectFailure(error);
                        } else {
                            webSocket = socket;
                            state = State.HANDSHAKING;
                            LOG.info("WebSocket open; waiting for the server challenge.");
                        }
                    });
        } catch (GeneralSecurityException ex) {
            fatal("TLS setup failed: " + ex.getMessage());
        } catch (RuntimeException ex) {
            handleConnectFailure(ex);
        }
    }

    private void handleConnectFailure(Throwable error) {
        Throwable cause = error.getCause() == null ? error : error.getCause();
        String message = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();

        if (cause instanceof java.security.cert.CertificateException
                || message.contains("pinned fingerprint")) {
            // Retrying cannot fix a pin mismatch, and quietly retrying against a possibly
            // intercepted endpoint is exactly the wrong behaviour.
            fatal("TLS certificate check failed. " + message);
            return;
        }
        lastError = message;
        LOG.warn("Could not connect: {}", message);
        scheduleReconnect(message);
    }

    /** Reports an unrecoverable problem and stops trying. */
    private void fatal(String message) {
        lastError = message;
        state = State.STOPPED;
        shuttingDown.set(true);
        LOG.error("{}", message);
        listener.onNotice(message, true);
    }

    private void scheduleReconnect(String reason) {
        if (shuttingDown.get()) {
            return;
        }
        ModConfig config = configManager.config();
        if (!config.autoReconnect) {
            state = State.DISCONNECTED;
            listener.onDisconnected(reason, false);
            return;
        }
        int index = Math.min(attempt.getAndIncrement(), BACKOFF_MS.length - 1);
        long base = BACKOFF_MS[index];
        // Jitter avoids a thundering herd if several clients come back at once after an outage.
        long delay = base + ThreadLocalRandom.current().nextLong(0, Math.max(1, base / 4));
        state = State.WAITING_TO_RECONNECT;
        LOG.info("Reconnecting in {}s (attempt {}).", delay / 1000, attempt.get());
        listener.onDisconnected(reason, true);
        try {
            scheduler.schedule(this::connect, delay, TimeUnit.MILLISECONDS);
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // The scheduler is shutting down; nothing to retry into.
        }
    }

    private void closeSocket(String reason) {
        WebSocket socket = this.webSocket;
        this.webSocket = null;
        if (socket != null) {
            try {
                socket.sendClose(WebSocket.NORMAL_CLOSURE, truncateCloseReason(reason));
            } catch (RuntimeException ignored) {
                socket.abort();
            }
        }
        if (state != State.STOPPED) {
            state = State.DISCONNECTED;
        }
    }

    /** WebSocket close reasons are limited to 123 bytes. */
    private static String truncateCloseReason(String reason) {
        String value = reason == null ? "closing" : reason;
        return value.length() > 100 ? value.substring(0, 100) : value;
    }

    // ---- sending -----------------------------------------------------------------------------

    /** Signs and queues an envelope. Silently drops if not authenticated. */
    public void sendSigned(Envelope envelope) {
        byte[] key = this.apiKey;
        if (key == null) {
            LOG.debug("Not sending {} -- no key yet.", envelope.type);
            return;
        }
        envelope.clientId = clientId;
        Signer.sign(envelope, key);
        enqueue(envelope.toJson());
    }

    /** Queues an unsigned envelope. Only used for the two pre-auth handshake frames. */
    private void sendUnsigned(Envelope envelope) {
        enqueue(envelope.toJson());
    }

    /**
     * Appends a text message to the send queue.
     *
     * <p>The JDK requires that a {@code sendText} not be invoked until the previous one's future
     * completes, so sends are chained rather than fired concurrently. Large payloads go out as
     * fragments.
     */
    private void enqueue(String text) {
        WebSocket socket = this.webSocket;
        if (socket == null) {
            return;
        }
        if (text.length() > Protocol.MAX_MESSAGE_BYTES) {
            LOG.warn("Refusing to send an oversized frame ({} chars).", text.length());
            return;
        }
        synchronized (sendLock) {
            sendChain = sendChain
                    .thenCompose(ignored -> sendFragmented(socket, text))
                    .exceptionally(error -> {
                        LOG.warn("Send failed: {}", error.getMessage());
                        // Let the close/error callback drive reconnection; just unblock the chain.
                        return null;
                    });
        }
    }

    private static CompletionStage<?> sendFragmented(WebSocket socket, String text) {
        if (text.length() <= SEND_FRAGMENT_CHARS) {
            return socket.sendText(text, true);
        }
        CompletableFuture<WebSocket> chain = CompletableFuture.completedFuture(socket);
        int total = text.length();
        for (int start = 0; start < total; start += SEND_FRAGMENT_CHARS) {
            final int from = start;
            final int to = Math.min(total, start + SEND_FRAGMENT_CHARS);
            final boolean last = to >= total;
            chain = chain.thenCompose(ws -> ws.sendText(text.subSequence(from, to), last));
        }
        return chain;
    }

    // ---- receiving ---------------------------------------------------------------------------

    /** The JDK WebSocket callback surface. */
    private final class SocketListener implements WebSocket.Listener {

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            webSocket.request(1);
            String complete = null;
            synchronized (inbound) {
                if (inbound.length() + data.length() > Protocol.MAX_MESSAGE_BYTES) {
                    inbound.setLength(0);
                    LOG.warn("Discarding an oversized inbound message.");
                    return null;
                }
                inbound.append(data);
                if (last) {
                    complete = inbound.toString();
                    inbound.setLength(0);
                }
            }
            if (complete != null) {
                handleMessage(complete);
            }
            return null;
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket webSocket, java.nio.ByteBuffer data, boolean last) {
            webSocket.request(1);
            // The protocol is JSON text only; binary frames are not part of it.
            LOG.debug("Ignoring an unexpected binary frame.");
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            String why = (reason == null || reason.isBlank()) ? ("code " + statusCode) : reason;
            LOG.info("Connection closed: {}", why);
            MonitorConnection.this.webSocket = null;
            apiKey = null;
            if (state != State.STOPPED) {
                scheduleReconnect(why);
            }
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
            LOG.warn("WebSocket error: {}", message);
            MonitorConnection.this.webSocket = null;
            apiKey = null;
            if (state != State.STOPPED) {
                scheduleReconnect(message);
            }
        }
    }

    /** Parses and routes one complete inbound message. */
    private void handleMessage(String raw) {
        Envelope envelope;
        try {
            envelope = Envelope.parse(raw);
        } catch (ProtocolException ex) {
            LOG.warn("Discarding a malformed frame from the bot: {}", ex.code());
            return;
        }

        if (envelope.v != Protocol.VERSION) {
            fatal("The bot speaks protocol v" + envelope.v + " but this mod speaks v" + Protocol.VERSION
                    + ". Update whichever is older.");
            return;
        }

        try {
            switch (envelope.type) {
                case Protocol.CHALLENGE -> handleChallenge(envelope);
                case Protocol.PAIR_RESULT -> handlePairResult(envelope);
                case Protocol.AUTH_OK -> handleAuthOk(envelope);
                case Protocol.ERROR -> handleError(envelope);
                case Protocol.CMD_REQUEST, Protocol.CONFIG_PUSH -> handleAuthenticatedFrame(envelope);
                default -> LOG.debug("Ignoring frame type '{}'.", envelope.type);
            }
        } catch (RuntimeException ex) {
            LOG.error("Failed to handle a {} frame: {}", envelope.type, ex.toString());
        }
    }

    private void handleChallenge(Envelope envelope) {
        challengeNonce = optString(envelope.data, "nonce");
        if (challengeNonce == null) {
            LOG.warn("The server's challenge had no nonce.");
            closeSocket("bad challenge");
            return;
        }

        String code = this.pendingPairingCode;
        Credentials credentials = configManager.credentials();

        if (code != null) {
            // Pairing takes priority: the user explicitly asked to re-pair.
            JsonObject data = new JsonObject();
            data.addProperty("pairingCode", code);
            data.addProperty("clientName", configManager.config().clientName);
            data.addProperty("modVersion", modVersion());
            data.addProperty("minecraftVersion", minecraftVersion());
            sendUnsigned(Envelope.of(Protocol.PAIR_REQUEST, data));
            return;
        }

        if (!credentials.isPaired()) {
            listener.onNotice("This client is not paired yet. In Discord run /pair new, then in game "
                    + "run /mcmonitor pair <code>.", true);
            closeSocket("not paired");
            shuttingDown.set(true);
            state = State.DISCONNECTED;
            return;
        }

        sendAuth(credentials);
    }

    private void handlePairResult(Envelope envelope) {
        String newClientId = optString(envelope.data, "clientId");
        String newApiKey = optString(envelope.data, "apiKey");
        if (newClientId == null || newApiKey == null) {
            LOG.warn("The pairing reply was incomplete.");
            closeSocket("bad pair result");
            return;
        }
        // The code is single-use; drop it whether or not the rest succeeds.
        this.pendingPairingCode = null;

        configManager.saveCredentials(newClientId, newApiKey, configManager.config().serverUrl);
        listener.onNotice("Paired successfully as " + newClientId + ".", false);
        sendAuth(configManager.credentials());
    }

    private void sendAuth(Credentials credentials) {
        byte[] key = Signer.decodeKey(credentials.apiKey);
        JsonObject data = new JsonObject();
        data.addProperty("clientId", credentials.clientId);
        data.addProperty("proof", Signer.authProof(key, challengeNonce, credentials.clientId));
        data.addProperty("modVersion", modVersion());
        data.addProperty("minecraftVersion", minecraftVersion());
        // The proof frame itself is unsigned: the proof *is* the credential.
        sendUnsigned(Envelope.of(Protocol.AUTH, data));
    }

    private void handleAuthOk(Envelope envelope) {
        Credentials credentials = configManager.credentials();
        if (!credentials.isPaired()) {
            return;
        }
        byte[] key = Signer.decodeKey(credentials.apiKey);
        if (!Signer.verify(envelope, key)) {
            fatal("The bot's auth confirmation failed its signature check. Refusing to continue.");
            return;
        }
        this.apiKey = key;
        this.clientId = credentials.clientId;
        this.state = State.AUTHENTICATED;
        this.attempt.set(0);
        this.lastError = null;
        LOG.info("Authenticated with the Discord bot as {}.", clientId);
        listener.onAuthenticated(envelope.data);
    }

    private void handleError(Envelope envelope) {
        String code = optString(envelope.data, "code");
        String message = optString(envelope.data, "message");
        String text = (code == null ? "error" : code) + (message == null ? "" : ": " + message);
        LOG.warn("The bot reported: {}", text);
        lastError = text;

        if (Protocol.ErrorCode.REVOKED.equals(code)) {
            // Retrying with a revoked key is pointless; clear it and stop.
            configManager.clearCredentials();
            fatal("This client's credentials were revoked from Discord. Pair again with "
                    + "/pair new followed by /mcmonitor pair <code>.");
            return;
        }
        if (Protocol.ErrorCode.BAD_PAIRING_CODE.equals(code)) {
            this.pendingPairingCode = null;
            listener.onNotice("That pairing code was rejected (wrong, expired or already used). "
                    + "Generate a new one with /pair new in Discord.", true);
            return;
        }
        if (Protocol.ErrorCode.UNAUTHORIZED.equals(code)) {
            listener.onNotice("The bot refused this client's credentials. If you revoked and re-paired, "
                    + "run /mcmonitor unpair and pair again.", true);
        }
        if (Protocol.ErrorCode.PROTOCOL_VERSION.equals(code)) {
            fatal("Protocol version mismatch with the bot. Update the mod or the bot so both match.");
        }
    }

    /**
     * Validates and dispatches a frame that must be authenticated: signature, freshness and
     * uniqueness are all checked before the listener sees it.
     */
    private void handleAuthenticatedFrame(Envelope envelope) {
        byte[] key = this.apiKey;
        if (key == null || !isAuthenticated()) {
            LOG.warn("Ignoring a {} frame received before authentication.", envelope.type);
            return;
        }
        if (!Signer.verify(envelope, key)) {
            LOG.warn("Ignoring a {} frame with a bad signature.", envelope.type);
            return;
        }
        long skew = Math.abs(System.currentTimeMillis() - envelope.ts);
        if (skew > Protocol.MAX_CLOCK_SKEW_MS) {
            LOG.warn("Ignoring a {} frame that is {}s out of date.", envelope.type, skew / 1000);
            return;
        }
        if (!recordId(envelope.id)) {
            LOG.warn("Ignoring a replayed {} frame.", envelope.type);
            return;
        }

        if (Protocol.CONFIG_PUSH.equals(envelope.type)) {
            listener.onSettings(envelope.data);
        } else {
            listener.onCommand(envelope);
        }
    }

    /** Replay cache: returns false if this id has been seen inside the TTL. */
    private boolean recordId(String id) {
        long now = System.currentTimeMillis();
        if (seenIds.size() > 2048) {
            seenIds.entrySet().removeIf(entry -> now - entry.getValue() > Protocol.NONCE_TTL_MS);
            if (seenIds.size() > 4096) {
                seenIds.clear();
            }
        }
        return seenIds.putIfAbsent(id, now) == null;
    }

    // ---- helpers -----------------------------------------------------------------------------

    private static String optString(JsonObject object, String key) {
        return object != null && object.has(key) && object.get(key).isJsonPrimitive()
                ? object.get(key).getAsString() : null;
    }

    private static boolean isLoopback(String host) {
        if (host == null) {
            return false;
        }
        return host.equals("127.0.0.1") || host.equals("::1") || host.equalsIgnoreCase("localhost");
    }

    private static String modVersion() {
        return net.fabricmc.loader.api.FabricLoader.getInstance()
                .getModContainer("mcmonitor")
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
    }

    private static String minecraftVersion() {
        return net.fabricmc.loader.api.FabricLoader.getInstance()
                .getModContainer("minecraft")
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
    }
}
