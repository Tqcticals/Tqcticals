package dev.tqcticals.mcmonitor.bot.discord;

import dev.tqcticals.mcmonitor.bot.protocol.Payloads;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.CommandData;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Declarative definitions of every slash command, and the access tier each one needs.
 *
 * <p>The tier map is the single source of truth used by {@link CommandHandler} -- a command with no
 * entry defaults to {@link PermissionManager.Tier#OWNER}, so forgetting to classify a new command
 * fails closed rather than open.
 *
 * <p>Note what is <em>not</em> here: there is no command that runs a shell command, reads an
 * arbitrary file, downloads anything, moves the mouse or presses a key. The client exposes a fixed
 * vocabulary of read-only queries plus its own settings, and nothing else is reachable.
 */
public final class SlashCommands {

    private SlashCommands() {
    }

    /** Required access tier per command name. */
    public static final Map<String, PermissionManager.Tier> TIERS = Map.ofEntries(
            Map.entry("clientstatus", PermissionManager.Tier.VIEWER),
            Map.entry("chatlog", PermissionManager.Tier.VIEWER),
            Map.entry("inventory", PermissionManager.Tier.VIEWER),
            Map.entry("location", PermissionManager.Tier.VIEWER),
            Map.entry("serverinfo", PermissionManager.Tier.VIEWER),
            Map.entry("help", PermissionManager.Tier.VIEWER),
            Map.entry("screenshot", PermissionManager.Tier.MANAGER),
            Map.entry("monitoring", PermissionManager.Tier.MANAGER),
            Map.entry("setchannel", PermissionManager.Tier.MANAGER),
            Map.entry("setscreenshotinterval", PermissionManager.Tier.MANAGER),
            Map.entry("privacy", PermissionManager.Tier.MANAGER),
            Map.entry("disconnect", PermissionManager.Tier.MANAGER),
            Map.entry("clients", PermissionManager.Tier.MANAGER),
            Map.entry("pair", PermissionManager.Tier.OWNER),
            Map.entry("revoke", PermissionManager.Tier.OWNER)
    );

    /** Fails closed for anything not explicitly classified above. */
    public static PermissionManager.Tier tierFor(String commandName) {
        return TIERS.getOrDefault(commandName, PermissionManager.Tier.OWNER);
    }

    /** Builds the command set to register with Discord. */
    public static List<CommandData> all() {
        List<CommandData> commands = new ArrayList<>();

        commands.add(Commands.slash("clientstatus", "Show what the Minecraft client is currently doing.")
                .addOption(OptionType.BOOLEAN, "refresh",
                        "Ask the client for a fresh snapshot instead of using the cached one.", false));

        commands.add(Commands.slash("screenshot", "Request a new screenshot of the Minecraft window."));

        commands.add(Commands.slash("chatlog", "Show recent Minecraft chat messages.")
                .addOptions(new OptionData(OptionType.INTEGER, "count",
                        "How many lines to show (1-30).", false)
                        .setRequiredRange(1, 30))
                .addOption(OptionType.BOOLEAN, "important_only",
                        "Only show lines the filter marked important.", false));

        commands.add(Commands.slash("inventory", "Show a text summary of the player's inventory.")
                .addOption(OptionType.BOOLEAN, "refresh",
                        "Ask the client for a fresh inventory instead of using the cached one.", false));

        commands.add(Commands.slash("location",
                "Show the player's world, dimension and coordinates (if location sharing is on)."));

        commands.add(Commands.slash("serverinfo",
                "Show the Minecraft server address, ping and connection status."));

        commands.add(Commands.slash("monitoring", "Enable or disable authorised monitoring.")
                .addSubcommands(
                        new SubcommandData("enable", "Enable monitoring. The client shows an in-game indicator."),
                        new SubcommandData("disable", "Disable monitoring. The client stops sending data."),
                        new SubcommandData("status", "Show whether monitoring is currently enabled.")));

        commands.add(Commands.slash("setchannel", "Choose which channel receives status updates.")
                .addOptions(new OptionData(OptionType.CHANNEL, "channel",
                        "The text channel for status updates, chat relay and screenshots.", true)
                        .setChannelTypes(ChannelType.TEXT))
                .addOptions(new OptionData(OptionType.CHANNEL, "audit_channel",
                        "Optional separate channel for the command audit trail.", false)
                        .setChannelTypes(ChannelType.TEXT)));

        commands.add(Commands.slash("setscreenshotinterval", "Change how often screenshots are taken.")
                .addOptions(new OptionData(OptionType.INTEGER, "seconds",
                        "Seconds between screenshots. 0 disables screenshots entirely.", true)
                        .setRequiredRange(0, 86400)));

        commands.add(Commands.slash("privacy", "View or change what the client is allowed to share.")
                .addSubcommands(
                        new SubcommandData("view", "Show every privacy switch and its current value."),
                        new SubcommandData("set", "Change one privacy switch.")
                                .addOptions(privacyKeyOption(), new OptionData(OptionType.BOOLEAN, "value",
                                        "Whether this information may be shared.", true)),
                        new SubcommandData("reset", "Restore the default privacy settings.")));

        commands.add(Commands.slash("disconnect", "Safely disconnect the Minecraft mod from the bot.")
                .addOption(OptionType.STRING, "client",
                        "Client id to disconnect. Defaults to the active client.", false));

        commands.add(Commands.slash("clients", "List paired clients and their connection state."));

        commands.add(Commands.slash("pair", "Generate a one-time pairing code for a Minecraft client.")
                .addSubcommands(
                        new SubcommandData("new", "Generate a fresh single-use pairing code."),
                        new SubcommandData("cancel", "Invalidate any pairing code you have outstanding.")));

        commands.add(Commands.slash("revoke", "Revoke a paired client's credentials.")
                .addSubcommands(
                        new SubcommandData("client", "Revoke one client permanently.")
                                .addOption(OptionType.STRING, "client_id", "The client id to revoke.", true)
                                .addOption(OptionType.STRING, "reason", "Why it is being revoked.", false),
                        new SubcommandData("purge", "Delete the records of already-revoked clients.")));

        commands.add(Commands.slash("help", "Explain the available commands and the current setup."));

        // Deliberately left at Discord's default visibility. Authorisation lives in config.json and
        // is enforced by PermissionManager on every invocation, so config.json is the single source
        // of truth; layering Discord's own default-permission gate on top produces a confusing
        // two-place setup where a correctly-configured manager still gets "command not found".
        // If you also want the commands hidden from the picker for unauthorised members, restrict
        // them in Server Settings -> Integrations -> (your bot); see the README.
        return commands;
    }

    /** The privacy key option, populated with every valid key so the user cannot mistype one. */
    private static OptionData privacyKeyOption() {
        OptionData option = new OptionData(OptionType.STRING, "key",
                "Which piece of information this applies to.", true);
        for (String key : Payloads.Privacy.KEYS) {
            option.addChoice(key, key);
        }
        return option;
    }
}
