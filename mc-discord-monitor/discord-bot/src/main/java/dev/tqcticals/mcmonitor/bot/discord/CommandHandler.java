package dev.tqcticals.mcmonitor.bot.discord;

import com.google.gson.JsonObject;
import dev.tqcticals.mcmonitor.bot.BotConfig;
import dev.tqcticals.mcmonitor.bot.ConfigStore;
import dev.tqcticals.mcmonitor.bot.MonitorService;
import dev.tqcticals.mcmonitor.bot.pairing.PairedClient;
import dev.tqcticals.mcmonitor.bot.protocol.Payloads;
import dev.tqcticals.mcmonitor.bot.protocol.Protocol;
import dev.tqcticals.mcmonitor.bot.state.ClientStateCache;
import dev.tqcticals.mcmonitor.bot.util.DiscordText;
import dev.tqcticals.mcmonitor.bot.util.Redaction;
import dev.tqcticals.mcmonitor.bot.ws.ClientSession;
import dev.tqcticals.mcmonitor.bot.ws.RateLimiter;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.utils.FileUpload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletionException;

/**
 * Receives every slash command, authorises it, executes it, and audits the outcome.
 *
 * <h2>Shape of every handler</h2>
 * <ol>
 *   <li>rate-limit the invoking user;</li>
 *   <li>authorise against {@link SlashCommands#tierFor(String)};</li>
 *   <li>{@code deferReply} -- anything that talks to the Minecraft client can take seconds, and
 *       Discord expects an acknowledgement within three;</li>
 *   <li>do the work, replying through the interaction hook;</li>
 *   <li>write an audit line with the outcome.</li>
 * </ol>
 *
 * <p>Failures are never allowed to escape into JDA's event thread: every command body is wrapped so
 * that an exception becomes a polite Discord message plus a log entry.
 */
public final class CommandHandler extends ListenerAdapter {

    private static final Logger LOG = LoggerFactory.getLogger(CommandHandler.class);

    private final ConfigStore configStore;
    private final MonitorService service;
    private final PermissionManager permissions;
    private final AuditLogger audit;
    private final RateLimiter userLimiter;

    public CommandHandler(ConfigStore configStore,
                          MonitorService service,
                          PermissionManager permissions,
                          AuditLogger audit) {
        this.configStore = configStore;
        this.service = service;
        this.permissions = permissions;
        this.audit = audit;
        this.userLimiter = new RateLimiter(configStore.get().limits.commandsPerUserPerMinute, 60);
    }

    private BotConfig config() {
        return configStore.get();
    }

    private boolean ephemeral() {
        return config().discord.ephemeralReplies;
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        String name = event.getName();
        String sub = event.getSubcommandName();
        String fullName = sub == null ? name : name + " " + sub;
        String userTag = event.getUser().getName();
        String userId = event.getUser().getId();

        try {
            // 1. Per-user rate limit, before anything else does work.
            if (!userLimiter.tryAcquire(userId)) {
                long retry = userLimiter.retryAfterSeconds(userId);
                event.reply("You are sending commands too quickly. Try again in " + retry + "s.")
                        .setEphemeral(true).queue();
                audit.command(userTag, userId, fullName, describeOptions(event), "denied: rate limit");
                return;
            }

            // 2. Authorisation.
            PermissionManager.Decision decision = permissions.check(event, SlashCommands.tierFor(name));
            if (!decision.allowed()) {
                event.replyEmbeds(Embeds.simple("Not authorised", decision.reason(), Embeds.DANGER))
                        .setEphemeral(true).queue();
                audit.command(userTag, userId, fullName, describeOptions(event),
                        "denied: " + decision.reason());
                return;
            }

            audit.command(userTag, userId, fullName, describeOptions(event),
                    "allowed (" + decision.reason() + ")");

            // 3. Dispatch.
            switch (name) {
                case "clientstatus" -> handleClientStatus(event);
                case "screenshot" -> handleScreenshot(event);
                case "chatlog" -> handleChatLog(event);
                case "inventory" -> handleInventory(event);
                case "location" -> handleLocation(event);
                case "serverinfo" -> handleServerInfo(event);
                case "monitoring" -> handleMonitoring(event, sub);
                case "setchannel" -> handleSetChannel(event);
                case "setscreenshotinterval" -> handleSetScreenshotInterval(event);
                case "privacy" -> handlePrivacy(event, sub);
                case "disconnect" -> handleDisconnect(event);
                case "clients" -> handleClients(event);
                case "pair" -> handlePair(event, sub, userId);
                case "revoke" -> handleRevoke(event, sub);
                case "help" -> handleHelp(event);
                default -> event.reply("Unknown command.").setEphemeral(true).queue();
            }
        } catch (RuntimeException ex) {
            LOG.error("Command /{} failed: {}", fullName, Redaction.scrub(String.valueOf(ex)), ex);
            audit.command(userTag, userId, fullName, describeOptions(event), "error");
            respondError(event, "Something went wrong running that command. Check the bot log for details.");
        }
    }

