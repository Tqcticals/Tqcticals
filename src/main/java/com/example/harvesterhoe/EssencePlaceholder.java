package com.example.harvesterhoe;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;

public class EssencePlaceholder extends PlaceholderExpansion {

    private final HarvesterHoe plugin;

    public EssencePlaceholder(HarvesterHoe plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "essence";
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
    public String onPlaceholderRequest(Player player, String identifier) {
        if (player == null) return "0";
        if (identifier.equalsIgnoreCase("balance") || identifier.isEmpty()) {
            double essence = EssenceManager.getEssence(player);
            return EssenceManager.formatAbbreviated(essence); // Uses the abbreviated method!
        }
        return "0";
    }
}
