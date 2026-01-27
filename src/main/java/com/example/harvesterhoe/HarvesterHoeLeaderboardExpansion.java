package com.example.harvesterhoe;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

public class HarvesterHoeLeaderboardExpansion extends PlaceholderExpansion {

    private final HarvesterHoe plugin;
    private final Map<StatType, List<PlayerStat>> leaderboardCache = new EnumMap<>(StatType.class);
    private final AtomicLong lastUpdate = new AtomicLong(0);
    private static final long CACHE_TIME_MS = 30_000; // 30 seconds

    public HarvesterHoeLeaderboardExpansion(HarvesterHoe plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "harvesterhoetop"; // use this in your placeholders!
    }

    @Override
    public String getAuthor() {
        return "MC Plugin Pro";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public String onPlaceholderRequest(Player p, String identifier) {
        if (identifier.startsWith("top_rebirth_")) {
            return getTopPlaceholder(identifier, StatType.REBIRTH);
        }
        if (identifier.startsWith("top_level_")) {
            return getTopPlaceholder(identifier, StatType.LEVEL);
        }
        if (identifier.startsWith("top_essence_")) {
            return getTopPlaceholder(identifier, StatType.ESSENCE);
        }
        return null;
    }

    // Helper for top placeholders with nice formatting!
    private String getTopPlaceholder(String identifier, StatType type) {
        try {
            String[] split = identifier.split("_");
            int pos = Integer.parseInt(split[2]);
            boolean getValue = identifier.endsWith("_value");

            List<PlayerStat> leaderboard = getCachedLeaderboard(type);
            if (leaderboard.size() < pos) return "-";
            PlayerStat entry = leaderboard.get(pos - 1);
            return getValue ? formatNumber(entry.value) : entry.name;
        } catch (Exception e) {
            return "-";
        }
    }

    private List<PlayerStat> getCachedLeaderboard(StatType type) {
        long now = System.currentTimeMillis();
        if (now - lastUpdate.get() > CACHE_TIME_MS || !leaderboardCache.containsKey(type)) {
            leaderboardCache.put(type, computeLeaderboard(type));
            lastUpdate.set(now);
        }
        return leaderboardCache.getOrDefault(type, Collections.emptyList());
    }

    private enum StatType { REBIRTH, LEVEL, ESSENCE }

    private static class PlayerStat {
        String name;
        double value;
        PlayerStat(String name, double value) {
            this.name = name;
            this.value = value;
        }
    }

    // Reads from your data.yml for leaderboard
    private List<PlayerStat> computeLeaderboard(StatType type) {
        Map<String, Double> map = new HashMap<>();
        FileConfiguration data = getDataConfig();
        if (data == null) return Collections.emptyList();
        if (!data.isConfigurationSection("players")) return Collections.emptyList();

        for (String uuid : data.getConfigurationSection("players").getKeys(false)) {
            String name = data.getString("players." + uuid + ".name", uuid); // fallback to uuid
            double value;
            switch (type) {
                case REBIRTH:
                    value = data.getInt("players." + uuid + ".rebirth", 0);
                    break;
                case LEVEL:
                    value = data.getInt("players." + uuid + ".level", 0);
                    break;
                case ESSENCE:
                    value = data.getDouble("players." + uuid + ".essence", 0D);
                    break;
                default:
                    value = 0;
            }
            map.put(name, value);
        }
        return map.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(10)
                .map(e -> new PlayerStat(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    // Grabs data.yml
    private FileConfiguration getDataConfig() {
        File file = new File(plugin.getDataFolder(), "data.yml");
        if (!file.exists()) return null;
        return YamlConfiguration.loadConfiguration(file);
    }

    // Format numbers: 2.1k, 1.5M, 800
    private String formatNumber(double num) {
        if (num >= 1_000_000_000) return String.format("%.2fB", num / 1_000_000_000);
        if (num >= 1_000_000)    return String.format("%.2fM", num / 1_000_000);
        if (num >= 1_000)        return String.format("%.1fk", num / 1_000);
        return String.format("%,.0f", num);
    }
}
