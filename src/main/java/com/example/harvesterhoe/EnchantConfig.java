package com.example.harvesterhoe;

import org.bukkit.Sound;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;

public class EnchantConfig {

    public static String getDisplay(HarvesterHoe plugin, String key) {
        return plugin.getConfig().getString("enchants." + key + ".display", key);
    }

    public static int getMaxLevel(HarvesterHoe plugin, String key) {
        return plugin.getConfig().getInt("enchants." + key + ".max-level", 1);
    }

    public static int getCost(HarvesterHoe plugin, String key, int level) {
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("enchants." + key + ".cost");
        if (sec == null) return 0;
        int base = sec.getInt("base", 0);
        int per = sec.getInt("per-level", 0);
        return base + (per * level);
    }

    // proc settings
    public static boolean procEnabled(HarvesterHoe plugin, String key) {
        return plugin.getConfig().getBoolean("enchants." + key + ".proc.enabled", false);
    }

    public static double getBaseChance(HarvesterHoe plugin, String key) {
        return plugin.getConfig().getDouble("enchants." + key + ".proc.base-chance", 0);
    }

    public static double getPerLevelChance(HarvesterHoe plugin, String key) {
        return plugin.getConfig().getDouble("enchants." + key + ".proc.per-level-chance", 0);
    }

    public static double getMaxChance(HarvesterHoe plugin, String key) {
        return plugin.getConfig().getDouble("enchants." + key + ".proc.max-chance", 1);
    }

    public static String getMessage(HarvesterHoe plugin, String key) {
        return plugin.getConfig().getString("enchants." + key + ".message", "");
    }

    public static Sound getSound(HarvesterHoe plugin, String key) {
        return Sound.valueOf(plugin.getConfig().getString("enchants." + key + ".sound", "ENTITY_EXPERIENCE_ORB_PICKUP"));
    }

    public static Particle getParticle(HarvesterHoe plugin, String key) {
        return Particle.valueOf(plugin.getConfig().getString("enchants." + key + ".particles", "HAPPY_VILLAGER"));
    }
}
