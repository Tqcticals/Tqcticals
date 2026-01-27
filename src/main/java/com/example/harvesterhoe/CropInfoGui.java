package com.example.harvesterhoe;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class CropInfoGui {
    public static final String TITLE = ChatColor.GREEN + "Crop Info";
    public static boolean isCropInfoTitle(String title) {
        return title != null && title.equals(TITLE);
    }

    public static void open(Player player) {
        ConfigurationSection crops = HarvesterHoe.getInstance().getConfig().getConfigurationSection("crop-drops");
        if (crops == null) {
            player.sendMessage(ChatColor.RED + "No crop data found.");
            return;
        }
        int size = ((crops.getKeys(false).size() - 1) / 9 + 1) * 9;
        Inventory inv = Bukkit.createInventory(null, size, TITLE);

        int i = 0;
        for (String crop : crops.getKeys(false)) {
            ConfigurationSection sec = crops.getConfigurationSection(crop);
            if (sec == null) continue;
            Material mat = Material.matchMaterial(crop.toUpperCase());
            if (mat == null) mat = Material.BARRIER;

            ItemStack item = new ItemStack(mat);
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName(ChatColor.YELLOW + capitalize(crop));

            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Min/Max: " + ChatColor.AQUA + sec.getInt("min") + ChatColor.GRAY + " / " + ChatColor.AQUA + sec.getInt("max"));
            lore.add(ChatColor.LIGHT_PURPLE + "Essence: " + ChatColor.AQUA + sec.getDouble("essence"));
            lore.add(ChatColor.GOLD + "Money: " + ChatColor.AQUA + sec.getDouble("money"));
            lore.add(ChatColor.GREEN + "XP: " + ChatColor.AQUA + sec.getDouble("xp"));
            lore.add(ChatColor.BLUE + "Min Prestige: " + ChatColor.AQUA + sec.getInt("min-prestige"));
            meta.setLore(lore);
            item.setItemMeta(meta);

            inv.setItem(i++, item);
        }
        player.sendMessage("[DEBUG] CropInfoGui items: " + i);

        player.openInventory(inv);
    }

    private static String capitalize(String str) {
        String[] arr = str.split("_");
        StringBuilder sb = new StringBuilder();
        for (String s : arr) {
            sb.append(Character.toUpperCase(s.charAt(0)));
            sb.append(s.substring(1).toLowerCase());
            sb.append(" ");
        }
        return sb.toString().trim();
    }
}