    // ---- read-only commands ------------------------------------------------------------------

    private void handleClientStatus(SlashCommandInteractionEvent event) {
        boolean refresh = optBool(event, "refresh", false);
        event.deferReply(ephemeral()).queue();

        Optional<ClientSession> session = service.activeSession();
        if (session.isEmpty()) {
            // Offline: still show the last snapshot, clearly marked as stale.
            String clientId = lastKnownClientId();
            if (clientId == null) {
                replyEmbed(event, Embeds.simple("No client",
                        "No Minecraft client has ever connected. Run `/pair new` to set one up.",
                        Embeds.NEUTRAL));
                return;
            }
            replyEmbed(event, Embeds.status(service.cache().status(clientId),
                    service.labelFor(clientId), service.cache().statusAgeMs(clientId), false));
            return;
        }

        String clientId = session.get().clientId();
        if (!refresh) {
            Payloads.Status cached = service.cache().status(clientId);
            if (cached != null) {
                replyEmbed(event, Embeds.status(cached, service.labelFor(clientId),
                        service.cache().statusAgeMs(clientId), true));
                return;
            }
        }
        service.askFor(Protocol.Command.GET_STATUS, new JsonObject(), Payloads.Status.class)
                .whenComplete((status, error) -> {
                    if (error != null) {
                        replyEmbed(event, Embeds.error(friendly(error)));
                        return;
                    }
                    service.cache().putStatus(clientId, status);
                    replyEmbed(event, Embeds.status(status, service.labelFor(clientId), 0, true));
                });
    }

    private void handleScreenshot(SlashCommandInteractionEvent event) {
        event.deferReply(ephemeral()).queue();
        service.requestScreenshot().whenComplete((shot, error) -> {
            if (error != null) {
                replyEmbed(event, Embeds.error(friendly(error)));
                return;
            }
            byte[] bytes = service.validateScreenshot(shot);
            if (bytes == null) {
                replyEmbed(event, Embeds.error(
                        "The client returned a screenshot that failed validation (bad format or too large)."));
                return;
            }
            String filename = "minecraft-" + System.currentTimeMillis()
                    + ("jpeg".equalsIgnoreCase(shot.format) ? ".jpg" : ".png");
            String caption = String.format("Screenshot of the Minecraft window (%s×%s, %.1f KiB).",
                    shot.width == null ? "?" : shot.width,
                    shot.height == null ? "?" : shot.height,
                    bytes.length / 1024.0);
            event.getHook().sendMessage(caption)
                    .setFiles(FileUpload.fromData(bytes, filename))
                    .setAllowedMentions(List.of())
                    .queue(null, err -> LOG.warn("Screenshot reply failed: {}", err.getMessage()));
        });
    }

