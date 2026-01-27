package com.example.harvesterhoe;

import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public class EnchantUtil {

    public static int getEnchantLevel(ItemStack hoe, CustomEnchant enchant) {
        if (hoe == null || !hoe.hasItemMeta()) return 0;

        ItemMeta meta = hoe.getItemMeta();
        if (meta == null) return 0;

        NamespacedKey key = new NamespacedKey(
                HarvesterHoe.getInstance(),
                enchant.name().toLowerCase()
        );

        return meta.getPersistentDataContainer()
                .getOrDefault(key, PersistentDataType.INTEGER, 0);
    }

    public static void setEnchantLevel(ItemStack hoe, CustomEnchant enchant, int level) {
        if (hoe == null || !hoe.hasItemMeta()) return;

        ItemMeta meta = hoe.getItemMeta();
        if (meta == null) return;

        NamespacedKey key = new NamespacedKey(
                HarvesterHoe.getInstance(),
                enchant.name().toLowerCase()
        );

        meta.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, level);
        hoe.setItemMeta(meta);

        // 🚫 Do NOT call updateLore here anymore!
        // updateLore(hoe);
    }

    /**
     * @deprecated Do NOT use this anymore!
     * Use HoeManager.updateLore() for all lore updates.
     */
    @Deprecated
    public static void updateLore(ItemStack hoe) {
        if (hoe == null || !hoe.hasItemMeta()) return;

        ItemMeta meta = hoe.getItemMeta();
        if (meta == null) return;

        List<String> lore = new ArrayList<>();

        lore.add(ChatColor.GOLD + "" + ChatColor.BOLD + "ENCHANTS:");

        for (CustomEnchant ce : CustomEnchant.values()) {
            int lvl = getEnchantLevel(hoe, ce);
            if (lvl > 0) {
                lore.add(ChatColor.GRAY + "- "
                        + EnchantConfig.getDisplay(
                        HarvesterHoe.getInstance(),
                        ce.name().toLowerCase()
                )
                        + " "
                        + ChatColor.WHITE + lvl
                        + ChatColor.GRAY + "/"
                        + ChatColor.WHITE + EnchantConfig.getMaxLevel(
                        HarvesterHoe.getInstance(),
                        ce.name().toLowerCase()
                ));
            }
        }

        if (lore.size() == 1) {
            lore.add(ChatColor.GRAY + "None yet!");
        }

        meta.setLore(lore);
        hoe.setItemMeta(meta);
    }
}
