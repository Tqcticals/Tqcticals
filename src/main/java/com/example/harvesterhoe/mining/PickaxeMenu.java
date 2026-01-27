package com.example.harvesterhoe.mining;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public class PickaxeMenu {
    public static void open(Player player, MinerPickaxe pickaxe) {
        Inventory gui = Bukkit.createInventory(null, 27, "§bYour Miner Pickaxe");

        double essence = com.example.harvesterhoe.EssenceManager.getEssence(player);
        int level = pickaxe.getLevel();
        int prestige = pickaxe.getPrestige();
        int upgrades = pickaxe.getUpgrades().size();
        int xp = pickaxe.getXP();
        int xpToLevel = 100 * level;

        ItemStack stats = new ItemStack(Material.DIAMOND_PICKAXE);
        ItemMeta meta = stats.getItemMeta();
        meta.setDisplayName("§bYour Miner Pickaxe");
        meta.setLore(List.of(
                "§7Level: §f" + level,
                "§7XP: §f" + xp + "§7/§f" + xpToLevel,
                "§7Prestige: §f" + prestige,
                "§dEssence: §f" + essence,
                "§aUpgrades: §f" + upgrades,
                "",
                "§eClick for upgrades"
        ));
        stats.setItemMeta(meta);
        gui.setItem(13, stats);

        // Upgrades button
        ItemStack upgradesItem = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta upMeta = upgradesItem.getItemMeta();
        upMeta.setDisplayName("§aPickaxe Upgrades");
        upMeta.setLore(List.of("§7View and upgrade your pickaxe!", "§eClick!"));
        upgradesItem.setItemMeta(upMeta);
        gui.setItem(15, upgradesItem);

        // Prestige button
        ItemStack prestigeItem = new ItemStack(Material.NETHER_STAR);
        ItemMeta presMeta = prestigeItem.getItemMeta();
        presMeta.setDisplayName("§6Prestige Pickaxe");
        presMeta.setLore(List.of(
                "§7Reach the next prestige for better mining!",
                "§eClick to prestige!"
        ));
        prestigeItem.setItemMeta(presMeta);
        gui.setItem(11, prestigeItem);

        player.openInventory(gui);
    }
}
