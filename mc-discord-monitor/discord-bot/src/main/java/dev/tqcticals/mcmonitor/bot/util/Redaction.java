package dev.tqcticals.mcmonitor.bot.util;

import java.util.regex.Pattern;

/**
 * Scrubs secrets out of anything on its way to a log file, a console, or a Discord message.
 *
 * <p>Nothing in this project logs a raw secret deliberately, but exception messages and truncated
 * frame dumps have a habit of carrying one along. Every log statement that includes
 * externally-influenced text runs through {@link #scrub(String)} first.
 */
public final class Redaction {

    private Redaction() {
    }

    private static final String MASK = "[redacted]";

    private static final Pattern[] PATTERNS = {
            // Discord bot tokens: base64ish.base64ish.base64ish with a 24+ char first segment
            Pattern.compile("[A-Za-z0-9_-]{24,28}\\.[A-Za-z0-9_-]{6}\\.[A-Za-z0-9_-]{27,}"),
            // Discord webhook URLs
            Pattern.compile("https://(?:\\w+\\.)?discord(?:app)?\\.com/api/webhooks/\\S+"),
            // Our own JSON secret fields, whatever their value looks like
            Pattern.compile("(?i)\"(apiKey|api_key|token|secret|password|proof|sig|pairingCode)\"\\s*:\\s*\"[^\"]*\""),
            // key=value forms in exception text and CLI echoes
            Pattern.compile("(?i)\\b(apikey|api_key|token|secret|password|passwd)\\s*[=:]\\s*\\S+"),
            // Minecraft/Mojang style access tokens sometimes present in crash text
            Pattern.compile("(?i)\\baccessToken\\b\\S{0,4}\\s*\\S+"),
            // Bearer headers
            Pattern.compile("(?i)Bearer\\s+[A-Za-z0-9._-]{10,}")
    };

    /** Replaces every recognised secret shape with {@code [redacted]}. Null-safe. */
    public static String scrub(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        String out = input;
        for (Pattern p : PATTERNS) {
            out = p.matcher(out).replaceAll(MASK);
        }
        return out;
    }

    /**
     * Shortens text for a log line and scrubs it. Frame dumps can be megabytes (screenshots), so
     * this is the only way raw protocol text is ever allowed near a logger.
     */
    public static String preview(String input, int max) {
        if (input == null) {
            return "null";
        }
        String scrubbed = scrub(input);
        if (scrubbed.length() <= max) {
            return scrubbed;
        }
        return scrubbed.substring(0, max) + "...(" + scrubbed.length() + " chars)";
    }

    /**
     * Renders an identifier so it is recognisable in logs without being reusable: first 6
     * characters plus a length marker.
     */
    public static String shortId(String id) {
        if (id == null) {
            return "none";
        }
        if (id.length() <= 8) {
            return id;
        }
        return id.substring(0, 6) + "…";
    }
}
