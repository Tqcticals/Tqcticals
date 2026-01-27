package com.example.harvesterhoe.mining;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MinerPickaxe {

    private final UUID owner;

    private int level = 1;
    private int xp = 0;

    // 🔥 THIS is what prestige uses
    private int prestige = 0;
    private int prestigeXP = 0;

    private final Map<String, Integer> upgrades = new HashMap<>();

    public MinerPickaxe(UUID owner) {
        this.owner = owner;
    }

    /* ================= LEVEL ================= */
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }

    public int getXP() { return xp; }
    public void setXP(int xp) { this.xp = xp; }

    /* ================= PRESTIGE ================= */
    public int getPrestige() { return prestige; }
    public void setPrestige(int prestige) { this.prestige = prestige; }

    public int getPrestigeXP() { return prestigeXP; }
    public void setPrestigeXP(int prestigeXP) { this.prestigeXP = prestigeXP; }

    /* ================= UPGRADES ================= */
    public Map<String, Integer> getUpgrades() { return upgrades; }
    public int getUpgradeLevel(String key) { return upgrades.getOrDefault(key, 0); }
    public void setUpgradeLevel(String key, int level) { upgrades.put(key, level); }

    public ItemStack updateLore(ItemStack item, org.bukkit.entity.Player player) {
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§b⛏ Miner Pickaxe");
        meta.setLore(MinerPickaxeManager.getLoreFor(player));
        meta.setUnbreakable(true);
        item.setItemMeta(meta);
        return item;
    }

}
