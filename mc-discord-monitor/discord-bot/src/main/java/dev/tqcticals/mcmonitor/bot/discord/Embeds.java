package dev.tqcticals.mcmonitor.bot.discord;

import dev.tqcticals.mcmonitor.bot.protocol.Payloads;
import dev.tqcticals.mcmonitor.bot.state.ClientStateCache;
import dev.tqcticals.mcmonitor.bot.util.DiscordText;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;

import java.awt.Color;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns protocol payloads into Discord embeds.
 *
 * <p>All rendering funnels through here so that two rules hold everywhere without having to
 * remember them at each call site:
 * <ul>
 *   <li>a {@code null} field means "the client's privacy settings suppressed this" and is printed
 *       as <em>hidden</em> -- never as 0, "unknown", or an empty string that reads like real data;</li>
 *   <li>every string that originated in the game is passed through
 *       {@link DiscordText#sanitize(String, int)} before it lands in an embed.</li>
 * </ul>
 */
public final class Embeds {

    private Embeds() {
    }

    public static final Color OK = new Color(0x43B581);
    public static final Color INFO = new Color(0x5865F2);
    public static final Color WARN = new Color(0xFAA61A);
    public static final Color DANGER = new Color(0xED4245);
    public static final Color NEUTRAL = new Color(0x99AAB5);

    public static MessageEmbed simple(String title, String description, Color color) {
        return new EmbedBuilder()
                .setTitle(DiscordText.truncate(title, 240))
                .setDescription(DiscordText.truncate(description, DiscordText.EMBED_DESCRIPTION_LIMIT))
                .setColor(color)
                .setTimestamp(Instant.now())
                .build();
    }

    public static MessageEmbed error(String message) {
        return simple("Error", message, DANGER);
    }

    /** The full {@code /clientstatus} card. */
    public static MessageEmbed status(Payloads.Status status, String clientLabel, long ageMs, boolean online) {
        EmbedBuilder b = new EmbedBuilder()
                .setTitle("Minecraft client status")
                .setColor(online ? OK : NEUTRAL)
                .setTimestamp(Instant.now());

        if (status == null) {
            b.setDescription("No status has been received from this client yet.");
            return b.build();
        }

        String connection = online ? "🟢 Online" : "⚪ Offline";
        if (!online && ageMs >= 0) {
            connection += " (last update " + DiscordText.duration(ageMs) + " ago)";
        }
        b.setDescription(connection + "  •  client " + inlineCode(clientLabel, 64));

        b.addField("Player", DiscordText.orHidden(status.username), true);

        String server;
        if (status.serverAddress != null) {
            server = inlineCode(status.serverAddress, 120);
        } else if (Boolean.TRUE.equals(status.singleplayer)) {
            server = "Singleplayer";
        } else {
            server = DiscordText.hidden();
        }
        b.addField("Server", server, true);
        b.addField("Dimension", formatDimension(status.dimension), true);

        if (status.x != null && status.y != null && status.z != null) {
            b.addField("Coordinates",
                    String.format("`%.1f, %.1f, %.1f`", status.x, status.y, status.z), true);
        } else {
            b.addField("Coordinates", DiscordText.hidden(), true);
        }

        if (status.health != null) {
            float max = status.maxHealth == null ? 20f : status.maxHealth;
            b.addField("Health", String.format("%.1f / %.1f ❤", status.health, max), true);
        } else {
            b.addField("Health", DiscordText.hidden(), true);
        }

        b.addField("Hunger", status.food == null ? DiscordText.hidden() : status.food + " / 20 🍗", true);
        b.addField("Armor", status.armor == null ? DiscordText.hidden() : status.armor + " / 20 🛡", true);
        b.addField("XP level", status.experienceLevel == null
                ? DiscordText.hidden() : String.valueOf(status.experienceLevel), true);
        b.addField("Held item", DiscordText.orHidden(status.heldItem), true);

        String screen = status.screenCategory == null
                ? DiscordText.hidden()
                : DiscordText.sanitize(status.screenCategory, 64)
                + (status.screenDetail == null ? "" : " (" + DiscordText.sanitize(status.screenDetail, 64) + ")");
        b.addField("Current screen", screen, true);

        b.addField("Session uptime", status.sessionUptimeMs == null
                ? DiscordText.hidden() : DiscordText.duration(status.sessionUptimeMs), true);

        String performance;
        if (status.pingMs == null && status.fps == null) {
            performance = DiscordText.hidden();
        } else {
            performance = (status.pingMs == null ? "? " : status.pingMs + " ms")
                    + "  •  " + (status.fps == null ? "? fps" : status.fps + " fps");
        }
        b.addField("Ping / FPS", performance, true);

        StringBuilder footer = new StringBuilder();
        footer.append("Monitoring ").append(Boolean.TRUE.equals(status.monitoringEnabled) ? "on" : "off");
        footer.append(" • Screenshots ").append(Boolean.TRUE.equals(status.screenshotsEnabled)
                ? ("every " + (status.screenshotIntervalSeconds == null ? "?" : status.screenshotIntervalSeconds) + "s")
                : "off");
        if (status.modVersion != null) {
            footer.append(" • mod ").append(DiscordText.sanitize(status.modVersion, 24));
        }
        if (status.minecraftVersion != null) {
            footer.append(" • MC ").append(DiscordText.sanitize(status.minecraftVersion, 24));
        }
        b.setFooter(DiscordText.truncate(footer.toString(), 2000));
        return b.build();
    }

    /** {@code /location}. */
    public static MessageEmbed location(Payloads.Status status) {
        EmbedBuilder b = new EmbedBuilder().setTitle("Location").setColor(INFO).setTimestamp(Instant.now());
        if (status == null) {
            return b.setDescription("No status has been received from this client yet.").build();
        }
        boolean anything = false;
        if (status.serverAddress != null || Boolean.TRUE.equals(status.singleplayer)) {
            b.addField("World / server", status.serverAddress != null
                    ? inlineCode(status.serverAddress, 120)
                    : "Singleplayer", false);
            anything = true;
        }
        if (status.dimension != null) {
            b.addField("Dimension", formatDimension(status.dimension), true);
            anything = true;
        }
        if (status.x != null && status.y != null && status.z != null) {
            b.addField("Coordinates", String.format("`X %.1f  Y %.1f  Z %.1f`", status.x, status.y, status.z), true);
            anything = true;
        }
        if (!anything) {
            b.setDescription("Location sharing is disabled. Enable it with "
                    + "`/privacy set key:shareCoordinates value:true` (and `shareDimension`).");
            b.setColor(WARN);
        }
        return b.build();
    }

    /** {@code /serverinfo}. */
    public static MessageEmbed serverInfo(Payloads.ServerInfo info) {
        EmbedBuilder b = new EmbedBuilder().setTitle("Minecraft server").setTimestamp(Instant.now());
        if (info == null) {
            return b.setColor(NEUTRAL).setDescription("No server information available.").build();
        }
        boolean connected = Boolean.TRUE.equals(info.connected);
        b.setColor(connected ? OK : NEUTRAL);
        b.addField("Status", connected ? "🟢 Connected" : "⚪ Not connected to a server", false);
        if (Boolean.TRUE.equals(info.singleplayer)) {
            b.addField("Address", "Singleplayer world", true);
        } else {
            b.addField("Address", info.address == null
                    ? DiscordText.hidden() : inlineCode(info.address, 120), true);
        }
        if (info.name != null) {
            b.addField("Name", DiscordText.sanitize(info.name, 120), true);
        }
        b.addField("Ping", info.pingMs == null ? DiscordText.hidden() : info.pingMs + " ms", true);
        if (info.connectedSinceMs != null && info.connectedSinceMs > 0) {
            b.addField("Connected for",
                    DiscordText.duration(System.currentTimeMillis() - info.connectedSinceMs), true);
        }
        if (info.minecraftVersion != null) {
            b.setFooter("Minecraft " + DiscordText.sanitize(info.minecraftVersion, 24));
        }
        return b.build();
    }

    /**
     * {@code /inventory}. Grouped by section and rendered inside a code block, so item names -- which
     * can be renamed by players to arbitrary text -- cannot inject formatting.
     */
    public static MessageEmbed inventory(Payloads.Inventory inventory) {
        EmbedBuilder b = new EmbedBuilder().setTitle("Inventory").setColor(INFO).setTimestamp(Instant.now());
        if (inventory == null) {
            return b.setColor(NEUTRAL).setDescription("No inventory data. "
                    + "It may be disabled via `/privacy set key:shareInventory value:false`.").build();
        }

        Map<String, StringBuilder> sections = new LinkedHashMap<>();
        sections.put("hotbar", new StringBuilder());
        sections.put("main", new StringBuilder());
        sections.put("armor", new StringBuilder());
        sections.put("offhand", new StringBuilder());

        for (Payloads.ItemEntry item : inventory.items) {
            if (item == null || item.name == null) {
                continue;
            }
            StringBuilder target = sections.get(item.section == null ? "main" : item.section);
            if (target == null) {
                target = sections.get("main");
            }
            String line = String.format("[%2d] %-28s x%-3d%s%s%n",
                    item.slot,
                    DiscordText.truncate(DiscordText.sanitizeForCodeBlock(item.name, 28), 28),
                    item.count,
                    durability(item),
                    Boolean.TRUE.equals(item.enchanted) ? " *" : "");
            if (target.length() + line.length() < DiscordText.EMBED_FIELD_LIMIT - 20) {
                target.append(line);
            }
        }

        boolean any = false;
        for (Map.Entry<String, StringBuilder> entry : sections.entrySet()) {
            if (entry.getValue().length() > 0) {
                b.addField(capitalise(entry.getKey()), "```\n" + entry.getValue() + "```", false);
                any = true;
            }
        }
        if (!any) {
            b.setDescription("Inventory is empty.");
        }
        if (inventory.emptySlots != null) {
            b.setFooter(inventory.emptySlots + " empty slot(s)"
                    + (inventory.selectedItem == null ? ""
                    : " • holding " + DiscordText.sanitize(inventory.selectedItem, 64)));
        }
        return b.build();
    }

    private static String durability(Payloads.ItemEntry item) {
        if (item.damage == null || item.maxDamage == null || item.maxDamage <= 0) {
            return "";
        }
        int remaining = item.maxDamage - item.damage;
        int percent = (int) Math.round(100.0 * remaining / item.maxDamage);
        return "  " + percent + "%";
    }

    /** {@code /chatlog}. */
    public static MessageEmbed chatLog(List<ClientStateCache.ChatLine> lines, boolean importantOnly) {
        EmbedBuilder b = new EmbedBuilder()
                .setTitle(importantOnly ? "Recent important chat" : "Recent chat")
                .setColor(INFO)
                .setTimestamp(Instant.now());
        if (lines.isEmpty()) {
            return b.setColor(NEUTRAL).setDescription("No chat has been captured yet.").build();
        }
        StringBuilder sb = new StringBuilder("```\n");
        for (ClientStateCache.ChatLine line : lines) {
            String time = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")
                    .withZone(java.time.ZoneId.systemDefault())
                    .format(Instant.ofEpochMilli(line.timestampMs()));
            String sender = line.sender() == null || line.sender().isBlank() ? "*" : line.sender();
            String rendered = String.format("%s %s%-16s %s%n",
                    time,
                    line.important() ? "!" : " ",
                    DiscordText.truncate(DiscordText.sanitizeForCodeBlock(sender, 16), 16),
                    DiscordText.sanitizeForCodeBlock(line.message(), 160));
            if (sb.length() + rendered.length() > DiscordText.EMBED_DESCRIPTION_LIMIT - 10) {
                break;
            }
            sb.append(rendered);
        }
        sb.append("```");
        return b.setDescription(sb.toString()).build();
    }

    /** Renders a dimension id as something readable. */
    public static String formatDimension(String dimension) {
        if (dimension == null) {
            return DiscordText.hidden();
        }
        return switch (dimension) {
            case "minecraft:overworld" -> "🌳 Overworld";
            case "minecraft:the_nether" -> "🔥 Nether";
            case "minecraft:the_end" -> "🌌 The End";
            default -> inlineCode(dimension, 64);
        };
    }

    /**
     * Wraps text in an inline code span. Markdown is not interpreted inside a code span, so the
     * text is only stripped of control characters and backticks -- escaping it would show literal
     * backslashes to the reader.
     */
    public static String inlineCode(String value, int maxLength) {
        String clean = DiscordText.sanitizeForCodeBlock(value, maxLength).replace("`", "'");
        return "`" + clean + "`";
    }

    private static String capitalise(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
