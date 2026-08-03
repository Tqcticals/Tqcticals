package dev.tqcticals.mcmonitor.bot.ws;

import com.google.gson.JsonObject;
import dev.tqcticals.mcmonitor.bot.protocol.Envelope;
import dev.tqcticals.mcmonitor.bot.protocol.Protocol;
import dev.tqcticals.mcmonitor.bot.protocol.Signer;
import dev.tqcticals.mcmonitor.bot.util.Secrets;
import org.java_websocket.WebSocket;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-connection state for one Minecraft client.
 *
 * <p>A session starts unauthenticated: it holds only the challenge nonce it handed out. Once the
 * mod proves possession of the API key, {@link #authenticate} attaches the client id and key, and
 * from then on every inbound frame is signature-checked and every outbound frame is signed.
 *
 * <p>{@link #pending} correlates request/response pairs. A slash command sends a
 * {@code cmd_request} and parks a future here; the matching {@code cmd_response} completes it. The
 * map is keyed by the request's message id, which the mod echoes in {@code corr}.
 */
public final class ClientSession {

    private final WebSocket socket;
    private final String challengeNonce;
    private final long connectedAtMs;

    private volatile String clientId;
    private volatile byte[] apiKey;
    private volatile boolean authenticated;

    /** Only relevant before auth: how many pairing/auth attempts this socket has burned. */
    private int handshakeAttempts;

    private final NonceCache nonces = new NonceCache(4096);
    private final Map<String, CompletableFuture<Envelope>> pending = new ConcurrentHashMap<>();

    public ClientSession(WebSocket socket) {
        this.socket = socket;
        this.challengeNonce = Secrets.newNonce();
        this.connectedAtMs = System.currentTimeMillis();
    }

    public WebSocket socket() {
        return socket;
    }

    public String challengeNonce() {
        return challengeNonce;
    }

    public String clientId() {
        return clientId;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public long connectedAtMs() {
        return connectedAtMs;
    }

    public NonceCache nonces() {
        return nonces;
    }

    public int bumpHandshakeAttempts() {
        return ++handshakeAttempts;
    }

    /** Promotes the session to authenticated. Called only after the HMAC proof verifies. */
    public void authenticate(String clientId, byte[] apiKey) {
        this.clientId = clientId;
        this.apiKey = apiKey;
        this.authenticated = true;
    }

    /** Signs and sends an envelope. No-op if the socket has already closed. */
    public void send(Envelope envelope) {
        if (apiKey != null) {
            envelope.clientId = clientId;
            Signer.sign(envelope, apiKey);
        }
        if (socket.isOpen()) {
            socket.send(envelope.toJson());
        }
    }

    /** Sends an unsigned envelope. Only legal before authentication (challenge, pair_result, error). */
    public void sendUnsigned(Envelope envelope) {
        if (socket.isOpen()) {
            socket.send(envelope.toJson());
        }
    }

    /** Verifies an inbound frame's signature against this session's key. */
    public boolean verify(Envelope envelope) {
        return apiKey != null && Signer.verify(envelope, apiKey);
    }

    /**
     * Sends a command and returns a future for the mod's reply.
     *
     * <p>The caller is responsible for applying a timeout (see
     * {@code CompletableFuture#orTimeout}); {@link #failAllPending} cleans up anything still parked
     * when the socket dies, so no caller can hang forever.
     */
    public CompletableFuture<Envelope> request(String command, JsonObject args) {
        JsonObject data = args == null ? new JsonObject() : args;
        data.addProperty("command", command);
        Envelope envelope = Envelope.of(Protocol.CMD_REQUEST, data);
        CompletableFuture<Envelope> future = new CompletableFuture<>();
        pending.put(envelope.id, future);
        // Whatever happens to the future, stop tracking it.
        future.whenComplete((r, t) -> pending.remove(envelope.id));
        try {
            send(envelope);
        } catch (RuntimeException ex) {
            pending.remove(envelope.id);
            future.completeExceptionally(ex);
        }
        return future;
    }

    /** Completes a parked request with the mod's response. Unknown correlations are ignored. */
    public void completeResponse(Envelope response) {
        if (response.corr == null) {
            return;
        }
        CompletableFuture<Envelope> future = pending.remove(response.corr);
        if (future != null) {
            future.complete(response);
        }
    }

    /** Fails every outstanding request, e.g. because the client disconnected. */
    public void failAllPending(String reason) {
        for (Map.Entry<String, CompletableFuture<Envelope>> entry : pending.entrySet()) {
            entry.getValue().completeExceptionally(new java.io.IOException(reason));
        }
        pending.clear();
    }

    public int pendingCount() {
        return pending.size();
    }

    /** Sends a terminal error and closes the socket. */
    public void closeWithError(String code, String humanMessage) {
        JsonObject data = new JsonObject();
        data.addProperty("code", code);
        data.addProperty("message", humanMessage);
        Envelope e = Envelope.of(Protocol.ERROR, data);
        if (authenticated) {
            send(e);
        } else {
            sendUnsigned(e);
        }
        socket.close(1008, code);
    }
}
