package com.example.harvesterhoe;

import org.bukkit.Location;
import org.bukkit.Material;

public class RegrowingCrop {
    private final Location location;
    private final Material cropType;
    private final long regrowAt;

    public RegrowingCrop(Location location, Material cropType, long regrowAt) {
        this.location = location;
        this.cropType = cropType;
        this.regrowAt = regrowAt;
    }

    public Location getLocation() { return location; }
    public Material getCropType() { return cropType; }
    public long getRegrowAt() { return regrowAt; }
}
