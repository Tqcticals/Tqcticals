package com.example.harvesterhoe.mining;

public class PickaxeUpgrade {
    private final String name;
    private final int maxLevel;
    private final int costPerLevel;

    public PickaxeUpgrade(String name, int maxLevel, int costPerLevel) {
        this.name = name;
        this.maxLevel = maxLevel;
        this.costPerLevel = costPerLevel;
    }

    public String getName() { return name; }
    public int getMaxLevel() { return maxLevel; }
    public int getCostPerLevel() { return costPerLevel; }
}
