package dev.tqcticals.mcmonitor.bot.util;

/**
 * Makes untrusted text safe to put in a Discord message.
 *
 * <p>Minecraft chat is written by <em>other players</em> on whatever server the client is on. Any
 * of it can reach a Discord channel through the relay, so it is treated as hostile input:
 * <ul>
 *   <li>mass mentions ({@code @everyone}, {@code @here}) and id mentions are defanged, so a stranger
 *       on a survival server cannot ping the whole guild;</li>
 *   <li>markdown and code-fence characters are escaped, so a chat line cannot break out of the code
 *       block it is rendered in or forge convincing formatting;</li>
 *   <li>control characters and Minecraft's section-sign colour codes are stripped;</li>
 *   <li>everything is length-capped well inside Discord's limits.</li>
 * </ul>
 */
public final class DiscordText {

    private DiscordText() {
    }

    /** Discord's hard limits, with a little headroom. */
    public static final int EMBED_FIELD_LIMIT = 1000;
    public static final int EMBED_DESCRIPTION_LIMIT = 3800;
    public static final int MESSAGE_LIMIT = 1900;

    /**
     * Full sanitisation for text that came from the game: strip formatting codes and control
     * characters, neutralise mentions, escape markdown.
     */
    public static String sanitize(String input, int maxLength) {
        if (input == null) {
            return "";
        }
        String out = stripControl(input);
        out = defangMentions(out);
        out = escapeMarkdown(out);
        return truncate(out, maxLength);
    }

    /**
     * Sanitisation for text that will sit inside a fenced code block: mentions do not resolve
     * there, so only the fence characters and control characters need handling. This keeps chat
     * readable instead of peppering it with backslashes.
     */
    public static String sanitizeForCodeBlock(String input, int maxLength) {
        if (input == null) {
            return "";
        }
        String out = stripControl(input);
        // Break up any sequence that could close the fence.
        out = out.replace("```", "'''").replace("``", "''");
        return truncate(out, maxLength);
    }

    /** Removes Minecraft colour codes (both the section sign and the raw ampersand form). */
    public static String stripControl(String input) {
        String out = input.replaceAll("[§&][0-9a-fk-orA-FK-OR]", "");
        // Keep newlines and tabs; drop everything else in the control ranges.
        out = out.replaceAll("[\\p{Cntrl}&&[^\n\t]]", "");
        // Zero-width and bidi-override characters can be used to disguise text.
        out = out.replaceAll("[\u200B-\u200F\u202A-\u202E\u2060-\u2064\u2066-\u2069\uFEFF]", "");
        return out;
    }

    /** Makes every mention form inert while keeping it readable. */
    public static String defangMentions(String input) {
        // ZWSP is inserted after the sigil: Discord no longer resolves the mention, but a human
        // still reads it as the original text.
        final String zwsp = "\u200B";
        return input
                .replace("@everyone", "@" + zwsp + "everyone")
                .replace("@here", "@" + zwsp + "here")
                .replaceAll("<@!?([0-9]+)>", "<@" + zwsp + "$1>")
                .replaceAll("<@&([0-9]+)>", "<@" + zwsp + "&$1>")
                .replaceAll("<#([0-9]+)>", "<#" + zwsp + "$1>");
    }

    /** Escapes the characters Discord treats as markdown. */
    public static String escapeMarkdown(String input) {
        StringBuilder sb = new StringBuilder(input.length() + 16);
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '*', '_', '~', '`', '>', '|', '\\', '[', ']', '(', ')' -> sb.append('\\').append(c);
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String truncate(String input, int maxLength) {
        if (input == null) {
            return "";
        }
        if (input.length() <= maxLength) {
            return input;
        }
        return input.substring(0, Math.max(0, maxLength - 1)) + "…";
    }

    /** Renders a duration as {@code 2h 14m 3s}. */
    public static String duration(long millis) {
        if (millis < 0) {
            return "unknown";
        }
        long totalSeconds = millis / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        StringBuilder sb = new StringBuilder();
        if (hours > 0) {
            sb.append(hours).append("h ");
        }
        if (hours > 0 || minutes > 0) {
            sb.append(minutes).append("m ");
        }
        sb.append(seconds).append('s');
        return sb.toString();
    }

    /** Placeholder shown wherever a privacy setting suppressed a value. */
    public static String hidden() {
        return "*hidden*";
    }

    /** Renders a value or the hidden placeholder if it is null. */
    public static String orHidden(Object value) {
        return value == null ? hidden() : sanitize(String.valueOf(value), 256);
    }
}
