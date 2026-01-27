package com.example.harvesterhoe.mining;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;

public class PickaxeUpgradeSubmenuState {

    private static final Map<Player, State> stateMap = new HashMap<>();

    public static class State {
        public final String enchantKey;
        public final MinerPickaxe pickaxe;

        public State(String enchantKey, MinerPickaxe pickaxe) {
            this.enchantKey = enchantKey;
            this.pickaxe = pickaxe;
        }
    }

    public static void set(Player player, String enchantKey, MinerPickaxe pickaxe) {
        stateMap.put(player, new State(enchantKey, pickaxe));
    }

    public static State get(Player player) {
        return stateMap.get(player);
    }

    public static void remove(Player player) {
        stateMap.remove(player);
    }
}
