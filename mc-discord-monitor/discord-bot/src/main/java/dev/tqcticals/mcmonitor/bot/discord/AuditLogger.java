package dev.tqcticals.mcmonitor.bot.discord;

import dev.tqcticals.mcmonitor.bot.BotConfig;
import dev.tqcticals.mcmonitor.bot.util.DiscordText;
import dev.tqcticals.mcmonitor.bot.util.Redaction;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;

/**
 * Records every command run against the client, plus every security-relevant server event.
 *
 * <p>Two sinks, both optional-but-on-by-default:
 * <ul>
 *   <li>an append-only file at {@code logs/audit.log}, one line per entry;</li>
 *   <li>an optional Discord channel named by {@code discord.auditChannelId}.</li>
 * </ul>
 *
 * <p>Every line is passed through {@link Redaction#scrub(String)} on the way out, so a pairing code
 * or key that slipped into an argument value never reaches the file or the channel. Arguments are
 * truncated as well -- the audit trail records <em>what was done</em>, not a verbatim transcript.
 */
public final class AuditLogger {

    private static final Logger LOG = LoggerFactory.getLogger(AuditLogger.class);

    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private final Path file;
    private final Supplier<BotConfig> configSupplier;
    private final Object writeLock = new Object();
    private volatile JDA jda;

    public AuditLogger(Path file, Supplier<BotConfig> configSupplier) {
        this.file = file;
        this.configSupplier = configSupplier;
    }

    /** Attaches JDA once it is ready, enabling the channel sink. */
    public void attach(JDA jda) {
        this.jda = jda;
    }

    /**
     * Records a slash command.
     *
     * @param userTag  the invoking user, e.g. {@code someone#0}
     * @param userId   their Discord id
     * @param command  the command name including any subcommand
     * @param args     a short rendering of the arguments
     * @param outcome  {@code allowed}, {@code denied: reason}, or a result summary
     */
    public void command(String userTag, String userId, String command, String args, String outcome) {
        String line = String.format("cmd user=%s(%s) command=/%s args=[%s] outcome=%s",
                userTag, userId, command,
                DiscordText.truncate(args == null ? "" : args, 200),
                DiscordText.truncate(outcome == null ? "" : outcome, 200));
        write(line);
    }

    /** Records a non-command security event (pairing, revocation, auth failure, ...). */
    public void security(String event, String detail) {
        write(String.format("sec event=%s detail=[%s]", event,
                DiscordText.truncate(detail == null ? "" : detail, 300)));
    }

    /** Records a client lifecycle event. */
    public void client(String clientId, String event, String detail) {
        write(String.format("client id=%s event=%s detail=[%s]", clientId, event,
                DiscordText.truncate(detail == null ? "" : detail, 200)));
    }

    private void write(String rawLine) {
        String scrubbed = Redaction.scrub(rawLine);
        String stamped = TIMESTAMP.format(Instant.now()) + " " + scrubbed;

        synchronized (writeLock) {
            try {
                Path parent = file.toAbsolutePath().getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Files.writeString(file, stamped + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException ex) {
                LOG.warn("Could not append to the audit log: {}", Redaction.scrub(ex.toString()));
            }
        }
        LOG.info("AUDIT {}", scrubbed);
        postToChannel(scrubbed);
    }

    private void postToChannel(String scrubbedLine) {
        JDA api = this.jda;
        if (api == null) {
            return;
        }
        String channelId = configSupplier.get().discord.auditChannelId;
        if (channelId == null || channelId.isBlank()) {
            return;
        }
        try {
            TextChannel channel = api.getTextChannelById(channelId);
            if (channel == null) {
                return;
            }
            // Audit lines contain user-influenced text; render inside a code block and defang.
            String body = "`" + DiscordText.sanitizeForCodeBlock(scrubbedLine, 1800).replace("`", "'") + "`";
            channel.sendMessage(body).queue(
                    null,
                    err -> LOG.warn("Could not post to the audit channel: {}", err.getMessage()));
        } catch (RuntimeException ex) {
            LOG.warn("Audit channel post failed: {}", Redaction.scrub(String.valueOf(ex)));
        }
    }
}
