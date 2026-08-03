package dev.tqcticals.mcmonitor.bot.notify;

import dev.tqcticals.mcmonitor.bot.BotConfig;

/**
 * The closed set of automatic status updates, and the config flag that gates each one.
 *
 * <p>Keeping the mapping here (rather than as scattered {@code if (config.notifications.x)} checks)
 * means adding an event type is one enum constant and one config field, and it is impossible to
 * publish an event that has no off-switch.
 */
public enum NotifyEvent {

    CLIENT_CONNECTED("client_connected", "Client connected", true),
    CLIENT_DISCONNECTED("client_disconnected", "Client disconnected", true),
    JOINED_SERVER("joined_server", "Joined a server", true),
    LEFT_SERVER("left_server", "Left the server", true),
    DIMENSION_CHANGED("dimension_changed", "Changed dimension", true),
    DEATH("death", "Died", true),
    RESPAWN("respawn", "Respawned", true),
    LOW_HEALTH("low_health", "Low health", true),
    SCREENSHOT_INTERVAL("screenshot_interval", "Screenshot", true),
    IMPORTANT_CHAT("important_chat", "Important chat", true),
    MONITORING_CHANGED("monitoring_changed", "Monitoring state changed", false);

    private final String wireName;
    private final String title;
    private final boolean configurable;

    NotifyEvent(String wireName, String title, boolean configurable) {
        this.wireName = wireName;
        this.title = title;
        this.configurable = configurable;
    }

    public String wireName() {
        return wireName;
    }

    public String title() {
        return title;
    }

    /** Looks up an event by the name the mod put on the wire. */
    public static NotifyEvent fromWire(String name) {
        if (name == null) {
            return null;
        }
        for (NotifyEvent e : values()) {
            if (e.wireName.equals(name)) {
                return e;
            }
        }
        return null;
    }

    /** Whether this event is currently allowed to be posted. */
    public boolean isEnabled(BotConfig config) {
        if (!configurable) {
            return true;
        }
        BotConfig.Notifications n = config.notifications;
        return switch (this) {
            case CLIENT_CONNECTED -> n.clientConnected;
            case CLIENT_DISCONNECTED -> n.clientDisconnected;
            case JOINED_SERVER -> n.joinedServer;
            case LEFT_SERVER -> n.leftServer;
            case DIMENSION_CHANGED -> n.dimensionChanged;
            case DEATH -> n.death;
            case RESPAWN -> n.respawn;
            case LOW_HEALTH -> n.lowHealth;
            case SCREENSHOT_INTERVAL -> n.screenshotInterval;
            case IMPORTANT_CHAT -> n.importantChat;
            case MONITORING_CHANGED -> true;
        };
    }
}
