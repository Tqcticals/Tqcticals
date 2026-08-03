package dev.tqcticals.mcmonitor.bot.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Set;

/**
 * Secret generation and on-disk handling.
 *
 * <p>Two rules are enforced here rather than left to callers:
 * <ul>
 *   <li>randomness always comes from {@link SecureRandom}, never {@code Math.random} or
 *       {@code java.util.Random};</li>
 *   <li>files that contain secrets are created with owner-only permissions <em>before</em> the
 *       secret is written, so there is no window where another local user can read them.</li>
 * </ul>
 */
public final class Secrets {

    private Secrets() {
    }

    private static final SecureRandom RANDOM = new SecureRandom();

    /** Crockford-ish base32 without vowels, so pairing codes cannot spell anything or be misread. */
    private static final char[] CODE_ALPHABET = "23456789BCDFGHJKLMNPQRSTVWXZ".toCharArray();

    /** 256-bit API key, base64url encoded. */
    public static byte[] newApiKey() {
        byte[] key = new byte[32];
        RANDOM.nextBytes(key);
        return key;
    }

    /** 128-bit connection challenge nonce. */
    public static String newNonce() {
        byte[] n = new byte[16];
        RANDOM.nextBytes(n);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(n);
    }

    /**
     * A human-typeable one-time pairing code, formatted {@code XXXX-XXXX}.
     * 8 characters from a 28-symbol alphabet is roughly 38 bits -- ample for a code that is
     * single-use, expires in minutes, and is rate limited.
     */
    public static String newPairingCode() {
        StringBuilder sb = new StringBuilder(9);
        for (int i = 0; i < 8; i++) {
            if (i == 4) {
                sb.append('-');
            }
            sb.append(CODE_ALPHABET[RANDOM.nextInt(CODE_ALPHABET.length)]);
        }
        return sb.toString();
    }

    /** Normalises user-typed codes: strips spaces/dashes and upper-cases. */
    public static String normalizeCode(String input) {
        if (input == null) {
            return "";
        }
        return input.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
    }

    /** Opaque, non-guessable identifier for a paired client. */
    public static String newClientId() {
        byte[] n = new byte[12];
        RANDOM.nextBytes(n);
        return "mc_" + Base64.getUrlEncoder().withoutPadding().encodeToString(n);
    }

    /**
     * Writes text to {@code path} with owner-only permissions, via a temp file + atomic move so a
     * crash mid-write cannot truncate an existing credential store.
     */
    public static void writePrivate(Path path, String content) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
            hardenDirectory(parent);
        }
        Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.deleteIfExists(tmp);
        if (posixSupported(tmp)) {
            Set<PosixFilePermission> perms = PosixFilePermissions.fromString("rw-------");
            Files.createFile(tmp, PosixFilePermissions.asFileAttribute(perms));
        } else {
            Files.createFile(tmp);
            restrictOnWindows(tmp);
        }
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
            Files.move(tmp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        hardenFile(path);
    }

    /** Best-effort tightening of an existing file to owner-only. */
    public static void hardenFile(Path path) {
        try {
            if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
                return;
            }
            if (posixSupported(path)) {
                Files.setPosixFilePermissions(path, EnumSet.of(
                        PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            } else {
                restrictOnWindows(path);
            }
        } catch (IOException | UnsupportedOperationException ignored) {
            // Non-fatal: startup logs a warning instead so the operator can fix it.
        }
    }

    /** Best-effort tightening of a directory to owner-only. */
    public static void hardenDirectory(Path dir) {
        try {
            if (posixSupported(dir)) {
                Files.setPosixFilePermissions(dir, EnumSet.of(
                        PosixFilePermission.OWNER_READ,
                        PosixFilePermission.OWNER_WRITE,
                        PosixFilePermission.OWNER_EXECUTE));
            }
        } catch (IOException | UnsupportedOperationException ignored) {
            // Same as above.
        }
    }

    /** True when the file's permissions are wider than owner-only (used for a startup warning). */
    public static boolean isWorldReadable(Path path) {
        try {
            if (!posixSupported(path)) {
                return false;
            }
            Set<PosixFilePermission> perms = Files.getPosixFilePermissions(path);
            return perms.contains(PosixFilePermission.OTHERS_READ)
                    || perms.contains(PosixFilePermission.GROUP_READ);
        } catch (IOException | UnsupportedOperationException ex) {
            return false;
        }
    }

    private static boolean posixSupported(Path path) {
        Path probe = Files.exists(path) ? path : path.toAbsolutePath().getParent();
        return probe != null && probe.getFileSystem().supportedFileAttributeViews().contains("posix");
    }

    private static void restrictOnWindows(Path path) {
        // On non-POSIX filesystems, fall back to the JDK's coarse flags: strip access for everyone,
        // then grant it back to the owner only. Return values are ignored deliberately -- if the
        // filesystem refuses, the startup check reports it rather than us destroying the file.
        java.io.File f = path.toFile();
        f.setReadable(false, false);
        f.setWritable(false, false);
        f.setReadable(true, true);
        f.setWritable(true, true);
    }
}
