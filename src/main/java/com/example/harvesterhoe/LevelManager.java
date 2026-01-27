package com.example.harvesterhoe;

import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public class LevelManager {

    private static NamespacedKey LEVEL_KEY;
    private static NamespacedKey XP_KEY;
    private static NamespacedKey REBIRTH_KEY;

    public static void init(JavaPlugin plugin) {
        LEVEL_KEY = new NamespacedKey(plugin, "farming_level");
        XP_KEY = new NamespacedKey(plugin, "farming_xp");
        REBIRTH_KEY = new NamespacedKey(plugin, "farming_rebirth");
    }

    public static int getLevel(ItemStack hoe) {
        return hoe.getItemMeta().getPersistentDataContainer()
                .getOrDefault(LEVEL_KEY, PersistentDataType.INTEGER, 1);
    }

    public static double getXP(ItemStack hoe) {
        return hoe.getItemMeta().getPersistentDataContainer()
                .getOrDefault(XP_KEY, PersistentDataType.DOUBLE, 0D);
    }

    public static int getRebirth(ItemStack hoe) {
        return hoe.getItemMeta().getPersistentDataContainer()
                .getOrDefault(REBIRTH_KEY, PersistentDataType.INTEGER, 0);
    }

    public static double getXPNeeded(int level) {
        return 100 + (level * 75);
    }

    public static void addXP(ItemStack hoe, double xp) {
        double current = getXP(hoe) + xp;
        int level = getLevel(hoe);
        double needed = getXPNeeded(level);

        while (current >= needed) {
            current -= needed;
            level++;
            needed = getXPNeeded(level);
        }

        hoe.getItemMeta().getPersistentDataContainer().set(LEVEL_KEY, PersistentDataType.INTEGER, level);
        hoe.getItemMeta().getPersistentDataContainer().set(XP_KEY, PersistentDataType.DOUBLE, current);
    }

    public static void rebirth(ItemStack hoe) {
        int rebirth = getRebirth(hoe) + 1;
        hoe.getItemMeta().getPersistentDataContainer().set(REBIRTH_KEY, PersistentDataType.INTEGER, rebirth);
        hoe.getItemMeta().getPersistentDataContainer().set(LEVEL_KEY, PersistentDataType.INTEGER, 1);
        hoe.getItemMeta().getPersistentDataContainer().set(XP_KEY, PersistentDataType.DOUBLE, 0D);
    }
}
