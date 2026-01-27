package com.example.harvesterhoe;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

public class UpgradeSubmenuState {
    public static class State {
        public final String enchantKey;
        public final ItemStack hoe;
        public State(String enchantKey, ItemStack hoe) {
            this.enchantKey = enchantKey;
            this.hoe = hoe.clone();
        }
    }
    private static final Map<Player, State> map = new HashMap<>();
    public static void set(Player p, String enchantKey, ItemStack hoe) { map.put(p, new State(enchantKey, hoe)); }
    public static State get(Player p) { return map.get(p); }
    public static void remove(Player p) { map.remove(p); }
}
