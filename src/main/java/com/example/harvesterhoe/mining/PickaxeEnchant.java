package com.example.harvesterhoe.mining;

public class PickaxeEnchant {
    private final String name;
    private final int maxLevel;
    private final double procChancePerLevel;

    public PickaxeEnchant(String name, int maxLevel, double procChancePerLevel) {
        this.name = name;
        this.maxLevel = maxLevel;
        this.procChancePerLevel = procChancePerLevel;
    }

    public String getName() { return name; }
    public int getMaxLevel() { return maxLevel; }
    public double getProcChancePerLevel() { return procChancePerLevel; }
}
