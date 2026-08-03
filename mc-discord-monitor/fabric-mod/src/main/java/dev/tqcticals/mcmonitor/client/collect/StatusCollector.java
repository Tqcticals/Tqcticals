package dev.tqcticals.mcmonitor.client.collect;

import dev.tqcticals.mcmonitor.client.config.ModConfig;
import dev.tqcticals.mcmonitor.client.protocol.Payloads;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;

/**
 * Builds the {@link Payloads.Status} snapshot from the running client.
 *
 * <h2>The privacy contract</h2>
 * This class is the enforcement point for every privacy switch. A field whose switch is off is left
 * {@code null} -- it is never collected, never sent, and never reaches the bot in any form. That is
 * why enforcement lives on the client rather than in the bot: even if the bot were replaced by a
 * hostile one, it could not talk this mod into revealing something the user turned off.
 *
 * <p>Everything read here is client-side state the player can already see on their own screen. The
 * class never reads a file, a token, another process, or anything outside the game.
 */
public final class StatusCollector {

    private final long sessionStartMs = System.currentTimeMillis();

    /** Coarse screen categories, so "which GUI is open" can be shared without leaking GUI contents. */
    public static final String SCREEN_GAMEPLAY = "In game";
    public static final String SCREEN_INVENTORY = "Inventory";
    public static final String SCREEN_CONTAINER = "Container";
    public static final String SCREEN_MENU = "Menu";
    public static final String SCREEN_CHAT = "Chat";
    public static final String SCREEN_LOADING = "Loading";

    /**
     * Takes a snapshot. Must be called on the Minecraft client thread.
     *
     * @param monitoringEnabled whether monitoring is currently on, echoed back for the status card
     */
    public Payloads.Status collect(MinecraftClient client, ModConfig config, boolean monitoringEnabled) {
        Payloads.Privacy privacy = config.privacy;
        Payloads.Status status = new Payloads.Status();

        status.online = true;
        status.sessionUptimeMs = System.currentTimeMillis() - sessionStartMs;
        status.monitoringEnabled = monitoringEnabled;
        status.screenshotsEnabled = config.allowScreenshots && Boolean.TRUE.equals(privacy.shareScreenshots);
        status.modVersion = Versions.modVersion();
        status.minecraftVersion = Versions.minecraftVersion();

        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;

        // ---- identity -------------------------------------------------------------------------
        if (Boolean.TRUE.equals(privacy.shareUsername)) {
            if (player != null) {
                status.username = player.getGameProfile().getName();
            } else if (client.getSession() != null) {
                status.username = client.getSession().getUsername();
            }
        }

        // ---- server ---------------------------------------------------------------------------
        if (Boolean.TRUE.equals(privacy.shareServerAddress)) {
            status.singleplayer = client.isInSingleplayer();
            ServerInfo server = client.getCurrentServerEntry();
            if (server != null) {
                status.serverAddress = server.address;
                status.serverName = server.name;
            }
        }

        // ---- world ----------------------------------------------------------------------------
        if (world != null && Boolean.TRUE.equals(privacy.shareDimension)) {
            status.dimension = world.getRegistryKey().getValue().toString();
        }
        if (player != null && Boolean.TRUE.equals(privacy.shareCoordinates)) {
            status.x = player.getX();
            status.y = player.getY();
            status.z = player.getZ();
        }

        // ---- vitals ---------------------------------------------------------------------------
        if (player != null && Boolean.TRUE.equals(privacy.shareHealth)) {
            status.health = player.getHealth();
            status.maxHealth = player.getMaxHealth();
            status.food = player.getHungerManager().getFoodLevel();
            status.armor = player.getArmor();
            status.experienceLevel = player.experienceLevel;
        }

        // ---- held item ------------------------------------------------------------------------
        if (player != null && Boolean.TRUE.equals(privacy.shareHeldItem)) {
            ItemStack held = player.getMainHandStack();
            status.heldItem = held.isEmpty() ? "empty hand" : describeStack(held);
        }

        // ---- current screen -------------------------------------------------------------------
        if (Boolean.TRUE.equals(privacy.shareScreenName)) {
            status.screenCategory = categoriseScreen(client);
            if (Boolean.TRUE.equals(privacy.shareScreenDetail)) {
                Screen screen = client.currentScreen;
                if (screen != null) {
                    String title = screen.getTitle().getString();
                    status.screenDetail = title.isBlank() ? screen.getClass().getSimpleName() : title;
                }
            }
        }

        // ---- performance ----------------------------------------------------------------------
        if (Boolean.TRUE.equals(privacy.sharePerformance)) {
            status.fps = currentFps(client);
            status.pingMs = currentPing(client);
        }

        return status;
    }

