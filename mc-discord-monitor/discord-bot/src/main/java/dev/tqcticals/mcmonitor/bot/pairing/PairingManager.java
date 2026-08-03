package dev.tqcticals.mcmonitor.bot.pairing;

import com.google.gson.reflect.TypeToken;
import dev.tqcticals.mcmonitor.bot.protocol.Envelope;
import dev.tqcticals.mcmonitor.bot.protocol.Signer;
import dev.tqcticals.mcmonitor.bot.util.Redaction;
import dev.tqcticals.mcmonitor.bot.util.Secrets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Issues one-time pairing codes, mints API keys, and owns the persisted list of paired clients.
 *
 * <h2>Why a pairing code at all</h2>
 * The mod has to learn a secret somehow. Typing a long API key into a Minecraft chat box is
 * error-prone and leaves the key in the client's command history, so instead the bot mints a short
 * code that is <em>single-use</em>, <em>expiring</em>, and <em>rate limited</em>. The mod trades it
 * for a full-entropy 256-bit key over the already-established TLS connection, then stores that key
 * locally and never uses the code again.
 *
 * <p>All methods are safe to call from the Discord thread and the WebSocket thread concurrently.
 */
public final class PairingManager {

    private static final Logger LOG = LoggerFactory.getLogger(PairingManager.class);

    /** Codes may not be attempted more than this many times in total before being burned. */
    private static final int MAX_ATTEMPTS_PER_CODE = 5;

    /** A code the operator generated but the mod has not redeemed yet. */
    private static final class PendingCode {
        final String normalizedCode;
        final String issuedByUserId;
        final long expiresAtMs;
        int attempts;

        PendingCode(String normalizedCode, String issuedByUserId, long expiresAtMs) {
            this.normalizedCode = normalizedCode;
            this.issuedByUserId = issuedByUserId;
            this.expiresAtMs = expiresAtMs;
        }
    }

    private final Path storePath;
    private final int codeTtlSeconds;
    private final Map<String, PendingCode> pending = new ConcurrentHashMap<>();
    private final Map<String, PairedClient> clients = new ConcurrentHashMap<>();
    private final Object saveLock = new Object();

    public PairingManager(Path storePath, int codeTtlSeconds) {
        this.storePath = storePath;
        this.codeTtlSeconds = codeTtlSeconds;
    }

    /** Reads {@code clients.json}. A missing file simply means nothing is paired yet. */
    public void load() throws IOException {
        if (!Files.exists(storePath)) {
            LOG.info("No paired clients yet ({} does not exist).", storePath.toAbsolutePath());
            return;
        }
        if (Secrets.isWorldReadable(storePath)) {
            LOG.warn("SECURITY: {} is readable by other users on this machine. "
                    + "Fix with: chmod 600 {}", storePath, storePath);
        }
        String text = Files.readString(storePath, StandardCharsets.UTF_8);
        List<PairedClient> list;
        try {
            list = Envelope.PRETTY.fromJson(text, new TypeToken<List<PairedClient>>() {
            }.getType());
        } catch (RuntimeException ex) {
            throw new IOException("clients.json is corrupt: " + Redaction.scrub(ex.getMessage()), ex);
        }
        if (list == null) {
            return;
        }
        for (PairedClient c : list) {
            if (c != null && c.clientId != null && c.apiKey != null) {
                clients.put(c.clientId, c);
            }
        }
        LOG.info("Loaded {} paired client(s), {} revoked.", clients.size(),
                clients.values().stream().filter(c -> c.revoked).count());
    }

    private void save() {
        synchronized (saveLock) {
            try {
                List<PairedClient> list = new ArrayList<>(clients.values());
                list.sort(Comparator.comparingLong(c -> c.pairedAtMs));
                Secrets.writePrivate(storePath, Envelope.PRETTY.toJson(list));
            } catch (IOException ex) {
                LOG.error("Could not persist paired clients: {}", Redaction.scrub(ex.toString()));
            }
        }
    }

    // ---- code issuing ------------------------------------------------------------------------

    /**
     * Mints a fresh pairing code for {@code issuedByUserId}. Any previous unredeemed code from the
     * same operator is invalidated, so an abandoned code cannot be redeemed later.
     *
     * @return the display form, e.g. {@code K7QM-3XBD}
     */
    public String issueCode(String issuedByUserId) {
        expireStale();
        pending.values().removeIf(p -> p.issuedByUserId.equals(issuedByUserId));

        String display = Secrets.newPairingCode();
        String normalized = Secrets.normalizeCode(display);
        long expiry = System.currentTimeMillis() + codeTtlSeconds * 1000L;
        pending.put(normalized, new PendingCode(normalized, issuedByUserId, expiry));
        LOG.info("Pairing code issued by user {} (expires in {}s).",
                Redaction.shortId(issuedByUserId), codeTtlSeconds);
        return display;
    }

    /** Drops every unredeemed code. Used by {@code /pair cancel}. */
    public int cancelCodes(String issuedByUserId) {
        int before = pending.size();
        pending.values().removeIf(p -> p.issuedByUserId.equals(issuedByUserId));
        return before - pending.size();
    }