    private void handleChatLog(SlashCommandInteractionEvent event) {
        int count = (int) optLong(event, "count", 15);
        boolean importantOnly = optBool(event, "important_only", false);
        event.deferReply(ephemeral()).queue();

        String clientId = activeOrLastClientId();
        if (clientId == null) {
            replyEmbed(event, Embeds.simple("No client", "No Minecraft client is paired yet.", Embeds.NEUTRAL));
            return;
        }
        List<ClientStateCache.ChatLine> lines = service.cache().recentChat(clientId, count, importantOnly);
        replyEmbed(event, Embeds.chatLog(lines, importantOnly));
    }

    private void handleInventory(SlashCommandInteractionEvent event) {
        boolean refresh = optBool(event, "refresh", true);
        event.deferReply(ephemeral()).queue();

        if (!Boolean.TRUE.equals(config().privacy.shareInventory)) {
            replyEmbed(event, Embeds.simple("Inventory sharing is off",
                    "Enable it with `/privacy set key:shareInventory value:true`.", Embeds.WARN));
            return;
        }
        Optional<ClientSession> session = service.activeSession();
        if (session.isEmpty() || !refresh) {
            String clientId = activeOrLastClientId();
            Payloads.Inventory cached = clientId == null ? null : service.cache().inventory(clientId);
            if (cached != null) {
                replyEmbed(event, Embeds.inventory(cached));
                return;
            }
            if (session.isEmpty()) {
                replyEmbed(event, Embeds.error("No Minecraft client is connected."));
                return;
            }
        }
        String clientId = session.get().clientId();
        service.askFor(Protocol.Command.GET_INVENTORY, new JsonObject(), Payloads.Inventory.class)
                .whenComplete((inventory, error) -> {
                    if (error != null) {
                        replyEmbed(event, Embeds.error(friendly(error)));
                        return;
                    }
                    service.cache().putInventory(clientId, inventory);
                    replyEmbed(event, Embeds.inventory(inventory));
                });
    }

    private void handleLocation(SlashCommandInteractionEvent event) {
        event.deferReply(ephemeral()).queue();
        if (!Boolean.TRUE.equals(config().privacy.shareCoordinates)
                && !Boolean.TRUE.equals(config().privacy.shareDimension)) {
            replyEmbed(event, Embeds.simple("Location sharing is off",
                    "Enable it with `/privacy set key:shareCoordinates value:true`.", Embeds.WARN));
            return;
        }
        if (service.activeSession().isEmpty()) {
            String clientId = lastKnownClientId();
            replyEmbed(event, Embeds.location(clientId == null ? null : service.cache().status(clientId)));
            return;
        }
        service.askFor(Protocol.Command.GET_LOCATION, new JsonObject(), Payloads.Status.class)
                .whenComplete((status, error) -> replyEmbed(event,
                        error != null ? Embeds.error(friendly(error)) : Embeds.location(status)));
    }

    private void handleServerInfo(SlashCommandInteractionEvent event) {
        event.deferReply(ephemeral()).queue();
        if (service.activeSession().isEmpty()) {
            replyEmbed(event, Embeds.error("No Minecraft client is connected."));
            return;
        }
        service.askFor(Protocol.Command.GET_SERVER_INFO, new JsonObject(), Payloads.ServerInfo.class)
                .whenComplete((info, error) -> replyEmbed(event,
                        error != null ? Embeds.error(friendly(error)) : Embeds.serverInfo(info)));
    }

