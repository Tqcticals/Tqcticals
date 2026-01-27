package com.example.harvesterhoe;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ProcManager {

    private static final Map<UUID, Long> rushUntil = new HashMap<>();

    public static boolean isRushing(Player p) {
        Long until = rushUntil.get(p.getUniqueId());
        return until != null && until > System.currentTimeMillis();
    }

    public static void startRush(Player p, int seconds) {
        rushUntil.put(p.getUniqueId(), System.currentTimeMillis() + (seconds * 1000L));
    }

    /**
     * Base proc chance boosted by ENCHANT_PROC_BOOSTER.
     * Example: baseChance=0.02 (2%), procBooster=100 => becomes 0.02 * (1 + 0.1) = 2.2%
     */
    public static double applyProcBooster(double baseChance, int procBoosterLevel) {
        double mult = 1.0 + (procBoosterLevel * 0.001); // +0.1% per level
        return Math.min(0.95, baseChance * mult);
    }
}
