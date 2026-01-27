package com.example.harvesterhoe.essencegen;

import org.bukkit.Location;

import java.util.UUID;

public class EssenceGeneratorData {
    private final UUID owner;
    private final Location location;
    private int level;
    private int secondsLeft; // Add this field!

    public EssenceGeneratorData(UUID owner, Location location, int level) {
        this.owner = owner;
        this.location = location;
        this.level = level;
        this.secondsLeft = 30; // Initial value, resets after payout
    }

    public UUID getOwner() { return owner; }
    public Location getLocation() { return location; }
    public int getLevel() { return level; }
    public void setLevel(int l) { level = l; }

    public int getSecondsLeft() { return secondsLeft; }
    public void setSecondsLeft(int seconds) { this.secondsLeft = seconds; }
    public void resetTimer() { this.secondsLeft = 30; }

    // This is what you call every second:
    public void decrementTimer() {
        if (secondsLeft > 0) secondsLeft--;
    }

    public double getEssenceAmount() {
        // Example, you can customize:
        return 100 * level;
    }
}
