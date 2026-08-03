package dev.tqcticals.mcmonitor.client.ui;

import dev.tqcticals.mcmonitor.client.config.ModConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.function.Supplier;

/**
 * The on-screen indicator.
 *
 * <p>This is a required, non-negotiable part of the design: whenever monitoring is active the
 * player can see it at a glance, without opening a menu. It renders on every HUD frame, including
 * while a GUI is open, and reports what is actually being collected -- if screenshots are on, it
 * says so.
 *
 * <p>The indicator can be moved, but it cannot be switched off while monitoring is enabled: the
 * config flag is ignored in that case. A monitoring tool that can hide itself is a surveillance
 * tool, which is exactly what this project is not.
 */
public final class MonitorHud {

    private static final int PADDING = 4;
    private static final int LINE_HEIGHT = 10;

    private static final int COLOR_ACTIVE = 0xFFFF5555;
    private static final int COLOR_CAMERA = 0xFFFFAA00;
    private static final int COLOR_IDLE = 0xFFAAAAAA;
    private static final int COLOR_BACKDROP = 0x90000000;

    private final Supplier<ModConfig> configSupplier;
    private final Supplier<Boolean> monitoringActive;
    private final Supplier<Boolean> connected;
    private final Supplier<Boolean> screenshotsActive;

    public MonitorHud(Supplier<ModConfig> configSupplier,
                      Supplier<Boolean> monitoringActive,
                      Supplier<Boolean> connected,
                      Supplier<Boolean> screenshotsActive) {
        this.configSupplier = configSupplier;
        this.monitoringActive = monitoringActive;
        this.connected = connected;
        this.screenshotsActive = screenshotsActive;
    }

    /** Registered against Fabric's HUD render callback. */
    public void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.textRenderer == null) {
            return;
        }
        ModConfig config = configSupplier.get();
        boolean active = Boolean.TRUE.equals(monitoringActive.get());

        // The indicator is suppressible only while monitoring is off.
        if (!active && !config.showHudIndicator) {
            return;
        }
        if (!active && !Boolean.TRUE.equals(connected.get())) {
            return;
        }

        String primary;
        int color;
        if (active) {
            primary = Boolean.TRUE.equals(screenshotsActive.get())
                    ? "● MONITORED  📷"
                    : "● MONITORED";
            color = Boolean.TRUE.equals(screenshotsActive.get()) ? COLOR_CAMERA : COLOR_ACTIVE;
        } else {
            primary = "○ monitor idle";
            color = COLOR_IDLE;
        }

        String secondary = Boolean.TRUE.equals(connected.get())
                ? "linked to Discord" : "not connected";

        int screenWidth = context.getScaledWindowWidth();
        int screenHeight = context.getScaledWindowHeight();
        int textWidth = Math.max(client.textRenderer.getWidth(primary),
                client.textRenderer.getWidth(secondary));
        int boxWidth = textWidth + PADDING * 2;
        int boxHeight = LINE_HEIGHT * 2 + PADDING * 2 - 2;

        int x;
        int y;
        switch (config.hudPosition) {
            case "TOP_LEFT" -> {
                x = PADDING;
                y = PADDING;
            }
            case "BOTTOM_LEFT" -> {
                x = PADDING;
                y = screenHeight - boxHeight - PADDING;
            }
            case "BOTTOM_RIGHT" -> {
                x = screenWidth - boxWidth - PADDING;
                y = screenHeight - boxHeight - PADDING;
            }
            default -> {
                x = screenWidth - boxWidth - PADDING;
                y = PADDING;
            }
        }

        context.fill(x, y, x + boxWidth, y + boxHeight, COLOR_BACKDROP);
        context.drawTextWithShadow(client.textRenderer, Text.literal(primary),
                x + PADDING, y + PADDING, color);
        context.drawTextWithShadow(client.textRenderer, Text.literal(secondary),
                x + PADDING, y + PADDING + LINE_HEIGHT, 0xFFCCCCCC);
    }
}
