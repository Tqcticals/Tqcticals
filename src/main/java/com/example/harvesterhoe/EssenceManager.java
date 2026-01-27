package com.example.harvesterhoe;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;
import java.util.*;

public class EssenceManager {

    private static final Map<UUID, Double> balances = new HashMap<>();
    private static final DecimalFormat FORMAT = new DecimalFormat("#,##0.##");

    private static File dataFile;
    private static JavaPlugin plugin;

    public static void setup(JavaPlugin pl) {
        plugin = pl;
        if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
        dataFile = new File(plugin.getDataFolder(), "essence.yml");
        load();
    }
    public static String formatAbbreviated(double value) {
        if (value < 1_000) return FORMAT.format(value);
        String[] suffixes = {"", "K", "M", "B", "T", "Q"};
        int i = 0;
        while (value >= 1000 && i < suffixes.length - 1) {
            value /= 1000.0;
            i++;
        }
        return String.format("%.2f%s", value, suffixes[i]).replace(".00", "");
    }

    public static void saveBalances() {
        YamlConfiguration cfg = new YamlConfiguration();
        balances.forEach((u, v) -> cfg.set(u.toString(), v));
        try { cfg.save(dataFile); } catch (IOException e) { e.printStackTrace(); }
    }

    private static void load() {
        if (!dataFile.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(dataFile);
        for (String k : cfg.getKeys(false)) {
            balances.put(UUID.fromString(k), cfg.getDouble(k));
        }
    }
    public static boolean takeEssence(Player p, double amount) {
        UUID uuid = p.getUniqueId();
        double current = getEssence(p);

        if (current < amount) return false;

        balances.put(uuid, current - amount);
        saveBalances(); // 🔴 IMPORTANT: persist to essence.yml
        return true;
    }

    public static void resetAllBalances() {
        balances.clear();

        File file = new File(plugin.getDataFolder(), "essence.yml");
        if (file.exists()) file.delete();
    }
    public static double getEssence(Player p) {
        return balances.getOrDefault(p.getUniqueId(), 0.0);
    }

    public static void addEssence(Player p, double amt) {
        balances.put(p.getUniqueId(), getEssence(p) + amt);
    }

    public static Map<UUID, Double> getAllBalances() {
        return new HashMap<>(balances);
    }
    public static void setEssence(Player player, double amount) {
        balances.put(player.getUniqueId(), Math.max(0, amount));
    }


    public static String format(double v) {
        return FORMAT.format(v);
    }

    public static String getFormattedEssence(Player p) {
        return FORMAT.format(getEssence(p));
    }
}