    private void handleClients(SlashCommandInteractionEvent event) {
        event.deferReply(ephemeral()).queue();
        List<PairedClient> clients = service.pairing().all();
        if (clients.isEmpty()) {
            replyEmbed(event, Embeds.simple("Paired clients",
                    "Nothing is paired yet. Run `/pair new` to generate a code.", Embeds.NEUTRAL));
            return;
        }
        EmbedBuilder b = new EmbedBuilder()
                .setTitle("Paired clients")
                .setColor(Embeds.INFO)
                .setTimestamp(Instant.now());
        for (PairedClient client : clients) {
            boolean online = service.connectedSessions().stream()
                    .anyMatch(s -> s.clientId().equals(client.clientId));
            StringBuilder value = new StringBuilder();
            value.append(client.revoked ? "🚫 revoked" : (online ? "🟢 connected" : "⚪ offline")).append('\n');
            value.append("id: `").append(client.clientId).append("`\n");
            if (client.minecraftVersion != null || client.modVersion != null) {
                value.append("MC ").append(DiscordText.sanitize(String.valueOf(client.minecraftVersion), 24))
                        .append(" • mod ").append(DiscordText.sanitize(String.valueOf(client.modVersion), 24))
                        .append('\n');
            }
            value.append("last seen: ").append(client.lastSeenMs == 0 ? "never"
                    : DiscordText.duration(System.currentTimeMillis() - client.lastSeenMs) + " ago");
            if (client.revoked && client.revokedReason != null) {
                value.append("\nreason: ").append(DiscordText.sanitize(client.revokedReason, 100));
            }
            b.addField(DiscordText.sanitize(client.label, 64),
                    DiscordText.truncate(value.toString(), DiscordText.EMBED_FIELD_LIMIT), false);
        }
        replyEmbed(event, b.build());
    }

    private void handleHelp(SlashCommandInteractionEvent event) {
        BotConfig config = config();
        String channel = config.discord.statusChannelId.isBlank()
                ? "not set — run `/setchannel`" : "<#" + config.discord.statusChannelId + ">";
        String body = """
                **Read-only**
                `/clientstatus` — what the client is doing right now
                `/location` — world, dimension and coordinates
                `/serverinfo` — server address, ping, connection state
                `/inventory` — text summary of the inventory
                `/chatlog` — recent Minecraft chat

                **Management** (manager role or owner)
                `/screenshot` — request a new Minecraft-window screenshot
                `/monitoring enable|disable|status`
                `/setchannel` — where status updates are posted
                `/setscreenshotinterval` — cadence, `0` disables screenshots
                `/privacy view|set|reset` — what may be shared
                `/disconnect` — drop the client's connection
                `/clients` — list paired clients

                **Owner only**
                `/pair new|cancel` — one-time pairing code
                `/revoke client|purge` — revoke credentials
                """;
        EmbedBuilder b = new EmbedBuilder()
                .setTitle("Minecraft client monitor")
                .setDescription(body)
                .setColor(Embeds.INFO)
                .addField("Monitoring", config.monitoring.enabled ? "🟢 enabled" : "🔴 disabled", true)
                .addField("Status channel", channel, true)
                .addField("Screenshots", config.monitoring.screenshotsEnabled
                        ? "every " + config.monitoring.screenshotIntervalSeconds + "s" : "disabled", true)
                .addField("Connected clients", String.valueOf(service.connectedSessions().size()), true)
                .setTimestamp(Instant.now());
        event.replyEmbeds(b.build()).setEphemeral(ephemeral()).queue();
    }

    // ---- management commands -----------------------------------------------------------------

    private void handleMonitoring(SlashCommandInteractionEvent event, String sub) {
        BotConfig config = config();
        if ("status".equals(sub)) {
            String body = (config.monitoring.enabled ? "🟢 Monitoring is **enabled**." : "🔴 Monitoring is **disabled**.")
                    + "\nStatus interval: " + config.monitoring.statusIntervalSeconds + "s"
                    + "\nScreenshots: " + (config.monitoring.screenshotsEnabled
                    ? "every " + config.monitoring.screenshotIntervalSeconds + "s" : "disabled")
                    + "\nConnected clients: " + service.connectedSessions().size();
            event.replyEmbeds(Embeds.simple("Monitoring", body,
                    config.monitoring.enabled ? Embeds.OK : Embeds.NEUTRAL)).setEphemeral(ephemeral()).queue();
            return;
        }

        boolean enable = "enable".equals(sub);
        if (enable && config.discord.statusChannelId.isBlank()) {
            event.replyEmbeds(Embeds.simple("Set a channel first",
                    "Run `/setchannel` so there is somewhere to post updates, then enable monitoring.",
                    Embeds.WARN)).setEphemeral(true).queue();
            return;
        }
        service.setMonitoring(enable, event.getUser().getName());
        String note = enable
                ? "Monitoring is now **enabled**. The Minecraft client will display an on-screen "
                + "indicator for as long as it is active."
                : "Monitoring is now **disabled**. The client stops collecting and sending data.";
        event.replyEmbeds(Embeds.simple("Monitoring updated", note, enable ? Embeds.OK : Embeds.NEUTRAL))
                .setEphemeral(ephemeral()).queue();
    }

