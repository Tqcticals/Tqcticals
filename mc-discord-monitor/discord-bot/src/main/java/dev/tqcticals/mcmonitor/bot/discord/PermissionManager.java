package dev.tqcticals.mcmonitor.bot.discord;

import dev.tqcticals.mcmonitor.bot.BotConfig;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;

import java.util.List;
import java.util.function.Supplier;

/**
 * Decides who may run what.
 *
 * <h2>Model</h2>
 * Three tiers, checked in order:
 * <ul>
 *   <li><b>Owner</b> -- the single Discord user id in {@code discord.ownerUserId}. Always allowed
 *       everything, and can never be locked out by a bad role edit. Only the owner may pair or
 *       revoke clients, because those two operations create and destroy credentials.</li>
 *   <li><b>Manager</b> -- users in {@code managerUserIds} or holding a role in
 *       {@code managerRoleIds}. May change monitoring, privacy, channels and intervals.</li>
 *   <li><b>Viewer</b> -- users in {@code viewerUserIds} or holding a role in {@code viewerRoleIds}.
 *       Read-only commands. If no viewer lists are configured, managers are the viewers.</li>
 * </ul>
 *
 * <p>Guild allowlisting is enforced first: if {@code allowedGuildIds} is non-empty, commands from
 * any other guild are refused outright, and direct messages are refused for everyone except the
 * owner. This means adding the bot to someone else's server grants them nothing.
 */
public final class PermissionManager {

    /** Access tier required by a command. */
    public enum Tier {
        VIEWER,
        MANAGER,
        OWNER
    }

    /** Why a command was allowed or refused. The reason is shown to the user and written to audit. */
    public record Decision(boolean allowed, String reason) {
        static Decision allow(String reason) {
            return new Decision(true, reason);
        }

        static Decision deny(String reason) {
            return new Decision(false, reason);
        }
    }

    private final Supplier<BotConfig> configSupplier;

    public PermissionManager(Supplier<BotConfig> configSupplier) {
        this.configSupplier = configSupplier;
    }

    /** True when the config still has the placeholder owner id, i.e. setup is incomplete. */
    public boolean ownerConfigured() {
        String owner = configSupplier.get().discord.ownerUserId;
        return owner != null && owner.matches("\\d{5,25}");
    }

    public boolean isOwner(User user) {
        return user != null && user.getId().equals(configSupplier.get().discord.ownerUserId);
    }

    /** Evaluates one interaction against the tier its command requires. */
    public Decision check(SlashCommandInteractionEvent event, Tier required) {
        BotConfig.Discord cfg = configSupplier.get().discord;
        User user = event.getUser();

        if (!ownerConfigured()) {
            return Decision.deny("The bot has no owner configured yet. "
                    + "Set `discord.ownerUserId` in config.json to your Discord user id and restart.");
        }

        boolean owner = isOwner(user);
        if (owner) {
            // The owner is checked before the guild allowlist so a misconfigured allowlist is
            // always recoverable.
            return Decision.allow("owner");
        }

        if (!event.isFromGuild()) {
            return Decision.deny("Only the bot owner may use commands in direct messages.");
        }
        String guildId = event.getGuild() == null ? "" : event.getGuild().getId();
        if (!cfg.allowedGuildIds.isEmpty() && !cfg.allowedGuildIds.contains(guildId)) {
            return Decision.deny("This server is not on the bot's allowed-guild list.");
        }

        if (required == Tier.OWNER) {
            return Decision.deny("Only the bot owner may run this command.");
        }

        Member member = event.getMember();
        boolean manager = cfg.managerUserIds.contains(user.getId()) || hasAnyRole(member, cfg.managerRoleIds);
        if (manager) {
            return Decision.allow("manager");
        }
        if (required == Tier.MANAGER) {
            return Decision.deny("You need a manager role to run this command.");
        }

        boolean viewerListsEmpty = cfg.viewerRoleIds.isEmpty() && cfg.viewerUserIds.isEmpty();
        if (viewerListsEmpty) {
            // No viewer tier configured: read access is managers-only, and we already know this
            // user is not one.
            return Decision.deny("You are not authorised to use this bot.");
        }
        boolean viewer = cfg.viewerUserIds.contains(user.getId()) || hasAnyRole(member, cfg.viewerRoleIds);
        return viewer
                ? Decision.allow("viewer")
                : Decision.deny("You are not authorised to use this bot.");
    }

    private static boolean hasAnyRole(Member member, List<String> roleIds) {
        if (member == null || roleIds.isEmpty()) {
            return false;
        }
        for (Role role : member.getRoles()) {
            if (roleIds.contains(role.getId())) {
                return true;
            }
        }
        return false;
    }
}
