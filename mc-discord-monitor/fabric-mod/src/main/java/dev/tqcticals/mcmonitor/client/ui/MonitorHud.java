package dev.tqcticals.mcmonitor.client.ui;

import dev.tqcticals.mcmonitor.client.config.ModConfig;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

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
 *
 * <p><b>Version note.</b> Minecraft 26.x replaced the old immediate-mode HUD hook. Fabric API no
 * longer has {@code HudRenderCallback}; a HUD overlay is now a {@link HudElement} registered with
 * {@code HudElementRegistry}, and the draw surface is {@link GuiGraphicsExtractor} rather than the
 * old {@code DrawContext}/{@code GuiGraphics}.
 */
public final class MonitorHud implements HudElement {

    private static final int PADDING = 4;
    private static final int LINE_HEIGHT = 10;

    private static final int COLOR_ACTIVE = 0xFFFF5555;
    private static final int COLOR_CAMERA = 0xFFFFAA00;
    private static final int COLOR_IDLE = 0xFFAAAAAA;
    private static final int COLOR_SUBTEXT = 0xFFCCCCCC;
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

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.font == null) {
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
            boolean camera = Boolean.TRUE.equals(screenshotsActive.get());
            primary = camera ? "● MONITORED  📷" : "● MONITORED";
            color = camera ? COLOR_CAMERA : COLOR_ACTIVE;
        } else {
            primary = "○ monitor idle";
            color = COLOR_IDLE;
        }

        String secondary = Boolean.TRUE.equals(connected.get())
                ? "linked to Discord" : "not connected";

        int screenWidth = context.guiWidth();
        int screenHeight = context.guiHeight();
        int textWidth = Math.max(client.font.width(primary), client.font.width(secondary));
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
        context.text(client.font, Component.literal(primary), x + PADDING, y + PADDING, color);
        context.text(client.font, Component.literal(secondary),
                x + PADDING, y + PADDING + LINE_HEIGHT, COLOR_SUBTEXT);
    }
}
