package com.example.harvesterhoe.essencegen;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.ChatColor;

public class HologramManager {

    private static final Map<Location, ArmorStand> holograms = new HashMap<>();

    public static void createHologram(Location loc, int level, int seconds, double amount) {
        removeHologram(loc);

        Location holoLoc = loc.clone().add(0.5, 1.5, 0.5); // Above the block
        World world = holoLoc.getWorld();
        ArmorStand as = world.spawn(holoLoc, ArmorStand.class, stand -> {
            stand.setVisible(false);
            stand.setMarker(true);
            stand.setCustomNameVisible(true);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setCustomName(format(level, seconds, amount));
            stand.setSmall(true);
        });
        holograms.put(loc, as);
    }

    public static void updateHologram(Location loc, int level, int seconds, double amount) {
        ArmorStand as = holograms.get(loc);
        if (as != null && !as.isDead()) {
            as.setCustomName(format(level, seconds, amount));
        } else {
            createHologram(loc, level, seconds, amount);
        }
    }

    public static void removeHologram(Location loc) {
        ArmorStand as = holograms.remove(loc);
        if (as != null && !as.isDead()) {
            as.remove();
        }
    }

    private static String format(int level, int seconds, double amount) {
        return ChatColor.LIGHT_PURPLE + "Essence Gen Lv." + level + "  "
                + ChatColor.AQUA + amount + " essence in "
                + ChatColor.YELLOW + seconds + "s";
    }

    // Optional: cleanup ALL on disable/reload
    public static void removeAll() {
        for (ArmorStand as : holograms.values()) {
            if (as != null && !as.isDead()) as.remove();
        }
        holograms.clear();
    }
}
