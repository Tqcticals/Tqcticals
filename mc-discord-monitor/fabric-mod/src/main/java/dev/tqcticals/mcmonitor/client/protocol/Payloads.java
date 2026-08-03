package dev.tqcticals.mcmonitor.client.protocol;

import java.util.ArrayList;
import java.util.List;

/**
 * Typed views of the {@code data} objects carried by each message type.
 *
 * <p>Every field is nullable on purpose: the mod strips anything the user's privacy settings
 * disallow, so the bot must treat a missing field as "not shared" rather than "zero". Rendering
 * code checks for {@code null} and prints {@code hidden} instead of inventing a value.
 */
public final class Payloads {

    private Payloads() {
    }

    /** Full client snapshot. Sent periodically and on demand via {@code /clientstatus}. */
    public static final class Status {
        public Boolean online;
        public String username;
        public String serverAddress;
        public String serverName;
        public Boolean singleplayer;
        public String dimension;
        public Double x;
        public Double y;
        public Double z;
        public Float health;
        public Float maxHealth;
        public Integer food;
        public Integer armor;
        public Integer experienceLevel;
        public String heldItem;
        public String screenCategory;
        public String screenDetail;
        public Long sessionUptimeMs;
        public Integer pingMs;
        public Integer fps;
        public Boolean monitoringEnabled;
        public Boolean screenshotsEnabled;
        public Integer screenshotIntervalSeconds;
        public String modVersion;
        public String minecraftVersion;
    }

    /** One chat or system line as the client saw it. */
    public static final class Chat {
        public String sender;
        public String message;
        public String kind;      // "player" | "system" | "outgoing"
        public Long timestamp;
        public Boolean important; // mod-side filter already flagged this as noteworthy
    }

    /** A state transition worth announcing in Discord. */
    public static final class Event {
        public String kind;      // see NotifyEvent on the bot side
        public String detail;
        public Long timestamp;
    }

    /** A single inventory slot. */
    public static final class ItemEntry {
        public int slot;
        public String section;   // "hotbar" | "main" | "armor" | "offhand"
        public String name;
        public int count;
        public Integer damage;
        public Integer maxDamage;
        public Boolean enchanted;
    }

    /** Text-only inventory summary. No NBT, no item data blobs. */
    public static final class Inventory {
        public List<ItemEntry> items = new ArrayList<>();
        public Integer emptySlots;
        public String selectedItem;
    }

    /** Screenshot transport. Bytes are base64 in the JSON field {@code image}. */
    public static final class Screenshot {
        public String image;     // base64, no data: prefix
        public String format;    // "png" | "jpeg"
        public Integer width;
        public Integer height;
        public Integer bytes;
        public String reason;    // "interval" | "requested"
        public Long timestamp;
    }

    /** Connection info reported for {@code /serverinfo}. */
    public static final class ServerInfo {
        public String address;
        public String name;
        public Boolean singleplayer;
        public Boolean connected;
        public Integer pingMs;
        public Long connectedSinceMs;
        public String minecraftVersion;
    }

    /**
     * Per-field sharing switches. This exact object travels in both directions: the mod publishes
     * its current settings, and {@code /privacy set} pushes an updated copy back.
     *
     * <p>The mod is the enforcement point -- it never sends a field whose flag is false, so a
     * compromised or buggy bot cannot talk the client into over-sharing.
     */
    public static final class Privacy {
        public Boolean shareCoordinates;
        public Boolean shareDimension;
        public Boolean shareServerAddress;
        public Boolean shareUsername;
        public Boolean shareHealth;
        public Boolean shareInventory;
        public Boolean shareHeldItem;
        public Boolean shareScreenName;
        public Boolean shareScreenDetail;
        public Boolean sharePerformance;
        public Boolean shareChat;
        public Boolean shareOutgoingChat;
        public Boolean shareScreenshots;

        /** Everything on except outgoing chat, which is off until explicitly enabled. */
        public static Privacy defaults() {
            Privacy p = new Privacy();
            p.shareCoordinates = true;
            p.shareDimension = true;
            p.shareServerAddress = true;
            p.shareUsername = true;
            p.shareHealth = true;
            p.shareInventory = true;
            p.shareHeldItem = true;
            p.shareScreenName = true;
            p.shareScreenDetail = false;
            p.sharePerformance = true;
            p.shareChat = true;
            p.shareOutgoingChat = false;
            p.shareScreenshots = true;
            return p;
        }

        /** The keys accepted by {@code /privacy set}. Anything else is rejected as invalid input. */
        public static final String[] KEYS = {
                "shareCoordinates", "shareDimension", "shareServerAddress", "shareUsername",
                "shareHealth", "shareInventory", "shareHeldItem", "shareScreenName",
                "shareScreenDetail", "sharePerformance", "shareChat", "shareOutgoingChat",
                "shareScreenshots"
        };
    }
}
