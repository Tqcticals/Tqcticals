package com.example.harvesterhoe.mining;

import org.bukkit.Location;
import org.bukkit.Material;

public class RegeneratingOre {
    private final Location location;
    private final Material oreType;
    private final long respawnTime;

    public RegeneratingOre(Location location, Material oreType, long respawnTime) {
        this.location = location;
        this.oreType = oreType;
        this.respawnTime = respawnTime;
    }

    public Location getLocation() { return location; }
    public Material getOreType() { return oreType; }
    public long getRespawnTime() { return respawnTime; }
}
