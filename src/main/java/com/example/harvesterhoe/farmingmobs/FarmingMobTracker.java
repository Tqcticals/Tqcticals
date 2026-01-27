package com.example.harvesterhoe.farmingmobs;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which farming mob belongs to which player.
 */
public class FarmingMobTracker {
    // mob UUID -> player UUID
    private static final Map<UUID, UUID> mobToPlayer = new ConcurrentHashMap<>();
    // player UUID -> mob UUID
    private static final Map<UUID, UUID> playerToMob = new ConcurrentHashMap<>();

    public static void add(UUID player, UUID mob) {
        mobToPlayer.put(mob, player);
        playerToMob.put(player, mob);
    }

    public static void removeByMob(UUID mob) {
        UUID player = mobToPlayer.remove(mob);
        if (player != null) {
            playerToMob.remove(player);
        }
    }

    public static void removeByPlayer(UUID player) {
        UUID mob = playerToMob.remove(player);
        if (mob != null) {
            mobToPlayer.remove(mob);
        }
    }

    public static boolean hasMob(UUID player) {
        return playerToMob.containsKey(player);
    }
}
