package com.example.harvesterhoe.essencegen;

import com.example.harvesterhoe.HarvesterHoe;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.ChatColor;

import java.util.Arrays;

public class EssenceGeneratorItem {

    private static final NamespacedKey KEY =
            new NamespacedKey(HarvesterHoe.getInstance(), "essence_generator");

    public static ItemStack create(int level) {
        ItemStack item = new ItemStack(Material.BEACON);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + "Essence Generator");
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Generates essence every " + ChatColor.GOLD + "30 seconds",
                ChatColor.GRAY + "Level: " + ChatColor.LIGHT_PURPLE + level,
                " ",
                ChatColor.DARK_GRAY + "Place to activate",
                ChatColor.YELLOW + "Right-click to upgrade",
                ChatColor.RED + "Left-click to break & get item back"
        ));

        meta.getPersistentDataContainer().set(KEY, PersistentDataType.INTEGER, level);
        item.setItemMeta(meta);
        return item;
    }

    public static boolean isGenerator(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer()
                .has(KEY, PersistentDataType.INTEGER);
    }

    public static int getLevel(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 1;
        return item.getItemMeta().getPersistentDataContainer()
                .getOrDefault(KEY, PersistentDataType.INTEGER, 1);
    }
}
