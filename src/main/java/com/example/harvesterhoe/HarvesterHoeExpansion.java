package com.example.harvesterhoe;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class HarvesterHoeExpansion extends PlaceholderExpansion {
    private final HarvesterHoe plugin;

    public HarvesterHoeExpansion(HarvesterHoe plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "harvesterhoe";
    }

    @Override
    public String getAuthor() {
        return "YourName";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public String onPlaceholderRequest(Player p, String identifier) {
        ItemStack hoe = p.getInventory().getItemInMainHand();
        if (!HoeManager.isCustomHoe(hoe)) return "-"; // Show dash if not holding a hoe

        switch (identifier.toLowerCase()) {
            case "level":
                return String.valueOf(HoeManager.getLevel(hoe));
            case "maxlevel":
                return String.valueOf(HoeManager.getMaxLevel(hoe));
            case "xp":
                return String.valueOf(HoeManager.getXP(hoe));
            case "xpneeded":
                return String.valueOf(HoeManager.getXPNeeded(HoeManager.getLevel(hoe)));
            case "rebirth":
                return String.valueOf(HoeManager.getRebirth(hoe));
            default:
                return null;
        }
    }
}
