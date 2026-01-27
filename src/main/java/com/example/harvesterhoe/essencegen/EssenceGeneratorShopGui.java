package com.example.harvesterhoe.essencegen;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public class EssenceGeneratorShopGui implements Listener {

    public static final String GUI_NAME = ChatColor.DARK_PURPLE + "Essence Generator Shop";

    public static void open(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, GUI_NAME);

        // Example: add generator levels 1-5
        for (int level = 1; level <= 5; level++) {
            inv.setItem(9 + level - 1, EssenceGeneratorItem.create(level));
        }
        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getView().getTitle().equals(GUI_NAME)) {
            // Allow pickup of generator items only
            ItemStack clicked = e.getCurrentItem();
            if (clicked != null && EssenceGeneratorItem.isGenerator(clicked)) {
                // Don't cancel -- allow taking out
                Player p = (Player) e.getWhoClicked();
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1, 2);
            } else {
                e.setCancelled(true); // Cancel all non-generator slots
            }
        }
    }
}
