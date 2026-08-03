package dev.tqcticals.mcmonitor.client.net;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Builds the client-side {@link SSLContext}.
 *
 * <p>Two modes:
 * <ul>
 *   <li><b>No fingerprint configured</b> -- ordinary public-CA validation using the JDK's default
 *       trust store, exactly like a browser. Use this when the bot has a real certificate.</li>
 *   <li><b>Fingerprint configured</b> -- certificate <em>pinning</em>. The server's leaf certificate
 *       must hash to exactly the configured SHA-256 value; nothing else is accepted, not even a
 *       certificate signed by a trusted CA. This is how a self-signed certificate is supported
 *       without ever weakening verification.</li>
 * </ul>
 *
 * <p>There is deliberately no "trust everything" option. A trust-all trust manager would make the
 * encrypted connection trivially interceptable, which would undermine the entire pairing exchange,
 * so pinning is offered instead -- it is strictly stronger than CA validation for a server you own.
 *
 * <p>Note that pinning replaces the JDK's hostname check: identity is established by the
 * certificate hash itself, which is a tighter binding than a name match.
 */
public final class PinnedTrust {

    private static final Logger LOG = LoggerFactory.getLogger("mcmonitor/tls");

    private PinnedTrust() {
    }

    /**
     * @param fingerprint SHA-256 of the server certificate, hex, with or without colons.
     *                    Empty or null selects normal CA validation.
     * @throws GeneralSecurityException if the platform trust store cannot be loaded
     */
    public static SSLContext build(String fingerprint) throws GeneralSecurityException {
        SSLContext context = SSLContext.getInstance("TLS");
        if (fingerprint == null || fingerprint.isBlank()) {
            context.init(null, null, null);
            return context;
        }

        String expected = normalize(fingerprint);
        if (expected.length() != 64) {
            throw new GeneralSecurityException(
                    "serverFingerprintSha256 must be a 64-character SHA-256 hex value (colons optional); got "
                            + expected.length() + " characters.");
        }

        context.init(null, new TrustManager[]{new PinningTrustManager(expected)}, new java.security.SecureRandom());
        LOG.info("TLS certificate pinning is active for fingerprint {}…", expected.substring(0, 16));
        return context;
    }

    /** Trust manager that accepts exactly one certificate, identified by its SHA-256 hash. */
    private static final class PinningTrustManager implements X509TrustManager {

        private final String expectedFingerprint;
        private final X509TrustManager delegate;

        PinningTrustManager(String expectedFingerprint) throws GeneralSecurityException {
            this.expectedFingerprint = expectedFingerprint;
            this.delegate = defaultTrustManager();
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            // This mod is never a TLS server, so it is never asked to validate a client.
            throw new CertificateException("This trust manager does not validate clients.");
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            if (chain == null || chain.length == 0) {
                throw new CertificateException("The server presented no certificate.");
            }
            String actual = sha256(chain[0]);
            if (!MessageDigest.isEqual(
                    actual.getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                    expectedFingerprint.getBytes(java.nio.charset.StandardCharsets.US_ASCII))) {
                throw new CertificateException(
                        "Server certificate does not match the pinned fingerprint.\n"
                                + "  expected: " + expectedFingerprint + "\n"
                                + "  actual:   " + actual + "\n"
                                + "Either the bot was reissued a certificate (update "
                                + "serverFingerprintSha256 in mcmonitor.json) or something is "
                                + "intercepting the connection.");
            }
            // Pinned certificates are frequently self-signed, so a failed chain check is expected
            // and not fatal -- the hash match is the actual proof of identity. A chain that *does*
            // validate is noted but changes nothing.
            if (delegate != null) {
                try {
                    delegate.checkServerTrusted(chain, authType);
                } catch (CertificateException ignored) {
                    LOG.debug("Pinned certificate is not CA-signed; accepted on fingerprint match.");
                }
            }
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return delegate == null ? new X509Certificate[0] : delegate.getAcceptedIssuers();
        }

        private static X509TrustManager defaultTrustManager() throws GeneralSecurityException {
            TrustManagerFactory factory =
                    TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            factory.init((KeyStore) null);
            for (TrustManager manager : factory.getTrustManagers()) {
                if (manager instanceof X509TrustManager x509) {
                    return x509;
                }
            }
            return null;
        }
    }

    /** SHA-256 of a certificate's DER encoding, lower-case hex without separators. */
    public static String sha256(X509Certificate certificate) throws CertificateException {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded());
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new CertificateException("SHA-256 unavailable", ex);
        }
    }

    /** Accepts {@code AB:CD:...} or {@code abcd...} and returns lower-case hex without separators. */
    public static String normalize(String fingerprint) {
        return fingerprint.replaceAll("[^A-Fa-f0-9]", "").toLowerCase(Locale.ROOT);
    }
}
