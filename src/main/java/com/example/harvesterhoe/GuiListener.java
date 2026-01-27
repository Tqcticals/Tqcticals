package com.example.harvesterhoe;

import com.example.harvesterhoe.pets.PetGui;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public class GuiListener implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        String title = e.getView().getTitle();
        if (title.equals(ChatColor.AQUA + "Your Pets")) {
            e.setCancelled(true); // THIS IS WHAT PROTECTS YOUR GUI!
            PetGui.handleClick(e, player);
            return;
        }
        // You can add other GUI checks (like UpgradeGui) here as well!
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent e) {
        String title = e.getView().getTitle();
        if (title.equals(ChatColor.AQUA + "Your Pets")) {
            e.setCancelled(true);
        }
        // Other GUIs...
    }
}
