package com.example.harvesterhoe;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByBlockEvent;

public class SweetBerryProtectionListener implements Listener {

    @EventHandler
    public void onBerryDamage(EntityDamageByBlockEvent event) {
        Block damager = event.getDamager();
        if (damager == null) return;

        if (damager.getType() == Material.SWEET_BERRY_BUSH) {
            event.setCancelled(true);
        }
    }
}