    private void handleSetChannel(SlashCommandInteractionEvent event) {
        GuildChannel channel = event.getOption("channel", OptionMapping::getAsChannel);
        GuildChannel auditChannel = event.getOption("audit_channel", OptionMapping::getAsChannel);
        if (!(channel instanceof TextChannel textChannel)) {
            event.replyEmbeds(Embeds.error("Please choose a text channel.")).setEphemeral(true).queue();
            return;
        }
        if (!textChannel.canTalk()) {
            event.replyEmbeds(Embeds.error(
                            "I cannot send messages in " + textChannel.getAsMention()
                                    + ". Grant me View Channel, Send Messages, Embed Links and Attach Files there."))
                    .setEphemeral(true).queue();
            return;
        }
        String auditId = auditChannel instanceof TextChannel t ? t.getId() : null;
        configStore.update(c -> {
            c.discord.statusChannelId = textChannel.getId();
            if (auditId != null) {
                c.discord.auditChannelId = auditId;
            }
        });
        String body = "Status updates will go to " + textChannel.getAsMention() + "."
                + (auditId == null ? "" : "\nAudit trail will go to <#" + auditId + ">.");
        event.replyEmbeds(Embeds.simple("Channel updated", body, Embeds.OK))
                .setEphemeral(ephemeral()).queue();
    }

    private void handleSetScreenshotInterval(SlashCommandInteractionEvent event) {
        int seconds = (int) optLong(event, "seconds", 0);
        BotConfig config = config();
        if (seconds > 0 && seconds < config.monitoring.minScreenshotIntervalSeconds) {
            event.replyEmbeds(Embeds.error("The minimum interval is "
                            + config.monitoring.minScreenshotIntervalSeconds
                            + "s (set by `monitoring.minScreenshotIntervalSeconds` in config.json)."))
                    .setEphemeral(true).queue();
            return;
        }
        service.setScreenshotInterval(seconds);
        String body = seconds == 0
                ? "Screenshots are now **disabled**. The client will not capture anything until you set an interval again."
                : "Screenshots will be taken every **" + seconds + "s** and posted to the status channel.";
        event.replyEmbeds(Embeds.simple("Screenshot interval updated", body,
                seconds == 0 ? Embeds.NEUTRAL : Embeds.OK)).setEphemeral(ephemeral()).queue();
    }

