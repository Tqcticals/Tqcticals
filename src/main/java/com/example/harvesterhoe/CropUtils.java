
package com.example.harvesterhoe;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public class CropUtils {

    public static boolean isReGrowableCrop(Material type) {
        return type == Material.WHEAT ||
               type == Material.CARROTS ||
               type == Material.POTATOES ||
               type == Material.BEETROOTS;
    }

    public static void scheduleRegrow(JavaPlugin plugin, Block block, int delaySeconds) {
        Material type = block.getType();
        if (!isReGrowableCrop(type)) return;

        new BukkitRunnable() {
            @Override
            public void run() {
                block.setType(type, false);
                if (block.getBlockData() instanceof Ageable ageable) {
                    ageable.setAge(ageable.getMaximumAge());
                    block.setBlockData(ageable, false);
                }
                block.getWorld().spawnParticle(
                        Particle.HAPPY_VILLAGER,
                        block.getLocation().add(0.5, 1, 0.5),
                        16, 0.2, 0.4, 0.2, 0.08
                );
            }
        }.runTaskLater(plugin, delaySeconds * 20L);
    }

    public static int getRandomDropAmount(FileConfiguration config, String cropKey) {
        String path = "settings.crop-drops." + cropKey.toLowerCase(Locale.ROOT);
        int min = config.getInt(path + ".min", 1);
        int max = config.getInt(path + ".max", 1);
        if (max < min) max = min;
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }
}
