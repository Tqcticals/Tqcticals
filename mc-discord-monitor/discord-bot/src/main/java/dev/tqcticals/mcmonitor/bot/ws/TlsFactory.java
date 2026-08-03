package dev.tqcticals.mcmonitor.bot.ws;

import dev.tqcticals.mcmonitor.bot.BotConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HexFormat;

/**
 * Builds the server-side {@link SSLContext} from a PKCS#12 keystore.
 *
 * <p>The keystore password is read from an environment variable named in the config, never from the
 * config file itself. On success this also prints the certificate's SHA-256 fingerprint, which is
 * the value you paste into the mod's {@code serverFingerprintSha256} setting so a self-signed
 * certificate can be trusted precisely rather than by disabling verification.
 */
public final class TlsFactory {

    private static final Logger LOG = LoggerFactory.getLogger(TlsFactory.class);

    private TlsFactory() {
    }

    /** Result of loading the keystore: the context plus the fingerprint to show the operator. */
    public record Tls(SSLContext context, String fingerprint) {
    }

    public static Tls build(BotConfig.Server cfg) throws IOException {
        Path keystorePath = Path.of(cfg.keystorePath);
        if (!Files.isReadable(keystorePath)) {
            throw new IOException("TLS is enabled but the keystore is missing or unreadable: "
                    + keystorePath.toAbsolutePath()
                    + " -- see the 'Enabling TLS' section of the README to generate one.");
        }

        String password = System.getenv(cfg.keystorePasswordEnv);
        if (password == null || password.isEmpty()) {
            throw new IOException("Environment variable " + cfg.keystorePasswordEnv
                    + " is not set; it must hold the keystore password.");
        }
        char[] passwordChars = password.toCharArray();

        try {
            KeyStore keyStore = KeyStore.getInstance("PKCS12");
            try (InputStream in = Files.newInputStream(keystorePath)) {
                keyStore.load(in, passwordChars);
            }

            KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            kmf.init(keyStore, passwordChars);

            SSLContext context = SSLContext.getInstance("TLSv1.3");
            context.init(kmf.getKeyManagers(), null, new java.security.SecureRandom());

            String fingerprint = firstFingerprint(keyStore);
            return new Tls(context, fingerprint);
        } catch (IOException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException("Could not initialise TLS from " + keystorePath + ": " + ex.getMessage(), ex);
        } finally {
            // Do not leave the password sitting in a reachable char[].
            Arrays.fill(passwordChars, '\0');
        }
    }

    /** SHA-256 of the first certificate in the store, formatted like {@code AB:CD:...}. */
    private static String firstFingerprint(KeyStore keyStore) {
        try {
            Enumeration<String> aliases = keyStore.aliases();
            while (aliases.hasMoreElements()) {
                String alias = aliases.nextElement();
                Certificate cert = keyStore.getCertificate(alias);
                if (cert instanceof X509Certificate x509) {
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(x509.getEncoded());
                    return HexFormat.ofDelimiter(":").withUpperCase().formatHex(digest);
                }
            }
        } catch (Exception ex) {
            LOG.warn("Could not compute the certificate fingerprint: {}", ex.getMessage());
        }
        return "unavailable";
    }

    /**
     * True when the given host is a loopback address. The bot refuses to run without TLS on any
     * other interface, because the pairing exchange and every screenshot would otherwise cross the
     * network in the clear.
     */
    public static boolean isLoopback(String host) {
        if (host == null) {
            return false;
        }
        String h = host.trim();
        if (h.equals("127.0.0.1") || h.equals("::1") || h.equalsIgnoreCase("localhost")) {
            return true;
        }
        try {
            return java.net.InetAddress.getByName(h).isLoopbackAddress();
        } catch (java.net.UnknownHostException ex) {
            return false;
        }
    }
}
