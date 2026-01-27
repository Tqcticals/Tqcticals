package com.example.harvesterhoe.mining;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.*;

public class RegeneratingOreManager {
    private final Set<RegeneratingOre> activeOres = new HashSet<>();
    private final JavaPlugin plugin;

    public RegeneratingOreManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void addOre(RegeneratingOre ore) {
        activeOres.add(ore);
    }

    public void removeOre(RegeneratingOre ore) {
        activeOres.remove(ore);
    }

    public Set<RegeneratingOre> getActiveOres() {
        return activeOres;
    }

    public void saveOres() {
        File file = new File(plugin.getDataFolder(), "regenerating_ores.yml");
        YamlConfiguration config = new YamlConfiguration();
        int i = 0;
        for (RegeneratingOre ore : activeOres) {
            String path = "ores." + i++;
            config.set(path + ".world", ore.getLocation().getWorld().getName());
            config.set(path + ".x", ore.getLocation().getBlockX());
            config.set(path + ".y", ore.getLocation().getBlockY());
            config.set(path + ".z", ore.getLocation().getBlockZ());
            config.set(path + ".type", ore.getOreType().name());
            config.set(path + ".respawnTime", ore.getRespawnTime());
        }
        try { config.save(file); } catch (Exception ex) { ex.printStackTrace(); }
    }

    public void loadOres() {
        File file = new File(plugin.getDataFolder(), "regenerating_ores.yml");
        if (!file.exists()) return;
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        if (config.contains("ores")) {
            for (String key : config.getConfigurationSection("ores").getKeys(false)) {
                String worldName = config.getString("ores." + key + ".world");
                int x = config.getInt("ores." + key + ".x");
                int y = config.getInt("ores." + key + ".y");
                int z = config.getInt("ores." + key + ".z");
                String type = config.getString("ores." + key + ".type");
                long respawnTime = config.getLong("ores." + key + ".respawnTime");

                World world = Bukkit.getWorld(worldName);
                if (world == null) continue;
                Location loc = new Location(world, x, y, z);

                if (System.currentTimeMillis() >= respawnTime) {
                    // Restore immediately
                    world.getBlockAt(loc).setType(Material.valueOf(type));
                } else {
                    // Set to bedrock (in case it isn't), then schedule restore
                    world.getBlockAt(loc).setType(Material.BEDROCK);
                    long delay = respawnTime - System.currentTimeMillis();
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        world.getBlockAt(loc).setType(Material.valueOf(type));
                    }, delay / 50L);
                    // Optionally, add to activeOres for tracking (not required if only loading once)
                }
            }
        }
        file.delete();
    }
}
