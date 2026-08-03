package dev.tqcticals.mcmonitor.client.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Writes the mod's messages into the in-game chat.
 *
 * <p>Everything the mod does that affects what leaves the machine is announced here: connecting,
 * pairing, monitoring being switched on or off from Discord, a screenshot being taken, a privacy
 * setting changing. That is the counterpart to the HUD indicator -- the indicator shows the current
 * state, these messages show every transition.
 *
 * <p>All of these are client-side chat lines. Nothing is ever sent to the Minecraft server, and the
 * mod never sends a chat message on the player's behalf.
 */
public final class Notifier {

    private static final Logger LOG = LoggerFactory.getLogger("mcmonitor");

    private static final String PREFIX = "[Monitor] ";

    private Notifier() {
    }

    /** Neutral informational line. */
    public static void info(String message) {
        send(message, Formatting.GRAY);
        LOG.info("{}", message);
    }

    /** Something happened that the user should notice. */
    public static void important(String message) {
        send(message, Formatting.YELLOW);
        LOG.info("{}", message);
    }

    /** Monitoring became active -- rendered prominently. */
    public static void monitoringOn(String message) {
        send(message, Formatting.RED);
        LOG.info("{}", message);
    }

    /** Monitoring became inactive. */
    public static void monitoringOff(String message) {
        send(message, Formatting.GREEN);
        LOG.info("{}", message);
    }

    /** A problem the user has to act on. */
    public static void error(String message) {
        send(message, Formatting.RED);
        LOG.error("{}", message);
    }

    private static void send(String message, Formatting formatting) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return;
        }
        // Chat can only be touched on the client thread.
        client.execute(() -> {
            if (client.player == null || client.inGameHud == null) {
                return;
            }
            client.inGameHud.getChatHud().addMessage(
                    Text.literal(PREFIX).formatted(Formatting.DARK_AQUA)
                            .append(Text.literal(message).formatted(formatting)));
        });
    }
}
