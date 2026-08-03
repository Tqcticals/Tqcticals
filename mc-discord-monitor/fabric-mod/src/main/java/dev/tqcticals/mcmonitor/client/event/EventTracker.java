package dev.tqcticals.mcmonitor.client.event;

import dev.tqcticals.mcmonitor.client.config.ModConfig;
import dev.tqcticals.mcmonitor.client.protocol.Payloads;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Watches the client for state transitions worth reporting, by comparing this tick against the last.
 *
 * <p>Detected here: dimension change, death, respawn, and crossing the low-health threshold.
 * Server join and leave come from Fabric's connection events instead, because those are signalled
 * explicitly and do not need polling.
 *
 * <p>Each event obeys the same privacy rules as the status snapshot -- a death notice carries no
 * coordinates unless coordinate sharing is on, and nothing at all is emitted while monitoring is
 * off.
 */
public final class EventTracker {

    /** Ticks between checks. Twenty ticks is one second; five is responsive without being wasteful. */
    private static final int CHECK_INTERVAL_TICKS = 5;

    private final Consumer<Payloads.Event> sink;

    private int tickCounter;
    private String lastDimension;
    private boolean wasDead;
    private boolean wasLowHealth;
    private boolean lastHadWorld;

    public EventTracker(Consumer<Payloads.Event> sink) {
        this.sink = sink;
    }

    /** Called every client tick. Cheap: does real work only every {@value #CHECK_INTERVAL_TICKS} ticks. */
    public void tick(MinecraftClient client, ModConfig config, boolean monitoringEnabled) {
        if (++tickCounter < CHECK_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;

        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;

        // Track world presence even while monitoring is off, so switching it on mid-session does
        // not immediately fire a spurious "changed dimension".
        boolean hasWorld = world != null && player != null;
        if (!hasWorld) {
            if (lastHadWorld) {
                reset();
            }
            lastHadWorld = false;
            return;
        }
        lastHadWorld = true;

        String dimension = world.getRegistryKey().getValue().toString();
        boolean dead = player.isDead() || client.currentScreen instanceof DeathScreen;
        boolean lowHealth = player.getHealth() > 0 && player.getHealth() <= config.lowHealthThreshold;

        List<Payloads.Event> events = new ArrayList<>(2);

        if (lastDimension != null && !lastDimension.equals(dimension) && monitoringEnabled) {
            Payloads.Event event = base("dimension_changed");
            event.detail = Boolean.TRUE.equals(config.privacy.shareDimension)
                    ? "Moved from " + friendly(lastDimension) + " to " + friendly(dimension) + "."
                    : "Changed dimension.";
            events.add(event);
        }
        lastDimension = dimension;

        if (dead && !wasDead && monitoringEnabled) {
            Payloads.Event event = base("death");
            event.detail = deathDetail(player, config);
            events.add(event);
        } else if (!dead && wasDead && monitoringEnabled) {
            Payloads.Event event = base("respawn");
            event.detail = "Respawned.";
            events.add(event);
        }
        wasDead = dead;

        if (lowHealth && !wasLowHealth && monitoringEnabled) {
            Payloads.Event event = base("low_health");
            event.detail = Boolean.TRUE.equals(config.privacy.shareHealth)
                    ? String.format("Health dropped to %.1f.", player.getHealth())
                    : "Health is low.";
            events.add(event);
        }
        wasLowHealth = lowHealth;

        for (Payloads.Event event : events) {
            sink.accept(event);
        }
    }

    /** Emits a join event. Called from Fabric's connection callback. */
    public void onJoinedServer(MinecraftClient client, ModConfig config, boolean monitoringEnabled) {
        reset();
        if (!monitoringEnabled) {
            return;
        }
        Payloads.Event event = base("joined_server");
        if (Boolean.TRUE.equals(config.privacy.shareServerAddress)) {
            var server = client.getCurrentServerEntry();
            event.detail = server != null
                    ? "Joined " + server.address + "."
                    : (client.isInSingleplayer() ? "Opened a singleplayer world." : "Joined a world.");
        } else {
            event.detail = "Joined a world.";
        }
        sink.accept(event);
    }

    /** Emits a leave event. Called from Fabric's disconnect callback. */
    public void onLeftServer(boolean monitoringEnabled) {
        if (monitoringEnabled) {
            Payloads.Event event = base("left_server");
            event.detail = "Left the world.";
            sink.accept(event);
        }
        reset();
    }

    /** Forgets remembered state, so re-entering a world does not fire stale transitions. */
    public void reset() {
        lastDimension = null;
        wasDead = false;
        wasLowHealth = false;
    }

    private static Payloads.Event base(String kind) {
        Payloads.Event event = new Payloads.Event();
        event.kind = kind;
        event.timestamp = System.currentTimeMillis();
        return event;
    }

    private static String deathDetail(ClientPlayerEntity player, ModConfig config) {
        StringBuilder sb = new StringBuilder("Died");
        if (Boolean.TRUE.equals(config.privacy.shareDimension) && player.getWorld() != null) {
            sb.append(" in ").append(friendly(player.getWorld().getRegistryKey().getValue().toString()));
        }
        if (Boolean.TRUE.equals(config.privacy.shareCoordinates)) {
            sb.append(String.format(" at %.0f, %.0f, %.0f", player.getX(), player.getY(), player.getZ()));
        }
        return sb.append('.').toString();
    }

    private static String friendly(String dimensionId) {
        return switch (dimensionId) {
            case "minecraft:overworld" -> "the Overworld";
            case "minecraft:the_nether" -> "the Nether";
            case "minecraft:the_end" -> "the End";
            default -> dimensionId;
        };
    }
}
