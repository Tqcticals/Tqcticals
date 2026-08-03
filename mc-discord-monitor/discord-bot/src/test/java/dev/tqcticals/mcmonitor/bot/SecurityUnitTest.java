package dev.tqcticals.mcmonitor.bot;

import com.google.gson.JsonObject;
import dev.tqcticals.mcmonitor.bot.notify.ChatFilter;
import dev.tqcticals.mcmonitor.bot.protocol.Envelope;
import dev.tqcticals.mcmonitor.bot.protocol.Payloads;
import dev.tqcticals.mcmonitor.bot.protocol.Protocol;
import dev.tqcticals.mcmonitor.bot.protocol.ProtocolException;
import dev.tqcticals.mcmonitor.bot.protocol.Signer;
import dev.tqcticals.mcmonitor.bot.util.DiscordText;
import dev.tqcticals.mcmonitor.bot.util.Redaction;
import dev.tqcticals.mcmonitor.bot.util.Secrets;
import dev.tqcticals.mcmonitor.bot.ws.NonceCache;
import dev.tqcticals.mcmonitor.bot.ws.RateLimiter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for the security-critical primitives. */
class SecurityUnitTest {

    // ---- signing -----------------------------------------------------------------------------

    @Test
    @DisplayName("A signed envelope verifies with the right key and fails with any other")
    void signAndVerify() {
        byte[] key = Secrets.newApiKey();
        byte[] otherKey = Secrets.newApiKey();

        JsonObject data = new JsonObject();
        data.addProperty("username", "Steve");
        data.addProperty("health", 12.5);

        Envelope envelope = Envelope.of(Protocol.STATUS_UPDATE, data);
        envelope.clientId = "mc_test";
        Signer.sign(envelope, key);

        assertTrue(Signer.verify(envelope, key), "the correct key must verify");
        assertFalse(Signer.verify(envelope, otherKey), "a different key must not verify");
    }

    @Test
    @DisplayName("Tampering with any signed field invalidates the signature")
    void tamperingBreaksSignature() throws ProtocolException {
        byte[] key = Secrets.newApiKey();
        JsonObject data = new JsonObject();
        data.addProperty("command", Protocol.Command.GET_STATUS);

        Envelope original = Envelope.of(Protocol.CMD_REQUEST, data);
        original.clientId = "mc_test";
        Signer.sign(original, key);

        // A signature must survive a full serialise/parse round trip untouched...
        Envelope roundTripped = Envelope.parse(original.toJson());
        assertTrue(Signer.verify(roundTripped, key), "round-tripping must not change the canonical form");

        // ...but must break for every field that is covered by it.
        Envelope tamperedPayload = Envelope.parse(original.toJson());
        tamperedPayload.data.addProperty("command", Protocol.Command.TAKE_SCREENSHOT);
        assertFalse(Signer.verify(tamperedPayload, key), "payload tampering must be detected");

        Envelope tamperedType = Envelope.parse(original.toJson());
        tamperedType.type = Protocol.SCREENSHOT;
        assertFalse(Signer.verify(tamperedType, key), "type tampering must be detected");

        Envelope tamperedClient = Envelope.parse(original.toJson());
        tamperedClient.clientId = "mc_someone_else";
        assertFalse(Signer.verify(tamperedClient, key), "clientId tampering must be detected");

        Envelope tamperedTime = Envelope.parse(original.toJson());
        tamperedTime.ts = tamperedTime.ts + 1;
        assertFalse(Signer.verify(tamperedTime, key), "timestamp tampering must be detected");
    }

    @Test
    @DisplayName("The auth proof is bound to the connection's challenge nonce")
    void authProofIsNonceBound() {
        byte[] key = Secrets.newApiKey();
        String proofA = Signer.authProof(key, "nonce-a", "mc_test");
        String proofB = Signer.authProof(key, "nonce-b", "mc_test");
        assertNotEquals(proofA, proofB,
                "a proof captured on one connection must not be replayable on the next");

        // And it is bound to the client identity too.
        assertNotEquals(proofA, Signer.authProof(key, "nonce-a", "mc_other"));
    }

    // ---- envelope validation -----------------------------------------------------------------

    @Test
    @DisplayName("Malformed frames are rejected rather than partially parsed")
    void malformedFramesRejected() {
        assertThrows(ProtocolException.class, () -> Envelope.parse(""));
        assertThrows(ProtocolException.class, () -> Envelope.parse("not json"));
        assertThrows(ProtocolException.class, () -> Envelope.parse("[1,2,3]"));
        assertThrows(ProtocolException.class, () -> Envelope.parse("{\"id\":\"x\"}"), "missing type");
        assertThrows(ProtocolException.class, () -> Envelope.parse("{\"type\":\"chat\"}"), "missing id");
        // A type token may only be lower-case letters and underscores.
        assertThrows(ProtocolException.class,
                () -> Envelope.parse("{\"type\":\"../../etc/passwd\",\"id\":\"a\"}"));
        assertThrows(ProtocolException.class,
                () -> Envelope.parse("{\"type\":\"CHAT\",\"id\":\"a\"}"));
    }

