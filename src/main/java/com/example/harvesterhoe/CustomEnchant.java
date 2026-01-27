package com.example.harvesterhoe;

import org.bukkit.ChatColor;

public enum CustomEnchant {

    // Core
    AUTOSELL("Auto Sell", ChatColor.GREEN, 1),

    // Yield / farming
    FORTUNE("Fortune", ChatColor.AQUA, 1000),
    CROPS_BOOSTER("Crops Booster", ChatColor.RED, 750),

    // Finders / Boosters
    ESSENCE_FINDER("Essence Finder", ChatColor.LIGHT_PURPLE, 100),
    KEY_FINDER("Key Finder", ChatColor.LIGHT_PURPLE, 500),
    MONEY_BOOSTER("Money Booster", ChatColor.GREEN, 2000),
    ESSENCE_BOOSTER("Essence Booster", ChatColor.GOLD, 2000),
    ENCHANT_PROC_BOOSTER("Proc Booster", ChatColor.LIGHT_PURPLE, 300),

    // Speed / haste style (no Efficiency)
    SPEED("Speed", ChatColor.AQUA, 3),
    HASTE("Haste", ChatColor.YELLOW, 5),
    RUSH("Rush", ChatColor.LIGHT_PURPLE, 75),

    // Pouches / storage style
    ESSENCE_POUCH("Essence Pouch", ChatColor.GOLD, 500),
    MONEY_POUCH("Money Pouch", ChatColor.GREEN, 500),

    // Economy / shop style
    MERCHANT("Merchant", ChatColor.GREEN, 1000),

    // Combat-style proc (optional)
    AIRSTRIKE("AirStrike", ChatColor.RED, 250),

    // XP
    XP_BOOSTER("XP Booster", ChatColor.AQUA, 200);

    public final String display;
    public final ChatColor color;
    public final int maxLevel;

    CustomEnchant(String display, ChatColor color, int maxLevel) {
        this.display = display;
        this.color = color;
        this.maxLevel = maxLevel;
    }

    public static CustomEnchant fromConfigKey(String key) {
        return switch (key.toLowerCase()) {
            case "autosell" -> AUTOSELL;
            case "fortune" -> FORTUNE;
            case "crops_booster" -> CROPS_BOOSTER;
            case "essence_finder" -> ESSENCE_FINDER;
            case "key_finder" -> KEY_FINDER;
            case "money_booster" -> MONEY_BOOSTER;
            case "essence_booster" -> ESSENCE_BOOSTER;
            case "enchant_proc_booster" -> ENCHANT_PROC_BOOSTER;
            case "speed" -> SPEED;
            case "haste" -> HASTE;
            case "rush" -> RUSH;
            case "essence_pouch" -> ESSENCE_POUCH;
            case "money_pouch" -> MONEY_POUCH;
            case "merchant" -> MERCHANT;
            case "airstrike" -> AIRSTRIKE;
            case "xp_booster" -> XP_BOOSTER;
            default -> null;
        };
    }
}
