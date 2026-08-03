package dev.tqcticals.mcmonitor.bot.notify;

import dev.tqcticals.mcmonitor.bot.BotConfig;
import dev.tqcticals.mcmonitor.bot.discord.Embeds;
import dev.tqcticals.mcmonitor.bot.util.DiscordText;
import dev.tqcticals.mcmonitor.bot.util.Redaction;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.utils.FileUpload;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.util.function.Supplier;

/**
 * The single place anything gets posted to the status channel.
 *
 * <p>Everything routed through here passes three gates before it reaches Discord:
 * <ol>
 *   <li>monitoring must be enabled -- while it is off, the bot posts nothing at all;</li>
 *   <li>a status channel must be configured (via {@code /setchannel});</li>
 *   <li>the event's own notification flag must be on.</li>
 * </ol>
 *
 * <p>Sends are queued through JDA's rate-limiter-aware {@code queue()} rather than blocking, and
 * failures are logged instead of thrown -- a Discord outage must never stall the WebSocket thread
 * that is feeding us client data.
 */
public final class EventPublisher {

    private static final Logger LOG = LoggerFactory.getLogger(EventPublisher.class);

    private final Supplier<BotConfig> configSupplier;
    private volatile JDA jda;

    private long lastLowHealthWarningMs;

    public EventPublisher(Supplier<BotConfig> configSupplier) {
        this.configSupplier = configSupplier;
    }

    public void attach(JDA jda) {
        this.jda = jda;
    }

    /** Resolves the configured status channel, or empty if unset/unreachable. */
    private TextChannel channel() {
        JDA api = this.jda;
        if (api == null) {
            return null;
        }
        String id = configSupplier.get().discord.statusChannelId;
        if (id == null || id.isBlank()) {
            return null;
        }
        try {
            return api.getTextChannelById(id);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** True when monitoring is on and a usable channel is configured. */
    public boolean canPublish() {
        return configSupplier.get().monitoring.enabled && channel() != null;
    }

    /**
     * Publishes an event if its flag is enabled.
     *
     * @return true if something was actually sent
     */
    public boolean publish(NotifyEvent event, String description, Color color) {
        BotConfig config = configSupplier.get();
        if (!config.monitoring.enabled) {
            return false;
        }
        if (!event.isEnabled(config)) {
            return false;
        }
        TextChannel channel = channel();
        if (channel == null) {
            LOG.debug("Dropping {} -- no status channel configured.", event.wireName());
            return false;
        }
        MessageEmbed embed = Embeds.simple(event.title(),
                DiscordText.truncate(description, DiscordText.EMBED_DESCRIPTION_LIMIT), color);
        channel.sendMessageEmbeds(embed).queue(
                null,
                err -> LOG.warn("Could not post {}: {}", event.wireName(), err.getMessage()));
        return true;
    }

    /**
     * Publishes an event that must be sent even when the monitoring switch is off -- specifically
     * the notice that monitoring was just turned on or off, which would otherwise be invisible.
     */
    public boolean publishAlways(NotifyEvent event, String description, Color color) {
        TextChannel channel = channel();
        if (channel == null) {
            return false;
        }
        channel.sendMessageEmbeds(Embeds.simple(event.title(), description, color)).queue(
                null,
                err -> LOG.warn("Could not post {}: {}", event.wireName(), err.getMessage()));
        return true;
    }

    /** Posts a relayed chat line. Already filtered and classified by {@link ChatFilter}. */
    public void publishChat(String sender, String message, boolean important) {
        BotConfig config = configSupplier.get();
        if (!config.monitoring.enabled) {
            return;
        }
        TextChannel channel = channel();
        if (channel == null) {
            return;
        }
        String prefix = important ? "🔔 " : "💬 ";
        String rendered = prefix + "**" + DiscordText.sanitize(sender == null ? "server" : sender, 32) + "**: "
                + DiscordText.sanitize(message, 1500);
        channel.sendMessage(DiscordText.truncate(rendered, DiscordText.MESSAGE_LIMIT))
                // Belt and braces: even if a mention slipped through sanitising, JDA is told not to
                // resolve any of them.
                .setAllowedMentions(java.util.List.of())
                .queue(null, err -> LOG.warn("Could not relay chat: {}", err.getMessage()));
    }

    /** Reports lines the filter held back, so throttling is visible rather than silent. */
    public void publishSuppressedSummary(int count) {
        if (count <= 0 || !canPublish()) {
            return;
        }
        TextChannel channel = channel();
        if (channel == null) {
            return;
        }
        channel.sendMessage("… " + count + " further chat line(s) were filtered or throttled.")
                .setAllowedMentions(java.util.List.of())
                .queue(null, err -> LOG.debug("Suppressed-summary post failed: {}", err.getMessage()));
    }

    /**
     * Uploads a screenshot to the status channel.
     *
     * @param imageBytes the decoded image
     * @param format     {@code png} or {@code jpeg}
     * @param caption    short description of why this screenshot exists
     */
    public boolean publishScreenshot(byte[] imageBytes, String format, String caption) {
        BotConfig config = configSupplier.get();
        if (!config.monitoring.enabled || !config.monitoring.screenshotsEnabled) {
            return false;
        }
        if (!NotifyEvent.SCREENSHOT_INTERVAL.isEnabled(config)) {
            return false;
        }
        TextChannel channel = channel();
        if (channel == null) {
            return false;
        }
        if (imageBytes == null || imageBytes.length == 0
                || imageBytes.length > config.limits.maxScreenshotBytes) {
            LOG.warn("Refusing to upload a screenshot of {} bytes (limit {}).",
                    imageBytes == null ? 0 : imageBytes.length, config.limits.maxScreenshotBytes);
            return false;
        }
        String filename = "minecraft-" + System.currentTimeMillis() + "." + safeExtension(format);
        MessageCreateData message = new MessageCreateBuilder()
                .setContent(DiscordText.truncate("📸 " + DiscordText.sanitize(caption, 200), 400))
                .setFiles(FileUpload.fromData(imageBytes, filename))
                .setAllowedMentions(java.util.List.of())
                .build();
        channel.sendMessage(message).queue(
                null,
                err -> LOG.warn("Could not upload screenshot: {}",
                        Redaction.scrub(String.valueOf(err.getMessage()))));
        return true;
    }

    /** Only two formats are ever produced by the mod; anything else is coerced to png. */
    private static String safeExtension(String format) {
        return "jpeg".equalsIgnoreCase(format) || "jpg".equalsIgnoreCase(format) ? "jpg" : "png";
    }

    /**
     * Applies the low-health cooldown. Returns true if a warning should be sent now.
     * Without this a player standing in fire would produce one Discord message per status tick.
     */
    public synchronized boolean shouldWarnLowHealth() {
        BotConfig config = configSupplier.get();
        long now = System.currentTimeMillis();
        if (now - lastLowHealthWarningMs < config.notifications.lowHealthCooldownSeconds * 1000L) {
            return false;
        }
        lastLowHealthWarningMs = now;
        return true;
    }

    /** Clears the cooldown, so the next dip below the threshold warns immediately. */
    public synchronized void resetLowHealthCooldown() {
        lastLowHealthWarningMs = 0;
    }
}