    // ---- replay protection -------------------------------------------------------------------

    @Test
    @DisplayName("A message id is accepted once and rejected on replay")
    void nonceCacheRejectsReplay() {
        NonceCache cache = new NonceCache(1024);
        assertTrue(cache.checkAndRecord("id-1"), "first sighting is accepted");
        assertFalse(cache.checkAndRecord("id-1"), "second sighting is a replay");
        assertTrue(cache.checkAndRecord("id-2"), "an unrelated id is unaffected");
    }

    @Test
    @DisplayName("Timestamps outside the skew window are refused")
    void timestampWindow() {
        long now = System.currentTimeMillis();
        assertTrue(NonceCache.timestampAcceptable(now));
        assertTrue(NonceCache.timestampAcceptable(now - Protocol.MAX_CLOCK_SKEW_MS + 1000));
        assertFalse(NonceCache.timestampAcceptable(now - Protocol.MAX_CLOCK_SKEW_MS - 1000));
        assertFalse(NonceCache.timestampAcceptable(now + Protocol.MAX_CLOCK_SKEW_MS + 1000));
    }

    // ---- rate limiting -----------------------------------------------------------------------

    @Test
    @DisplayName("A token bucket allows the burst then refuses, per key")
    void rateLimiter() {
        RateLimiter limiter = new RateLimiter(3, 60);
        assertTrue(limiter.tryAcquire("user-a"));
        assertTrue(limiter.tryAcquire("user-a"));
        assertTrue(limiter.tryAcquire("user-a"));
        assertFalse(limiter.tryAcquire("user-a"), "the fourth call in the window is refused");
        assertTrue(limiter.retryAfterSeconds("user-a") > 0);

        // Buckets are independent per key.
        assertTrue(limiter.tryAcquire("user-b"));
    }

    // ---- pairing codes -----------------------------------------------------------------------

