package dev.tqcticals.mcmonitor.client.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.tqcticals.mcmonitor.client.McMonitorClient;
import dev.tqcticals.mcmonitor.client.config.ModConfig;
import dev.tqcticals.mcmonitor.client.net.MonitorConnection;
import dev.tqcticals.mcmonitor.client.protocol.Payloads;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

/**
 * The in-game {@code /mcmonitor} command.
 *
 * <p>This is a <em>client</em> command: Brigadier handles it locally and it is never transmitted to
 * the Minecraft server, so the pairing code typed here does not reach anyone else's server log.
 *
 * <p>Subcommands:
 * <ul>
 *   <li>{@code /mcmonitor status} -- connection state, what is being shared, screenshot state</li>
 *   <li>{@code /mcmonitor connect <url>} -- set the bot URL and connect</li>
 *   <li>{@code /mcmonitor pair <code>} -- redeem a one-time code from {@code /pair new}</li>
 *   <li>{@code /mcmonitor unpair} -- delete the stored credentials</li>
 *   <li>{@code /mcmonitor disconnect} / {@code reconnect}</li>
 *   <li>{@code /mcmonitor privacy <key> <true|false>} -- local privacy switches</li>
 *   <li>{@code /mcmonitor screenshots <on|off>} -- the local screenshot switch</li>
 *   <li>{@code /mcmonitor reload} -- re-read the config file after hand-editing it</li>
 * </ul>
 */
public final class McMonitorCommand {

    private McMonitorCommand() {
    }

