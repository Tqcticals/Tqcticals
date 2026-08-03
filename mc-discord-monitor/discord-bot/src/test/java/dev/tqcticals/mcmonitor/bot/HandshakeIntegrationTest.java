package dev.tqcticals.mcmonitor.bot;

import com.google.gson.JsonObject;
import dev.tqcticals.mcmonitor.bot.pairing.PairingManager;
import dev.tqcticals.mcmonitor.bot.protocol.Envelope;
import dev.tqcticals.mcmonitor.bot.protocol.Protocol;
import dev.tqcticals.mcmonitor.bot.protocol.Signer;
import dev.tqcticals.mcmonitor.bot.ws.ClientEventListener;
import dev.tqcticals.mcmonitor.bot.ws.ClientSession;
import dev.tqcticals.mcmonitor.bot.ws.MonitorServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end test of the pairing and authentication handshake.
 *
 * <p>This drives the real {@link MonitorServer} over a real loopback WebSocket, using the same
 * {@link java.net.http.WebSocket} client the Fabric mod uses. It therefore exercises the actual
 * wire protocol -- framing, canonical signing form, challenge/response, replay rejection -- rather
 * than a mock of it.
 */
class HandshakeIntegrationTest {

    private MonitorServer server;

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) {
            server.stop(1000);
            server = null;
        }
    }

    /** Collects what the server hands up to the application layer. */
    private static final class RecordingListener implements ClientEventListener {
        final CountDownLatch authenticated = new CountDownLatch(1);
        final List<Envelope> messages = new CopyOnWriteArrayList<>();
        final CountDownLatch messageArrived = new CountDownLatch(1);
        volatile String authenticatedClientId;

        @Override
        public void onClientAuthenticated(ClientSession session) {
            authenticatedClientId = session.clientId();
            authenticated.countDown();
        }

        @Override
        public void onClientDisconnected(ClientSession session, String reason) {
        }

        @Override
        public void onClientMessage(ClientSession session, Envelope envelope) {
            messages.add(envelope);
            messageArrived.countDown();
        }
    }

    /** Minimal mod-side client: receives complete text frames onto a queue. */
    private static final class TestClient implements WebSocket.Listener {
        final BlockingQueue<String> received = new ArrayBlockingQueue<>(64);
        private final StringBuilder buffer = new StringBuilder();

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            webSocket.request(1);
            buffer.append(data);
            if (last) {
                received.offer(buffer.toString());
                buffer.setLength(0);
            }
            return null;
        }

        Envelope next() throws Exception {
            String raw = received.poll(10, TimeUnit.SECONDS);
            assertNotNull(raw, "timed out waiting for a frame from the server");
            return Envelope.parse(raw);
        }

        /** Returns the next frame, or null if nothing arrives within the timeout. */
        String nextRawOrNull(long timeoutMs) throws Exception {
            return received.poll(timeoutMs, TimeUnit.MILLISECONDS);
        }
    }

    @Test
    @DisplayName("A client pairs with a one-time code, authenticates, and its signed data is accepted")
    void fullHandshake(@TempDir Path tempDir) throws Exception {
        BotConfig config = newConfig(freePort());
        PairingManager pairing = new PairingManager(tempDir.resolve("clients.json"),
                config.server.pairingCodeTtlSeconds);
        RecordingListener listener = new RecordingListener();

        server = new MonitorServer(config, () -> config, pairing, listener);
        server.start();
        awaitListening();

        String code = pairing.issueCode("999000111222333444");

        TestClient handler = new TestClient();
        WebSocket socket = connect(config, handler);

        // 1. The server opens with a challenge.
        Envelope challenge = handler.next();
        assertEquals(Protocol.CHALLENGE, challenge.type);
        String nonce = challenge.data.get("nonce").getAsString();
        assertFalse(nonce.isBlank());

        // 2. Redeem the pairing code.
        JsonObject pairData = new JsonObject();
        pairData.addProperty("pairingCode", code);
        pairData.addProperty("clientName", "Test client");
        pairData.addProperty("modVersion", "1.0.0");
        pairData.addProperty("minecraftVersion", "1.21.1");
        send(socket, Envelope.of(Protocol.PAIR_REQUEST, pairData));

        Envelope pairResult = handler.next();
        assertEquals(Protocol.PAIR_RESULT, pairResult.type);
        String clientId = pairResult.data.get("clientId").getAsString();
        byte[] apiKey = Signer.decodeKey(pairResult.data.get("apiKey").getAsString());
        assertTrue(clientId.startsWith("mc_"));
        assertEquals(32, apiKey.length, "the API key must be 256 bits");

        // 3. Prove possession of the key against the challenge nonce.
        JsonObject authData = new JsonObject();
        authData.addProperty("clientId", clientId);
        authData.addProperty("proof", Signer.authProof(apiKey, nonce, clientId));
        send(socket, Envelope.of(Protocol.AUTH, authData));

        Envelope authOk = handler.next();
        assertEquals(Protocol.AUTH_OK, authOk.type);
        assertTrue(Signer.verify(authOk, apiKey), "the server must sign auth_ok with our key");
        assertTrue(listener.authenticated.await(5, TimeUnit.SECONDS));
        assertEquals(clientId, listener.authenticatedClientId);

        // 4. A signed status update reaches the application layer.
        JsonObject status = new JsonObject();
        status.addProperty("online", true);
        status.addProperty("username", "Steve");
        Envelope update = Envelope.of(Protocol.STATUS_UPDATE, status);
        update.clientId = clientId;
        Signer.sign(update, apiKey);
        String updateJson = update.toJson();
        socket.sendText(updateJson, true).join();

        assertTrue(listener.messageArrived.await(5, TimeUnit.SECONDS),
                "the signed status update should have been delivered");
        assertEquals(Protocol.STATUS_UPDATE, listener.messages.get(0).type);
        assertEquals("Steve", listener.messages.get(0).data.get("username").getAsString());

        socket.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
    }

    @Test
    @DisplayName("A pairing code is single-use: the second attempt is refused")
    void pairingCodeIsSingleUse(@TempDir Path tempDir) throws Exception {
        BotConfig config = newConfig(freePort());
        PairingManager pairing = new PairingManager(tempDir.resolve("clients.json"), 300);
        server = new MonitorServer(config, () -> config, pairing, new RecordingListener());
        server.start();
        awaitListening();

        String code = pairing.issueCode("999000111222333444");

        // First redemption succeeds.
        assertTrue(pairing.redeem(code, "first", "1.0.0", "1.21.1").ok());
        // Second redemption of the same code fails.
        assertFalse(pairing.redeem(code, "second", "1.0.0", "1.21.1").ok());

        // And over the wire, a used code is rejected and the connection dropped.
        TestClient handler = new TestClient();
        WebSocket socket = connect(config, handler);
        assertEquals(Protocol.CHALLENGE, handler.next().type);

        JsonObject pairData = new JsonObject();
        pairData.addProperty("pairingCode", code);
        pairData.addProperty("clientName", "Late client");
        send(socket, Envelope.of(Protocol.PAIR_REQUEST, pairData));

        Envelope error = handler.next();
        assertEquals(Protocol.ERROR, error.type);
        assertEquals(Protocol.ErrorCode.BAD_PAIRING_CODE, error.data.get("code").getAsString());
    }

    @Test
    @DisplayName("An unsigned or wrongly-signed frame after auth is refused")
    void unsignedFrameRefused(@TempDir Path tempDir) throws Exception {
        BotConfig config = newConfig(freePort());
        PairingManager pairing = new PairingManager(tempDir.resolve("clients.json"), 300);
        RecordingListener listener = new RecordingListener();
        server = new MonitorServer(config, () -> config, pairing, listener);
        server.start();
        awaitListening();

        String code = pairing.issueCode("999000111222333444");
        TestClient handler = new TestClient();
        WebSocket socket = connect(config, handler);

        String nonce = handler.next().data.get("nonce").getAsString();
        JsonObject pairData = new JsonObject();
        pairData.addProperty("pairingCode", code);
        pairData.addProperty("clientName", "Test client");
        send(socket, Envelope.of(Protocol.PAIR_REQUEST, pairData));

        Envelope pairResult = handler.next();
        String clientId = pairResult.data.get("clientId").getAsString();
        byte[] apiKey = Signer.decodeKey(pairResult.data.get("apiKey").getAsString());

        JsonObject authData = new JsonObject();
        authData.addProperty("clientId", clientId);
        authData.addProperty("proof", Signer.authProof(apiKey, nonce, clientId));
        send(socket, Envelope.of(Protocol.AUTH, authData));
        assertEquals(Protocol.AUTH_OK, handler.next().type);

        // Now send an UNSIGNED status update: it must be rejected, not accepted.
        JsonObject status = new JsonObject();
        status.addProperty("username", "Mallory");
        Envelope forged = Envelope.of(Protocol.STATUS_UPDATE, status);
        forged.clientId = clientId;
        socket.sendText(forged.toJson(), true).join();

        Envelope response = handler.next();
        assertEquals(Protocol.ERROR, response.type);
        assertEquals(Protocol.ErrorCode.UNAUTHORIZED, response.data.get("code").getAsString());
        assertTrue(listener.messages.isEmpty(), "an unsigned frame must never reach the application");
    }

    @Test
    @DisplayName("A replayed frame is rejected even though its signature is valid")
    void replayRefused(@TempDir Path tempDir) throws Exception {
        BotConfig config = newConfig(freePort());
        PairingManager pairing = new PairingManager(tempDir.resolve("clients.json"), 300);
        RecordingListener listener = new RecordingListener();
        server = new MonitorServer(config, () -> config, pairing, listener);
        server.start();
        awaitListening();

        String code = pairing.issueCode("999000111222333444");
        TestClient handler = new TestClient();
        WebSocket socket = connect(config, handler);

        String nonce = handler.next().data.get("nonce").getAsString();
        JsonObject pairData = new JsonObject();
        pairData.addProperty("pairingCode", code);
        pairData.addProperty("clientName", "Test client");
        send(socket, Envelope.of(Protocol.PAIR_REQUEST, pairData));

        Envelope pairResult = handler.next();
        String clientId = pairResult.data.get("clientId").getAsString();
        byte[] apiKey = Signer.decodeKey(pairResult.data.get("apiKey").getAsString());

        JsonObject authData = new JsonObject();
        authData.addProperty("clientId", clientId);
        authData.addProperty("proof", Signer.authProof(apiKey, nonce, clientId));
        send(socket, Envelope.of(Protocol.AUTH, authData));
        assertEquals(Protocol.AUTH_OK, handler.next().type);

        JsonObject status = new JsonObject();
        status.addProperty("username", "Steve");
        Envelope update = Envelope.of(Protocol.STATUS_UPDATE, status);
        update.clientId = clientId;
        Signer.sign(update, apiKey);
        String captured = update.toJson();

        // First delivery is accepted.
        socket.sendText(captured, true).join();
        assertTrue(listener.messageArrived.await(5, TimeUnit.SECONDS));

        // Byte-identical replay is refused: same id, so the nonce cache catches it.
        socket.sendText(captured, true).join();
        Envelope error = handler.next();
        assertEquals(Protocol.ERROR, error.type);
        assertEquals(Protocol.ErrorCode.REPLAY, error.data.get("code").getAsString());
        assertEquals(1, listener.messages.size(), "the replay must not have been delivered twice");
    }

    @Test
    @DisplayName("A revoked client cannot authenticate again")
    void revokedClientRefused(@TempDir Path tempDir) throws Exception {
        BotConfig config = newConfig(freePort());
        PairingManager pairing = new PairingManager(tempDir.resolve("clients.json"), 300);
        server = new MonitorServer(config, () -> config, pairing, new RecordingListener());
        server.start();
        awaitListening();

        // Pair out-of-band, then revoke.
        String code = pairing.issueCode("999000111222333444");
        PairingManager.PairResult paired = pairing.redeem(code, "victim", "1.0.0", "1.21.1");
        assertTrue(paired.ok());
        String clientId = paired.client().clientId;
        byte[] stolenKey = Signer.decodeKey(paired.client().apiKey);
        assertTrue(pairing.revoke(clientId, "test"));

        // The stolen key is now useless.
        TestClient handler = new TestClient();
        WebSocket socket = connect(config, handler);
        String nonce = handler.next().data.get("nonce").getAsString();

        JsonObject authData = new JsonObject();
        authData.addProperty("clientId", clientId);
        authData.addProperty("proof", Signer.authProof(stolenKey, nonce, clientId));
        send(socket, Envelope.of(Protocol.AUTH, authData));

        Envelope error = handler.next();
        assertEquals(Protocol.ERROR, error.type);
        assertEquals(Protocol.ErrorCode.REVOKED, error.data.get("code").getAsString());

        // Revocation also destroys the stored key material.
        assertTrue(pairing.keyFor(clientId).isEmpty());
    }

    @Test
    @DisplayName("A client that never authenticates cannot send data frames")
    void dataBeforeAuthRefused(@TempDir Path tempDir) throws Exception {
        BotConfig config = newConfig(freePort());
        PairingManager pairing = new PairingManager(tempDir.resolve("clients.json"), 300);
        RecordingListener listener = new RecordingListener();
        server = new MonitorServer(config, () -> config, pairing, listener);
        server.start();
        awaitListening();

        TestClient handler = new TestClient();
        WebSocket socket = connect(config, handler);
        assertEquals(Protocol.CHALLENGE, handler.next().type);

        JsonObject status = new JsonObject();
        status.addProperty("username", "Mallory");
        send(socket, Envelope.of(Protocol.STATUS_UPDATE, status));

        Envelope error = handler.next();
        assertEquals(Protocol.ERROR, error.type);
        assertEquals(Protocol.ErrorCode.UNAUTHORIZED, error.data.get("code").getAsString());
        assertNull(handler.nextRawOrNull(300), "the connection should be closed, not chatty");
        assertTrue(listener.messages.isEmpty());
    }

    // ---- helpers -----------------------------------------------------------------------------

    private static BotConfig newConfig(int port) {
        BotConfig config = new BotConfig();
        config.discord.ownerUserId = "999000111222333444";
        config.server.bindHost = "127.0.0.1";
        config.server.port = port;
        config.server.tlsEnabled = false;
        config.applyDefaults();
        return config;
    }

    private static WebSocket connect(BotConfig config, TestClient handler) throws Exception {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build()
                .newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .buildAsync(URI.create("ws://127.0.0.1:" + config.server.port), handler)
                .get(15, TimeUnit.SECONDS);
    }

    private static void send(WebSocket socket, Envelope envelope) {
        socket.sendText(envelope.toJson(), true).join();
    }

    /** Java-WebSocket binds asynchronously; give it a moment before connecting. */
    private void awaitListening() throws InterruptedException {
        for (int i = 0; i < 100 && !server.isRunning(); i++) {
            Thread.sleep(50);
        }
        Thread.sleep(100);
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
