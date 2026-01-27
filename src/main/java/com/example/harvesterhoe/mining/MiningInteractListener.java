package com.example.harvesterhoe.mining;

import com.example.harvesterhoe.EssenceManager;
import com.example.harvesterhoe.HarvesterHoe;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class MiningInteractListener implements Listener {

    @EventHandler
    public void onUpgradeClick(InventoryClickEvent event) {
        if (!event.getView().getTitle().equals("§aPickaxe Upgrades")) return;

        // Only handle clicks in the top inventory (your GUI)
        if (event.getRawSlot() >= event.getView().getTopInventory().getSize()) return;

        event.setCancelled(true);
        Player player = (Player) event.getWhoClicked();
        MinerPickaxe pickaxe =
                HarvesterHoe.getInstance().getMinerPickaxeManager().getPickaxe(player);

        int slot = event.getRawSlot();

        switch (slot) {
            case 10 -> PickaxeUpgradeSubmenu.open(player, "fortune", pickaxe);
            case 12 -> PickaxeUpgradeSubmenu.open(player, "efficiency", pickaxe);
            case 14 -> PickaxeUpgradeSubmenu.open(player, "essencefinder", pickaxe);
            case 16 -> PickaxeUpgradeSubmenu.open(player, "moneypouch", pickaxe);
            case 22 -> PickaxeUpgradeSubmenu.open(player, "luckystrike", pickaxe);
            case 20 -> PickaxeUpgradeSubmenu.open(player, "xpbooster", pickaxe);
            case 40 -> prestigePickaxe(player, pickaxe);
            default -> {
                return;
            }
        }


    }


    /* ================================
       PRESTIGE
       ================================ */

    private void prestigePickaxe(Player player, MinerPickaxe pickaxe) {
        int maxLevel = MinerPickaxeManager.getMaxLevelBeforePrestige();
        int nextPrestige = pickaxe.getPrestige() + 1;
        int prestigeXPNeeded = MinerPickaxeManager.getPrestigeXPNeeded(nextPrestige);

        double essenceCost =
                HarvesterHoe.getInstance()
                        .getConfig()
                        .getDouble("pickaxe-prestige.essence-cost", 5000);

        if (pickaxe.getLevel() < maxLevel) {
            player.sendMessage("§cYou must reach level " + maxLevel + " to prestige!");
            return;
        }
        if (pickaxe.getPrestigeXP() < prestigeXPNeeded) {
            player.sendMessage("§cYou need " + prestigeXPNeeded + " Prestige XP!");
            return;
        }
        if (EssenceManager.getEssence(player) < essenceCost) {
            player.sendMessage("§cNot enough essence!");
            return;
        }

        EssenceManager.takeEssence(player, essenceCost);

        pickaxe.setPrestige(nextPrestige);
        pickaxe.setLevel(1);
        pickaxe.setXP(0);
        pickaxe.setPrestigeXP(0);

        player.sendMessage("§6You prestiged your pickaxe! Prestige " + nextPrestige);

        // ===== REWARD: ESSENCE =====
        int essenceReward = 50000 * nextPrestige;
        EssenceManager.addEssence(player, essenceReward);
        player.sendMessage("§dYou received §f" + essenceReward + " Essence§d for prestiging!");

        // ===== REWARD: AxGens Multiplier (via command) =====
        double multiplier = 0.05 * nextPrestige; // 0.05 per prestige
        String command = "axgens multiplier give " + player.getName() + " " + multiplier;
        org.bukkit.Bukkit.dispatchCommand(org.bukkit.Bukkit.getConsoleSender(), command);

        player.sendMessage("§bYour §eAxGens Multiplier §bhas increased by §a+" + String.format("%.2f", multiplier) + "x§b!");
        player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
    }


    /* ================================
       ENCHANT BUYING
       ================================ */

    private void buyEnchant(Player player, MinerPickaxe pickaxe, String key) {
        int level = pickaxe.getUpgradeLevel(key);
        int maxLevel = MinerPickaxeManager.getInt(key, "max-level", 100); // Get max from config (or default 100)

        if (level >= maxLevel) {
            player.sendMessage("§cThat enchantment is already max level!");
            return;
        }

        double baseCost = MinerPickaxeManager.getDouble(key, "cost.base", 100.0);
        double perLevel = MinerPickaxeManager.getDouble(key, "cost.per-level", 100.0);
        double cost = baseCost + perLevel * level;

        if (com.example.harvesterhoe.EssenceManager.getEssence(player) < cost) {
            player.sendMessage("§cNot enough essence!");
            return;
        }

        com.example.harvesterhoe.EssenceManager.takeEssence(player, cost);
        pickaxe.setUpgradeLevel(key, level + 1);
        player.sendMessage("§aUpgraded " + key + " to level " + (level + 1));

        // Update pickaxe lore immediately
        ItemStack item = player.getInventory().getItemInMainHand();
        if (MiningEvents.isMinerPickaxe(item)) {
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName("§b⛏ Miner Pickaxe");
            meta.setLore(MinerPickaxeManager.getLoreFor(player));
            meta.setUnbreakable(true);
            item.setItemMeta(meta);
            player.getInventory().setItemInMainHand(item);
        }

        // Apply real Efficiency enchant if upgraded
        if (key.equalsIgnoreCase("efficiency")) {
            applyEfficiencyEnchant(player, pickaxe);
        }
    }




    private void applyEfficiencyEnchant(Player player, MinerPickaxe pickaxe) {
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!MiningEvents.isMinerPickaxe(item)) return;

        ItemMeta meta = item.getItemMeta();
        int effLevel = pickaxe.getUpgradeLevel("efficiency");
        meta.removeEnchant(Enchantment.EFFICIENCY); // Remove any existing

        if (effLevel > 0) {
            meta.addEnchant(Enchantment.EFFICIENCY, effLevel, true);
        }
        item.setItemMeta(meta);

        // Force inventory update
        player.getInventory().setItemInMainHand(item);
        player.updateInventory(); // <--- Try adding this line!
    }

    /* ================================
       OPEN GUI
       ================================ */

    @EventHandler
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!event.getAction().name().contains("RIGHT")) return;

        ItemStack item = event.getPlayer().getInventory().getItemInMainHand();
        if (!MiningEvents.isMinerPickaxe(item)) return;

        event.setCancelled(true);

        MinerPickaxe pickaxe =
                HarvesterHoe.getInstance()
                        .getMinerPickaxeManager()
                        .getPickaxe(event.getPlayer());

        PickaxeUpgradeMenu.open(event.getPlayer(), pickaxe);
    }
}