    public static void register(McMonitorClient mod) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(build(mod)));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> build(McMonitorClient mod) {
        return ClientCommands.literal("mcmonitor")
                .executes(context -> {
                    showStatus(context.getSource(), mod);
                    return 1;
                })
                .then(ClientCommands.literal("status")
                        .executes(context -> {
                            showStatus(context.getSource(), mod);
                            return 1;
                        }))
                .then(ClientCommands.literal("connect")
                        .then(ClientCommands.argument("url", StringArgumentType.greedyString())
                                .executes(context -> {
                                    String url = StringArgumentType.getString(context, "url").trim();
                                    return connect(context.getSource(), mod, url);
                                })))
                .then(ClientCommands.literal("pair")
                        .then(ClientCommands.argument("code", StringArgumentType.greedyString())
                                .executes(context -> {
                                    String code = StringArgumentType.getString(context, "code").trim();
                                    return pair(context.getSource(), mod, code);
                                })))
                .then(ClientCommands.literal("unpair")
                        .executes(context -> {
                            mod.unpair();
                            feedback(context.getSource(),
                                    "Credentials deleted. This client is no longer paired.", ChatFormatting.YELLOW);
                            return 1;
                        }))
                .then(ClientCommands.literal("reconnect")
                        .executes(context -> {
                            mod.connection().reconnectNow();
                            feedback(context.getSource(), "Reconnecting…", ChatFormatting.GRAY);
                            return 1;
                        }))
                .then(ClientCommands.literal("disconnect")
                        .executes(context -> {
                            mod.disconnect("disconnected in game");
                            feedback(context.getSource(),
                                    "Disconnected from the Discord bot.", ChatFormatting.YELLOW);
                            return 1;
                        }))
                .then(ClientCommands.literal("screenshots")
                        .then(ClientCommands.literal("on")
                                .executes(context -> setScreenshots(context.getSource(), mod, true)))
                        .then(ClientCommands.literal("off")
                                .executes(context -> setScreenshots(context.getSource(), mod, false))))
                .then(ClientCommands.literal("reload")
                        .executes(context -> {
                            mod.reloadConfig();
                            feedback(context.getSource(), "Configuration reloaded from disk.", ChatFormatting.GRAY);
                            return 1;
                        }))
                .then(buildPrivacy(mod));
    }

    /** {@code /mcmonitor privacy <key> <true|false>} with one literal per valid key. */
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildPrivacy(McMonitorClient mod) {
        LiteralArgumentBuilder<FabricClientCommandSource> privacy =
                ClientCommands.literal("privacy")
                        .executes(context -> {
                            showPrivacy(context.getSource(), mod.config());
                            return 1;
                        });
        for (String key : Payloads.Privacy.KEYS) {
            privacy = privacy.then(ClientCommands.literal(key)
                    .then(ClientCommands.literal("true")
                            .executes(context -> setPrivacy(context.getSource(), mod, key, true)))
                    .then(ClientCommands.literal("false")
                            .executes(context -> setPrivacy(context.getSource(), mod, key, false))));
        }
        return privacy;
    }

    // ---- actions -----------------------------------------------------------------------------

    private static int connect(FabricClientCommandSource source, McMonitorClient mod, String url) {
        if (!url.startsWith("ws://") && !url.startsWith("wss://")) {
            feedback(source, "The URL must start with wss:// (or ws:// for 127.0.0.1 only).",
                    ChatFormatting.RED);
            return 0;
        }
        if (url.length() > 200) {
            feedback(source, "That URL is unreasonably long.", ChatFormatting.RED);
            return 0;
        }
        mod.setServerUrl(url);
        feedback(source, "Bot URL set to " + url + ". Connecting…", ChatFormatting.GRAY);
        return 1;
    }

    private static int pair(FabricClientCommandSource source, McMonitorClient mod, String code) {
        String cleaned = code.replaceAll("[^A-Za-z0-9-]", "");
        if (cleaned.length() < 4 || cleaned.length() > 32) {
            feedback(source, "That does not look like a pairing code. Run /pair new in Discord.",
                    ChatFormatting.RED);
            return 0;
        }
        if (!mod.config().hasServerUrl()) {
            feedback(source, "Set the bot URL first: /mcmonitor connect wss://host:port",
                    ChatFormatting.RED);
            return 0;
        }
        mod.connection().pairWith(cleaned);
        feedback(source, "Pairing… watch for a confirmation message.", ChatFormatting.GRAY);
        return 1;
    }

    private static int setScreenshots(FabricClientCommandSource source, McMonitorClient mod, boolean allow) {
        mod.configManager().update(config -> config.allowScreenshots = allow);
        mod.publishSettings();
        feedback(source, allow
                        ? "Screenshots are now allowed. They still only happen when Discord asks and the "
                        + "shareScreenshots switch is on."
                        : "Screenshots are now blocked on this machine. Discord cannot re-enable them.",
                allow ? ChatFormatting.YELLOW : ChatFormatting.GREEN);
        return 1;
    }

    private static int setPrivacy(FabricClientCommandSource source, McMonitorClient mod,
                                  String key, boolean value) {
        boolean ok = mod.setPrivacy(key, value);
        if (!ok) {
            feedback(source, "Unknown privacy key: " + key, ChatFormatting.RED);
            return 0;
        }
        feedback(source, key + " -> " + (value ? "shared" : "not shared"),
                value ? ChatFormatting.YELLOW : ChatFormatting.GREEN);
        return 1;
    }

    // ---- output ------------------------------------------------------------------------------

    private static void showStatus(FabricClientCommandSource source, McMonitorClient mod) {
        ModConfig config = mod.config();
        MonitorConnection connection = mod.connection();

        feedback(source, "── Minecraft client monitor ──", ChatFormatting.DARK_AQUA);
        feedback(source, "Connection: " + connection.state()
                + (connection.clientId() == null ? "" : " (" + connection.clientId() + ")"),
                connection.isAuthenticated() ? ChatFormatting.GREEN : ChatFormatting.GRAY);
        feedback(source, "Bot URL: " + (config.hasServerUrl() ? config.serverUrl : "not set"),
                ChatFormatting.GRAY);
        feedback(source, "Monitoring: " + (mod.isMonitoringEnabled() ? "ENABLED" : "disabled"),
                mod.isMonitoringEnabled() ? ChatFormatting.RED : ChatFormatting.GREEN);
        feedback(source, "Screenshots: " + (config.allowScreenshots
                        ? "allowed locally, interval " + mod.screenshotIntervalSeconds() + "s"
                        : "blocked locally"),
                config.allowScreenshots ? ChatFormatting.YELLOW : ChatFormatting.GREEN);
        if (connection.lastError() != null) {
            feedback(source, "Last error: " + connection.lastError(), ChatFormatting.RED);
        }
        feedback(source, "Run /mcmonitor privacy to see what may be shared.", ChatFormatting.DARK_GRAY);
    }

    private static void showPrivacy(FabricClientCommandSource source, ModConfig config) {
        feedback(source, "── Privacy switches (local, authoritative) ──", ChatFormatting.DARK_AQUA);
        Payloads.Privacy privacy = config.privacy;
        line(source, "shareCoordinates", privacy.shareCoordinates);
        line(source, "shareDimension", privacy.shareDimension);
        line(source, "shareServerAddress", privacy.shareServerAddress);
        line(source, "shareUsername", privacy.shareUsername);
        line(source, "shareHealth", privacy.shareHealth);
        line(source, "shareInventory", privacy.shareInventory);
        line(source, "shareHeldItem", privacy.shareHeldItem);
        line(source, "shareScreenName", privacy.shareScreenName);
        line(source, "shareScreenDetail", privacy.shareScreenDetail);
        line(source, "sharePerformance", privacy.sharePerformance);
        line(source, "shareChat", privacy.shareChat);
        line(source, "shareOutgoingChat", privacy.shareOutgoingChat);
        line(source, "shareScreenshots", privacy.shareScreenshots);
        feedback(source, "Change with /mcmonitor privacy <key> <true|false>", ChatFormatting.DARK_GRAY);
    }

    private static void line(FabricClientCommandSource source, String key, Boolean value) {
        boolean on = Boolean.TRUE.equals(value);
        feedback(source, (on ? "  [on ] " : "  [off] ") + key, on ? ChatFormatting.YELLOW : ChatFormatting.GREEN);
    }

    private static void feedback(FabricClientCommandSource source, String message, ChatFormatting formatting) {
        source.sendFeedback(Component.literal(message).withStyle(formatting));
    }
}
