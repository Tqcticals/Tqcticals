package com.example.harvesterhoe;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

public class LevelListener implements Listener {
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        ItemStack hoe = null;

        // Try main hand first
        ItemStack main = player.getInventory().getItemInMainHand();
        if (HoeManager.isCustomHoe(main)) hoe = main;
        else {
            // Try to find any hoe in inventory
            for (ItemStack item : player.getInventory().getContents()) {
                if (item != null && HoeManager.isCustomHoe(item)) {
                    hoe = item;
                    break;
                }
            }
        }
        if (hoe == null) return;

        int level = HoeManager.getLevel(hoe);
        double xp = HoeManager.getXP(hoe);
        double xpNeeded = HoeManager.getXPNeeded(level);
        int rebirth = HoeManager.getRebirth(hoe);

        BossBarUtil.setXPBar(player, level, xp, xpNeeded, rebirth);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        BossBarUtil.removeXPBar(event.getPlayer());
    }
}
