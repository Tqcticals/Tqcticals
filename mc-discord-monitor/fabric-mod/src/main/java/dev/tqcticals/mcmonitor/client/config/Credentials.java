package dev.tqcticals.mcmonitor.client.config;

/**
 * The paired client's identity, stored separately from {@link ModConfig}.
 *
 * <p>Kept in its own file ({@code config/mcmonitor-credentials.json}) for three reasons:
 * <ul>
 *   <li>the file can be created mode 0600 without also restricting the readable settings file;</li>
 *   <li>a user can post their config in a bug report without leaking the key;</li>
 *   <li>unpairing is a single file deletion, with nothing else to remember to clear.</li>
 * </ul>
 */
public final class Credentials {

    /** Server-assigned opaque id, e.g. {@code mc_8fJd...}. */
    public String clientId;

    /** base64url 256-bit HMAC key. Never logged and never printed in game. */
    public String apiKey;

    /** The bot URL these credentials were issued by, so a changed URL is noticed. */
    public String issuedByUrl;

    public long pairedAtMs;

    public boolean isPaired() {
        return clientId != null && !clientId.isBlank()
                && apiKey != null && !apiKey.isBlank();
    }
}