    private void handlePrivacy(SlashCommandInteractionEvent event, String sub) {
        if ("set".equals(sub)) {
            String key = event.getOption("key", "", OptionMapping::getAsString);
            boolean value = optBool(event, "value", false);
            if (!service.setPrivacy(key, value)) {
                event.replyEmbeds(Embeds.error("Unknown privacy key `"
                        + DiscordText.sanitize(key, 40) + "`.")).setEphemeral(true).queue();
                return;
            }
            event.replyEmbeds(Embeds.simple("Privacy updated",
                            "`" + key + "` is now **" + (value ? "shared" : "not shared") + "**."
                                    + "\nThe change has been pushed to the connected client immediately.",
                            value ? Embeds.WARN : Embeds.OK))
                    .setEphemeral(ephemeral()).queue();
            return;
        }
        if ("reset".equals(sub)) {
            configStore.update(c -> c.privacy = Payloads.Privacy.defaults());
            service.pushSettings();
            event.replyEmbeds(Embeds.simple("Privacy reset",
                    "All privacy switches are back to their defaults.", Embeds.OK))
                    .setEphemeral(ephemeral()).queue();
            return;
        }

        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Boolean> entry : config().privacyAsMap().entrySet()) {
            sb.append(Boolean.TRUE.equals(entry.getValue()) ? "✅ " : "🚫 ")
                    .append('`').append(entry.getKey()).append("`\n");
        }
        sb.append("\nChange one with `/privacy set key:<name> value:<true|false>`.");
        sb.append("\nThe mod enforces these locally: a field switched off is never collected or sent.");
        event.replyEmbeds(Embeds.simple("Privacy settings", sb.toString(), Embeds.INFO))
                .setEphemeral(ephemeral()).queue();
    }

    private void handleDisconnect(SlashCommandInteractionEvent event) {
        String requested = event.getOption("client", "", OptionMapping::getAsString);
        event.deferReply(ephemeral()).queue();

        String clientId;
        if (!requested.isBlank()) {
            if (!requested.matches("mc_[A-Za-z0-9_-]{1,32}")) {
                replyEmbed(event, Embeds.error("That does not look like a client id."));
                return;
            }
            clientId = requested;
        } else {
            Optional<ClientSession> session = service.activeSession();
            if (session.isEmpty()) {
                replyEmbed(event, Embeds.error("No Minecraft client is connected."));
                return;
            }
            clientId = session.get().clientId();
        }

        // Ask the mod to shut down cleanly first, then close the socket regardless of whether it
        // answered -- a wedged client must still end up disconnected.
        service.ask(Protocol.Command.DISCONNECT, new JsonObject())
                .whenComplete((response, error) -> {
                    boolean closed = service.disconnectClient(clientId, "disconnected by "
                            + event.getUser().getName());
                    replyEmbed(event, Embeds.simple("Disconnected",
                            closed
                                    ? "Client `" + clientId + "` has been disconnected. Its credentials are "
                                    + "still valid, so it will reconnect on its own unless you revoke it or "
                                    + "turn the mod off in game."
                                    : "Client `" + clientId + "` was not connected.",
                            Embeds.NEUTRAL));
                });
    }

    // ---- owner-only commands -----------------------------------------------------------------

    private void handlePair(SlashCommandInteractionEvent event, String sub, String userId) {
        if ("cancel".equals(sub)) {
            int cancelled = service.pairing().cancelCodes(userId);
            event.replyEmbeds(Embeds.simple("Pairing cancelled",
                            cancelled == 0 ? "You had no outstanding pairing code."
                                    : "Your outstanding pairing code has been invalidated.", Embeds.OK))
                    .setEphemeral(true).queue();
            return;
        }

        String code = service.pairing().issueCode(userId);
        BotConfig config = config();
        String host = config.server.bindHost;
        String scheme = config.server.tlsEnabled ? "wss" : "ws";
        String url = scheme + "://" + host + ":" + config.server.port;

        String body = "**Pairing code: `" + code + "`**\n"
                + "Valid for " + config.server.pairingCodeTtlSeconds / 60 + " minutes, single use.\n\n"
                + "In Minecraft, run:\n"
                + "```\n/mcmonitor connect " + url + "\n/mcmonitor pair " + code + "\n```\n"
                + "The code is exchanged for a permanent key over the encrypted connection and is "
                + "then discarded. Do not share it — anyone who has it during those minutes can "
                + "pair a client.";
        // Always ephemeral, whatever the config says: this message contains a live secret.
        event.replyEmbeds(Embeds.simple("Pair a Minecraft client", body, Embeds.WARN))
                .setEphemeral(true).queue();
        audit.security("pair_code_issued", "by user id " + userId);
    }

    private void handleRevoke(SlashCommandInteractionEvent event, String sub) {
        if ("purge".equals(sub)) {
            int removed = service.pairing().purgeRevoked();
            event.replyEmbeds(Embeds.simple("Purged",
                    removed + " revoked client record(s) deleted.", Embeds.OK))
                    .setEphemeral(ephemeral()).queue();
            return;
        }

        String clientId = event.getOption("client_id", "", OptionMapping::getAsString);
        String reason = event.getOption("reason", "revoked by owner", OptionMapping::getAsString);
        if (!clientId.matches("mc_[A-Za-z0-9_-]{1,32}")) {
            event.replyEmbeds(Embeds.error("That does not look like a client id. Run `/clients` to see them."))
                    .setEphemeral(true).queue();
            return;
        }
        boolean revoked = service.revokeClient(clientId, reason);
        event.replyEmbeds(Embeds.simple(revoked ? "Client revoked" : "Nothing to revoke",
                        revoked
                                ? "`" + clientId + "` can no longer connect. Its key has been destroyed and its "
                                + "cached data forgotten. Pair again with `/pair new` if you want it back."
                                : "No active client with that id.",
                        revoked ? Embeds.DANGER : Embeds.NEUTRAL))
                .setEphemeral(ephemeral()).queue();
    }

    // ---- helpers -----------------------------------------------------------------------------

    private String lastKnownClientId() {
        return service.pairing().all().stream()
                .filter(PairedClient::isActive)
                .map(c -> c.clientId)
                .findFirst()
                .orElse(null);
    }

    private String activeOrLastClientId() {
        return service.activeSession().map(ClientSession::clientId).orElseGet(this::lastKnownClientId);
    }

    /** Replies through the deferred hook, swallowing "interaction expired" style failures. */
    private void replyEmbed(SlashCommandInteractionEvent event, MessageEmbed embed) {
        event.getHook().sendMessageEmbeds(embed)
                .setAllowedMentions(List.of())
                .queue(null, err -> LOG.warn("Could not deliver a command reply: {}", err.getMessage()));
    }

    private void respondError(SlashCommandInteractionEvent event, String message) {
        try {
            if (event.isAcknowledged()) {
                event.getHook().sendMessageEmbeds(Embeds.error(message)).queue(null, e -> {
                });
            } else {
                event.replyEmbeds(Embeds.error(message)).setEphemeral(true).queue(null, e -> {
                });
            }
        } catch (RuntimeException ignored) {
            // The interaction is gone; the log entry from the caller is enough.
        }
    }

    /**
     * Turns an async failure into a sentence a human can act on. Internal exception text is never
     * shown verbatim -- it can carry paths and other detail that does not belong in a channel.
     */
    private static String friendly(Throwable error) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null
                ? error.getCause() : error;
        if (cause instanceof java.util.concurrent.TimeoutException) {
            return "The Minecraft client did not answer in time. It may be loading a world, minimised, or "
                    + "have lost its connection.";
        }
        if (cause instanceof IllegalStateException) {
            return DiscordText.sanitize(String.valueOf(cause.getMessage()), 400);
        }
        if (cause instanceof java.io.IOException) {
            return "The connection to the Minecraft client dropped before it could answer.";
        }
        LOG.warn("Command failed: {}", Redaction.scrub(String.valueOf(cause)));
        return "The Minecraft client could not complete that request.";
    }

    /** A short, redacted rendering of the options, for the audit trail. */
    private static String describeOptions(SlashCommandInteractionEvent event) {
        StringBuilder sb = new StringBuilder();
        for (OptionMapping option : event.getOptions()) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(option.getName()).append('=');
            // Never record a raw value that might be a secret.
            if (option.getName().toLowerCase().contains("code")
                    || option.getName().toLowerCase().contains("token")) {
                sb.append("[redacted]");
            } else {
                sb.append(DiscordText.truncate(option.getAsString(), 60));
            }
        }
        return sb.toString();
    }

    private static boolean optBool(SlashCommandInteractionEvent event, String name, boolean fallback) {
        OptionMapping option = event.getOption(name);
        return option == null ? fallback : option.getAsBoolean();
    }

    private static long optLong(SlashCommandInteractionEvent event, String name, long fallback) {
        OptionMapping option = event.getOption(name);
        return option == null ? fallback : option.getAsLong();
    }
}
