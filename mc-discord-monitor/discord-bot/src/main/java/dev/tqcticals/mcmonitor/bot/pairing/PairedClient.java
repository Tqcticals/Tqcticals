package dev.tqcticals.mcmonitor.bot.pairing;

/**
 * One paired Minecraft client, as stored in {@code clients.json}.
 *
 * <p>The {@code apiKey} is kept in plaintext because the HMAC challenge/response scheme needs the
 * raw key on both sides -- a hash would only support bearer-token auth, which is weaker against
 * log leakage and TLS-terminating middleboxes. The trade-off is that the credential file must be
 * protected by filesystem permissions; {@link dev.tqcticals.mcmonitor.bot.util.Secrets} creates it
 * mode 0600 inside a 0700 directory and startup warns loudly if that ever loosens.
 */
public final class PairedClient {

    /** Opaque server-generated id, e.g. {@code mc_8fJd...}. Safe to show in Discord. */
    public String clientId;

    /** base64url-encoded 256-bit HMAC key. Never logged, never sent to Discord. */
    public String apiKey;

    /** Friendly name supplied by the mod at pairing time (validated and length-capped). */
    public String label;

    /** Discord user id that ran {@code /pair}. */
    public String pairedByUserId;

    public long pairedAtMs;
    public long lastSeenMs;

    /** Set by {@code /revoke}. A revoked client is refused at auth and cannot re-pair with the old key. */
    public boolean revoked;

    public String revokedReason;
    public long revokedAtMs;

    /** Last-known mod and Minecraft versions, for the troubleshooting output of {@code /clients}. */
    public String modVersion;
    public String minecraftVersion;

    public PairedClient() {
    }

    public boolean isActive() {
        return !revoked;
    }
}