    /** Ping to the current server, or null when in singleplayer or not yet known. */
    public static Integer currentPing(MinecraftClient client) {
        if (client.player == null || client.getNetworkHandler() == null) {
            return null;
        }
        PlayerListEntry entry = client.getNetworkHandler()
                .getPlayerListEntry(client.player.getGameProfile().getId());
        if (entry == null) {
            return null;
        }
        int latency = entry.getLatency();
        return latency <= 0 ? null : latency;
    }

    /**
     * Current frame rate.
     *
     * <p>Version-sensitive: {@code getCurrentFps()} exists on 1.20.2+. On older versions the value
     * lives in {@code fpsDebugString} and has to be parsed out -- see the compatibility table in
     * the README.
     */
    public static Integer currentFps(MinecraftClient client) {
        try {
            return client.getCurrentFps();
        } catch (NoSuchMethodError | NoClassDefFoundError error) {
            return null;
        }
    }

    /**
     * Maps the open screen to a coarse category.
     *
     * <p>Deliberately coarse: "a container is open" is useful context for a status card, while the
     * container's contents and title are a separate, off-by-default switch.
     */
    public static String categoriseScreen(MinecraftClient client) {
        Screen screen = client.currentScreen;
        if (screen == null) {
            return client.player == null ? SCREEN_LOADING : SCREEN_GAMEPLAY;
        }
        if (screen instanceof InventoryScreen) {
            return SCREEN_INVENTORY;
        }
        if (screen instanceof HandledScreen<?>) {
            return SCREEN_CONTAINER;
        }
        String name = screen.getClass().getSimpleName();
        if (name.contains("Chat")) {
            return SCREEN_CHAT;
        }
        if (name.contains("Progress") || name.contains("Download") || name.contains("Connect")
                || name.contains("Loading")) {
            return SCREEN_LOADING;
        }
        return SCREEN_MENU;
    }

    /** A short, human-readable rendering of an item stack. Never includes NBT. */
    public static String describeStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "empty";
        }
        String name = stack.getName().getString();
        return stack.getCount() > 1 ? name + " x" + stack.getCount() : name;
    }

    public long sessionStartMs() {
        return sessionStartMs;
    }

    /** Convenience: server info for {@code /serverinfo}, honouring the same privacy switch. */
    public Payloads.ServerInfo collectServerInfo(MinecraftClient client, ModConfig config, long joinedAtMs) {
        Payloads.ServerInfo info = new Payloads.ServerInfo();
        info.connected = client.world != null;
        info.minecraftVersion = Versions.minecraftVersion();
        if (Boolean.TRUE.equals(config.privacy.shareServerAddress)) {
            info.singleplayer = client.isInSingleplayer();
            ServerInfo server = client.getCurrentServerEntry();
            if (server != null) {
                info.address = server.address;
                info.name = server.name;
            }
        }
        if (Boolean.TRUE.equals(config.privacy.sharePerformance)) {
            info.pingMs = currentPing(client);
        }
        info.connectedSinceMs = joinedAtMs > 0 ? joinedAtMs : null;
        return info;
    }
}