    @Test
    @DisplayName("Pairing codes are unique, well-formed and normalise consistently")
    void pairingCodes() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 500; i++) {
            String code = Secrets.newPairingCode();
            assertTrue(code.matches("[2-9B-Z]{4}-[2-9B-Z]{4}"), "unexpected code shape: " + code);
            assertTrue(seen.add(code), "generated a duplicate code within 500 draws");
        }
        assertEquals("K7QM3XBD", Secrets.normalizeCode("  k7qm-3xbd "));
        assertEquals("K7QM3XBD", Secrets.normalizeCode("K7QM 3XBD"));
    }

    // ---- redaction ---------------------------------------------------------------------------

    @Test
    @DisplayName("Secrets are scrubbed out of anything heading for a log")
    void redaction() {
        // Assembled from parts rather than written as one literal. The value is entirely synthetic,
        // but a contiguous token-shaped string in source trips GitHub's push protection -- which is
        // itself a small demonstration that the pattern this test exercises is the right one.
        String tokenish = String.join(".",
                "MTIzNDU2Nzg5MDEy" + "MzQ1Njc4",
                "GaBcDe",
                "abcdefghijklmnopqrstuvwxyz" + "1234567890");
        assertFalse(Redaction.scrub("token is " + tokenish).contains(tokenish));

        assertFalse(Redaction.scrub("{\"apiKey\":\"s3cr3t-value\"}").contains("s3cr3t-value"));
        assertFalse(Redaction.scrub("{\"pairingCode\":\"K7QM-3XBD\"}").contains("K7QM-3XBD"));
        assertFalse(Redaction.scrub("password=hunter2").contains("hunter2"));
        assertFalse(Redaction.scrub("Authorization: Bearer abcdefghijklmnop").contains("abcdefghijklmnop"));

        // Ordinary text is left alone.
        assertEquals("player joined the overworld",
                Redaction.scrub("player joined the overworld"));
    }

    // ---- Discord output safety ---------------------------------------------------------------

    @Test
    @DisplayName("Untrusted chat cannot ping the guild or break out of formatting")
    void discordTextSafety() {
        String hostile = "@everyone @here <@123456789> **bold** `code` ```fence``` §cred";
        String safe = DiscordText.sanitize(hostile, 500);

        assertFalse(safe.contains("@everyone"), "mass mention must be defanged");
        assertFalse(safe.contains("@here"), "mass mention must be defanged");
        assertFalse(safe.contains("<@123456789>"), "id mention must be defanged");
        assertTrue(safe.contains("\\*\\*bold\\*\\*"), "markdown must be escaped");
        assertFalse(safe.contains("§c"), "Minecraft colour codes must be stripped");

        // Inside a code block, fences are what matters.
        String inCode = DiscordText.sanitizeForCodeBlock("before ``` after", 200);
        assertFalse(inCode.contains("```"), "a chat line must not be able to close the code fence");
    }

    @Test
    @DisplayName("Every rendered value is length-capped")
    void truncation() {
        String long1 = "x".repeat(5000);
        assertTrue(DiscordText.sanitize(long1, 100).length() <= 100);
        assertTrue(DiscordText.truncate(long1, 50).length() <= 50);
    }

    // ---- chat filtering ----------------------------------------------------------------------

    @Test
    @DisplayName("Ordinary chat is stored but not posted; important chat is posted")
    void chatFiltering() {
        BotConfig config = new BotConfig();
        config.applyDefaults();
        config.notifications.relayAllChat = false;
        config.notifications.importantChat = true;
        config.chatFilter.keywords.clear();
        config.chatFilter.keywords.add("help");

        ChatFilter filter = new ChatFilter(config);

        Payloads.Chat ordinary = chat("Alex", "just mining some iron");
        assertEquals(ChatFilter.Verdict.STORE_ONLY, filter.evaluate(ordinary, "Steve").verdict(),
                "normal chatter must not reach Discord");

        Payloads.Chat mentioned = chat("Alex", "hey Steve come here");
        ChatFilter.Decision decision = filter.evaluate(mentioned, "Steve");
        assertTrue(decision.important(), "a line naming the player is important");
        assertEquals(ChatFilter.Verdict.POST, decision.verdict());

        Payloads.Chat keyword = chat("Alex", "I need HELP at spawn");
        assertTrue(filter.evaluate(keyword, "Steve").important(), "a configured keyword is important");
    }

    @Test
    @DisplayName("Muted substrings and ignored senders are dropped entirely")
    void chatDropping() {
        BotConfig config = new BotConfig();
        config.applyDefaults();
        config.chatFilter.mutedSubstrings.add("[AdBot]");
        config.chatFilter.ignoredSenders.add("SpamBot");

        ChatFilter filter = new ChatFilter(config);
        assertEquals(ChatFilter.Verdict.DROP,
                filter.evaluate(chat("Someone", "[AdBot] buy ranks now"), "Steve").verdict());
        assertEquals(ChatFilter.Verdict.DROP,
                filter.evaluate(chat("SpamBot", "hello there"), "Steve").verdict());
    }

    @Test
    @DisplayName("The per-minute ceiling throttles a flood and counts what it held back")
    void chatThrottling() {
        BotConfig config = new BotConfig();
        config.applyDefaults();
        config.notifications.relayAllChat = true;
        config.chatFilter.maxChatMessagesPerMinute = 3;
        config.chatFilter.duplicateSuppressSeconds = 0;

        ChatFilter filter = new ChatFilter(config);
        int posted = 0;
        for (int i = 0; i < 10; i++) {
            if (filter.evaluate(chat("Alex", "line " + i), "Steve").verdict() == ChatFilter.Verdict.POST) {
                posted++;
            }
        }
        assertEquals(3, posted, "the ceiling must be enforced");
        assertEquals(7, filter.drainSuppressedCount(), "held-back lines must be counted, not lost");
        assertEquals(0, filter.drainSuppressedCount(), "draining resets the counter");
    }

    @Test
    @DisplayName("An identical line repeated inside the window is suppressed")
    void duplicateSuppression() {
        BotConfig config = new BotConfig();
        config.applyDefaults();
        config.notifications.relayAllChat = true;
        config.chatFilter.duplicateSuppressSeconds = 30;
        config.chatFilter.maxChatMessagesPerMinute = 100;

        ChatFilter filter = new ChatFilter(config);
        assertEquals(ChatFilter.Verdict.POST, filter.evaluate(chat("Bot", "Welcome!"), "Steve").verdict());
        assertEquals(ChatFilter.Verdict.STORE_ONLY, filter.evaluate(chat("Bot", "Welcome!"), "Steve").verdict());
    }

    // ---- config clamping ---------------------------------------------------------------------

    @Test
    @DisplayName("Out-of-range config values are clamped rather than trusted")
    void configClamping() {
        BotConfig config = new BotConfig();
        config.server.port = 999999;
        config.limits.maxScreenshotBytes = Integer.MAX_VALUE;
        config.monitoring.statusIntervalSeconds = 0;
        config.chatFilter.historySize = 10_000_000;
        config.applyDefaults();

        assertTrue(config.server.port <= 65535);
        assertTrue(config.limits.maxScreenshotBytes <= 8 * 1024 * 1024);
        assertTrue(config.monitoring.statusIntervalSeconds >= 5);
        assertTrue(config.chatFilter.historySize <= 1000);
    }

    @Test
    @DisplayName("Unknown privacy keys are refused")
    void privacyKeyValidation() {
        BotConfig config = new BotConfig();
        config.applyDefaults();
        assertTrue(config.setPrivacyFlag("shareCoordinates", false));
        assertFalse(config.setPrivacyFlag("shareEverything", true));
        assertFalse(config.privacy.shareCoordinates);
    }

    private static Payloads.Chat chat(String sender, String message) {
        Payloads.Chat chat = new Payloads.Chat();
        chat.sender = sender;
        chat.message = message;
        chat.kind = "player";
        chat.timestamp = System.currentTimeMillis();
        return chat;
    }
}
