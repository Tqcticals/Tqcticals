package com.example.harvesterhoe.essencegen;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.entity.Player;
import org.bukkit.ChatColor;

public class EssenceGeneratorGuiListener implements Listener {

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory inv = e.getInventory();
        if (inv == null) return;
        if (!e.getView().getTitle().equals("§dEssence Generator")) return;

        e.setCancelled(true); // Prevents ALL item movement in this GUI

        // Only handle upgrade logic if they click the emerald (slot 13)
        if (e.getRawSlot() == 13 && e.getCurrentItem() != null) {
            Player p = (Player) e.getWhoClicked();
            p.sendMessage(ChatColor.GREEN + "Upgrade logic here!");
            // Optional: Call your upgrade function
        }
    }
}
