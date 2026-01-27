package com.example.harvesterhoe.essencegen;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Material;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public class EssenceGeneratorListener implements Listener {

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        ItemStack item = e.getItemInHand();
        if (!EssenceGeneratorItem.isGenerator(item)) return;

        int level = EssenceGeneratorItem.getLevel(item);
        Location loc = e.getBlock().getLocation();

        EssenceGeneratorManager.add(
                new EssenceGeneratorData(
                        e.getPlayer().getUniqueId(),
                        loc,
                        level
                )
        );
        // --- Hologram support ---
        HologramManager.createHologram(loc, level, 30, 100 * level); // Example payout, change as needed
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        Location loc = e.getBlock().getLocation();
        EssenceGeneratorData gen = EssenceGeneratorManager.get(loc);
        if (gen == null) return;

        e.setDropItems(false);
        e.setCancelled(true); // Prevent normal break
        e.getBlock().setType(Material.AIR); // Remove block
        e.getPlayer().getInventory().addItem(EssenceGeneratorItem.create(gen.getLevel()));

        EssenceGeneratorManager.remove(loc);
        HologramManager.removeHologram(loc);
        e.getPlayer().sendMessage("§bYou picked up your Essence Generator!");
    }

    @EventHandler
    public void onClick(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null) return;
        EssenceGeneratorData gen = EssenceGeneratorManager.get(e.getClickedBlock().getLocation());
        if (gen == null) return;

        if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
            // Handle as break:
            e.setCancelled(true);
            e.getClickedBlock().setType(Material.AIR);
            e.getPlayer().getInventory().addItem(EssenceGeneratorItem.create(gen.getLevel()));
            EssenceGeneratorManager.remove(e.getClickedBlock().getLocation());
            HologramManager.removeHologram(e.getClickedBlock().getLocation());
            e.getPlayer().sendMessage("§bYou picked up your Essence Generator!");
        } else if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            e.setCancelled(true);
            EssenceGeneratorUpgradeGui.open(e.getPlayer(), gen);
        }
    }
}
