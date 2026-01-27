package com.example.harvesterhoe.mining;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class PickaxeUpgradeMenu {
    public static void open(Player player, MinerPickaxe pickaxe) {
        Inventory gui = Bukkit.createInventory(null, 45, "§aPickaxe Upgrades");

        // Filler glass
        ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta glassMeta = glass.getItemMeta();
        glassMeta.setDisplayName(" ");
        glass.setItemMeta(glassMeta);

        for (int i = 0; i < 45; i++) {
            gui.setItem(i, glass);
        }

        // Enchant slots - customizable as you wish
        gui.setItem(10, createEnchantItem(
                Material.EMERALD,
                "§aFortune",
                "fortune",
                pickaxe.getUpgradeLevel("fortune"),
                MinerPickaxeManager.getInt("fortune", "max-level", 100),
                MinerPickaxeManager.getDouble("fortune", "cost.base", 200.0),
                MinerPickaxeManager.getDouble("fortune", "cost.per-level", 100.0),
                "§7Chance for more essence per block"
        ));

        gui.setItem(12, createEnchantItem(
                Material.GOLDEN_PICKAXE,
                "§bEfficiency",
                "efficiency",
                pickaxe.getUpgradeLevel("efficiency"),
                MinerPickaxeManager.getInt("efficiency", "max-level", 100),
                MinerPickaxeManager.getDouble("efficiency", "cost.base", 200.0),
                MinerPickaxeManager.getDouble("efficiency", "cost.per-level", 100.0),
                "§7Mines blocks faster"
        ));

        gui.setItem(14, createEnchantItem(
                Material.AMETHYST_SHARD,
                "§dEssence Finder",
                "essencefinder",
                pickaxe.getUpgradeLevel("essencefinder"),
                MinerPickaxeManager.getInt("essencefinder", "max-level", 100),
                MinerPickaxeManager.getDouble("essencefinder", "cost.base", 250.0),
                MinerPickaxeManager.getDouble("essencefinder", "cost.per-level", 100.0),
                "§7Chance for bonus essence"
        ));

        gui.setItem(16, createEnchantItem(
                Material.GOLD_NUGGET,
                "§6Money Pouch",
                "moneypouch",
                pickaxe.getUpgradeLevel("moneypouch"),
                MinerPickaxeManager.getInt("moneypouch", "max-level", 100),
                MinerPickaxeManager.getDouble("moneypouch", "cost.base", 300.0),
                MinerPickaxeManager.getDouble("moneypouch", "cost.per-level", 100.0),
                "§7Chance for bonus money"
        ));

        gui.setItem(22, createEnchantItem(
                Material.NETHER_STAR,
                "§eLucky Strike",
                "luckystrike",
                pickaxe.getUpgradeLevel("luckystrike"),
                MinerPickaxeManager.getInt("luckystrike", "max-level", 100),
                MinerPickaxeManager.getDouble("luckystrike", "cost.base", 400.0),
                MinerPickaxeManager.getDouble("luckystrike", "cost.per-level", 100.0),
                "§7Chance to multiply rewards"
        ));

        // Prestige Button (center bottom row)
        gui.setItem(40, createPrestigeItem(
                pickaxe.getPrestige(),
                MinerPickaxeManager.getMaxLevelBeforePrestige(),
                MinerPickaxeManager.getDouble("pickaxe-prestige", "prestige-essence-cost", 5000.0)
        ));

        gui.setItem(20, createEnchantItem(
                Material.EXPERIENCE_BOTTLE,
                "§9XP Booster",
                "xpbooster",
                pickaxe.getUpgradeLevel("xpbooster"),
                MinerPickaxeManager.getInt("xpbooster", "max-level", 10),
                MinerPickaxeManager.getDouble("xpbooster", "cost.base", 300.0),
                MinerPickaxeManager.getDouble("xpbooster", "cost.per-level", 200.0),
                "§7Gain more pickaxe XP per block"
        ));


        player.openInventory(gui);
    }

    private static ItemStack createEnchantItem(Material mat, String name, String key, int level, int max, double baseCost, double perLevelCost, String desc) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);

        List<String> lore = new ArrayList<>();
        lore.add(desc);
        lore.add("");
        lore.add("§fLevel: §a" + level + "§7/§e" + max);
        double nextCost = baseCost + (perLevelCost * level);
        if (level >= max) {
            lore.add("§a§lMAXED OUT");
        } else {
            lore.add("§6Price: §e" + (int) nextCost + " Essence");
            lore.add("§7Click to upgrade!");
        }
        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack createPrestigeItem(int prestige, int reqLevel, double cost) {
        ItemStack item = new ItemStack(Material.NETHERITE_INGOT);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§6§lPrestige Pickaxe");
        List<String> lore = new ArrayList<>();
        lore.add("§7Reset your pickaxe level for a bonus!");
        lore.add("");
        lore.add("§fCurrent Prestige: §e" + prestige);
        lore.add("§7Requires level §b" + reqLevel + "§7 & §b" + (int) cost + " Essence");
        lore.add("§eClick to prestige!");
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }
}
