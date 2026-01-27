package com.example.harvesterhoe;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;

public class RebirthGui implements Listener {
    public static void open(Player p, ItemStack hoe) {
        Inventory inv = Bukkit.createInventory(null, 27, ChatColor.LIGHT_PURPLE + "Hoe Rebirth");

        ItemStack info = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = info.getItemMeta();
        meta.setDisplayName(ChatColor.GOLD + "Rebirth Your Hoe!");
        meta.setLore(Arrays.asList(
            "",
            ChatColor.YELLOW + "Current Level: " + HoeManager.getLevel(hoe),
            ChatColor.YELLOW + "Rebirths: " + HoeManager.getRebirth(hoe),
            "",
            ChatColor.LIGHT_PURPLE + "Rebirthing resets level to 1, increases rebirth.",
            ChatColor.GREEN + "Click to Rebirth if Level is 100!"
        ));
        info.setItemMeta(meta);
        inv.setItem(13, info);

        p.openInventory(inv);
    }

    @EventHandler
    public void onInvClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (!e.getView().getTitle().contains("Hoe Rebirth")) return;
        e.setCancelled(true);

        if (e.getRawSlot() == 13) {
            ItemStack hoe = p.getInventory().getItemInMainHand();
            if (HoeManager.getLevel(hoe) < 100) {
                p.sendMessage(ChatColor.RED + "You need to be level 100 to rebirth!");
                return;
            }
            HoeManager.setLevel(hoe, 1);
            HoeManager.setXP(hoe, 0);
            HoeManager.setRebirth(hoe, HoeManager.getRebirth(hoe) + 1);
            HoeManager.updateLore(hoe);
            p.sendMessage(ChatColor.LIGHT_PURPLE + "Your hoe has been rebirthed!");
            p.closeInventory();
        }
    }
}