    public int pendingCodeCount() {
        expireStale();
        return pending.size();
    }

    private void expireStale() {
        long now = System.currentTimeMillis();
        pending.values().removeIf(p -> p.expiresAtMs <= now || p.attempts >= MAX_ATTEMPTS_PER_CODE);
    }

    // ---- redemption --------------------------------------------------------------------------

    /** Outcome of a redemption attempt. */
    public record PairResult(boolean ok, String reason, PairedClient client) {
        static PairResult fail(String reason) {
            return new PairResult(false, reason, null);
        }
    }

    /**
     * Exchanges a code for a new {@link PairedClient} with a freshly generated API key.
     *
     * <p>The comparison is constant-time and every attempt is counted, so a code cannot be brute
     * forced even if the connection-level rate limiter were somehow bypassed.
     */
    public PairResult redeem(String submittedCode, String label, String modVersion, String mcVersion) {
        expireStale();
        String normalized = Secrets.normalizeCode(submittedCode);
        if (normalized.isEmpty() || normalized.length() > 32) {
            return PairResult.fail("malformed code");
        }

        // Count the attempt against every outstanding code so guessing burns the budget.
        PendingCode match = null;
        for (PendingCode candidate : pending.values()) {
            candidate.attempts++;
            if (Signer.constantTimeEquals(candidate.normalizedCode, normalized)) {
                match = candidate;
            }
        }
        if (match == null) {
            LOG.warn("Rejected pairing attempt with an unknown or expired code.");
            expireStale();
            return PairResult.fail("unknown or expired pairing code");
        }
        // Single use: burn it whether or not the rest succeeds.
        pending.remove(match.normalizedCode);

        PairedClient client = new PairedClient();
        client.clientId = Secrets.newClientId();
        client.apiKey = Signer.encodeKey(Secrets.newApiKey());
        client.label = sanitizeLabel(label);
        client.pairedByUserId = match.issuedByUserId;
        client.pairedAtMs = System.currentTimeMillis();
        client.lastSeenMs = client.pairedAtMs;
        client.modVersion = sanitizeLabel(modVersion);
        client.minecraftVersion = sanitizeLabel(mcVersion);
        clients.put(client.clientId, client);
        save();

        LOG.info("Paired new client {} ({}) for operator {}.", client.clientId,
                client.label, Redaction.shortId(client.pairedByUserId));
        return new PairResult(true, "paired", client);
    }

    /** Strips control characters and caps length -- these strings end up in Discord embeds. */
    private static String sanitizeLabel(String raw) {
        if (raw == null) {
            return "unnamed";
        }
        String cleaned = raw.replaceAll("[\\p{Cntrl}`@]", "").trim();
        if (cleaned.isEmpty()) {
            return "unnamed";
        }
        return cleaned.length() > 48 ? cleaned.substring(0, 48) : cleaned;
    }

    // ---- lookup / revocation -----------------------------------------------------------------

    public Optional<PairedClient> find(String clientId) {
        if (clientId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(clients.get(clientId));
    }

    /** Returns the raw HMAC key for a client that is paired and not revoked. */
    public Optional<byte[]> keyFor(String clientId) {
        return find(clientId)
                .filter(PairedClient::isActive)
                .map(c -> Signer.decodeKey(c.apiKey));
    }

    public List<PairedClient> all() {
        List<PairedClient> list = new ArrayList<>(clients.values());
        list.sort(Comparator.comparingLong((PairedClient c) -> c.pairedAtMs).reversed());
        return list;
    }

    public void touch(String clientId, String modVersion, String mcVersion) {
        PairedClient c = clients.get(clientId);
        if (c == null) {
            return;
        }
        c.lastSeenMs = System.currentTimeMillis();
        if (modVersion != null) {
            c.modVersion = sanitizeLabel(modVersion);
        }
        if (mcVersion != null) {
            c.minecraftVersion = sanitizeLabel(mcVersion);
        }
        save();
    }

    /**
     * Permanently revokes a client. The record is kept (rather than deleted) so the audit trail
     * still explains what that clientId was, and so a stolen key can never be silently re-accepted.
     */
    public boolean revoke(String clientId, String reason) {
        PairedClient c = clients.get(clientId);
        if (c == null || c.revoked) {
            return false;
        }
        c.revoked = true;
        c.revokedReason = sanitizeLabel(reason);
        c.revokedAtMs = System.currentTimeMillis();
        // Overwrite the key material so the stored file no longer contains a usable secret.
        c.apiKey = Signer.encodeKey(Secrets.newApiKey());
        save();
        LOG.warn("Client {} revoked: {}", clientId, c.revokedReason);
        return true;
    }

    /** Removes revoked records entirely. Used by {@code /revoke purge}. */
    public int purgeRevoked() {
        int before = clients.size();
        clients.values().removeIf(c -> c.revoked);
        if (clients.size() != before) {
            save();
        }
        return before - clients.size();
    }
}
