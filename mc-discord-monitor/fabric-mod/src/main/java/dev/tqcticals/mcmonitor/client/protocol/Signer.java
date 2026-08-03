package dev.tqcticals.mcmonitor.client.protocol;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * Message authentication for the mod/bot link.
 *
 * <p>TLS already protects the channel, but every envelope is <em>also</em> signed with an
 * HMAC-SHA256 keyed on the paired client's API key. That buys three things TLS alone does not:
 * <ol>
 *   <li>the API key never crosses the wire after pairing (auth is challenge/response, not a
 *       bearer token that could leak into a proxy log);</li>
 *   <li>a TLS-terminating middlebox cannot forge or alter commands;</li>
 *   <li>combined with {@code id} + {@code ts}, replayed frames are detectable.</li>
 * </ol>
 *
 * <p><b>Canonical form.</b> The signed string is built from fixed fields joined by {@code \n}:
 * <pre>
 *   v \n type \n id \n ts \n clientId-or-empty \n corr-or-empty \n compactJson(data)
 * </pre>
 * {@code data} is re-serialized with the shared {@link Envelope#GSON} on both sides, so the
 * receiver reproduces byte-identical input without needing the original raw text.
 */
public final class Signer {

    private static final String ALGO = "HmacSHA256";
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();

    private Signer() {
    }

    /** Builds the exact byte sequence that gets HMAC'd. */
    public static byte[] canonical(Envelope e) {
        StringBuilder sb = new StringBuilder(256);
        sb.append(e.v).append('\n')
                .append(e.type).append('\n')
                .append(e.id).append('\n')
                .append(e.ts).append('\n')
                .append(e.clientId == null ? "" : e.clientId).append('\n')
                .append(e.corr == null ? "" : e.corr).append('\n')
                .append(Envelope.GSON.toJson(e.data == null ? new com.google.gson.JsonObject() : e.data));
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Computes and stores {@code sig} on the envelope. */
    public static void sign(Envelope e, byte[] key) {
        e.sig = B64.encodeToString(hmac(key, canonical(e)));
    }

    /**
     * Constant-time signature check.
     *
     * @return true only if {@code sig} is present and matches
     */
    public static boolean verify(Envelope e, byte[] key) {
        if (e.sig == null || e.sig.isEmpty()) {
            return false;
        }
        byte[] provided;
        try {
            provided = B64D.decode(e.sig);
        } catch (IllegalArgumentException ex) {
            return false;
        }
        byte[] expected = hmac(key, canonical(e));
        return MessageDigest.isEqual(expected, provided);
    }

    /**
     * The pairing/auth proof: {@code HMAC(apiKey, challengeNonce + "|" + clientId)}.
     * Because the challenge nonce is generated per connection by the server, a captured proof
     * cannot be reused on a later connection.
     */
    public static String authProof(byte[] key, String challengeNonce, String clientId) {
        String input = challengeNonce + "|" + clientId;
        return B64.encodeToString(hmac(key, input.getBytes(StandardCharsets.UTF_8)));
    }

    /** Constant-time comparison of two textual secrets (pairing codes, proofs). */
    public static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] hmac(byte[] key, byte[] message) {
        try {
            Mac mac = Mac.getInstance(ALGO);
            mac.init(new SecretKeySpec(key, ALGO));
            return mac.doFinal(message);
        } catch (Exception ex) {
            // Both algorithms are mandatory in every JRE; failure here is unrecoverable.
            throw new IllegalStateException("HMAC-SHA256 unavailable", ex);
        }
    }

    public static byte[] decodeKey(String encoded) {
        return B64D.decode(encoded);
    }

    public static String encodeKey(byte[] key) {
        return B64.encodeToString(key);
    }
}
