package com.example.harvesterhoe.mining;

import com.example.harvesterhoe.EssenceManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class PickaxeUpgradeSubmenuHandler implements Listener {

    @EventHandler
    public void onSubmenuClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        if (!PickaxeUpgradeSubmenu.isUpgradeSubmenuTitle(e.getView().getTitle())) return;

        e.setCancelled(true);
        int slot = e.getRawSlot();

        // Back button support (slot 18)
        if (slot == 18) {
            MinerPickaxe pickaxe = PickaxeUpgradeSubmenuState.get(player).pickaxe;
            PickaxeUpgradeMenu.open(player, pickaxe);
            PickaxeUpgradeSubmenuState.remove(player);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1.1f);
            return;
        }

        // Which bulk-upgrade button? (slots 10, 12, 14, 16, 22)
        int[] SLOTS = {10, 12, 14, 16, 22};
        int[] AMOUNTS = {1, 10, 25, 50, -1};

        int index = -1;
        for (int i = 0; i < SLOTS.length; i++) if (slot == SLOTS[i]) index = i;
        if (index == -1) return;

        PickaxeUpgradeSubmenuState.State state = PickaxeUpgradeSubmenuState.get(player);
        if (state == null) return;

        String enchantKey = state.enchantKey;
        MinerPickaxe pickaxe = state.pickaxe;

        int maxLevel = MinerPickaxeManager.getInt(enchantKey, "max-level", 1);
        int currentLevel = pickaxe.getUpgradeLevel(enchantKey);
        int remaining = maxLevel - currentLevel;
        double base = MinerPickaxeManager.getDouble(enchantKey, "cost.base", 100.0);
        double per = MinerPickaxeManager.getDouble(enchantKey, "cost.per-level", 0.0);
        double playerEssence = EssenceManager.getEssence(player);

        int toAdd = 0;
        double totalCost = 0;

        // MAX
        if (AMOUNTS[index] == -1) {
            for (int i = 0; i < remaining; i++) {
                double cost = base + per * (currentLevel + i);
                if (totalCost + cost > playerEssence) break;
                totalCost += cost;
                toAdd++;
            }
            if (toAdd == 0) {
                player.sendMessage(ChatColor.RED + "Not enough Essence!");
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
                return;
            }
        } else {
            toAdd = Math.min(AMOUNTS[index], remaining);
            for (int i = 0; i < toAdd; i++) {
                totalCost += base + per * (currentLevel + i);
            }
            if (playerEssence < totalCost) {
                player.sendMessage(ChatColor.RED + "Not enough Essence! Need " + EssenceManager.formatAbbreviated(totalCost));
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
                return;
            }
        }

        // Deduct and upgrade
        EssenceManager.takeEssence(player, totalCost);
        pickaxe.setUpgradeLevel(enchantKey, currentLevel + toAdd);

        if (enchantKey.equalsIgnoreCase("efficiency")) {
            ItemStack item = player.getInventory().getItemInMainHand();
            if (MiningEvents.isMinerPickaxe(item)) {
                ItemMeta meta = item.getItemMeta();
                meta.removeEnchant(Enchantment.EFFICIENCY);
                meta.addEnchant(
                        Enchantment.EFFICIENCY,
                        pickaxe.getUpgradeLevel("efficiency"),
                        true
                );
                item.setItemMeta(meta);
                player.getInventory().setItemInMainHand(item);
                player.updateInventory();
            }
        }


        // Update pickaxe lore in hand
        ItemStack item = player.getInventory().getItemInMainHand();
        item = pickaxe.updateLore(item, player);
        player.getInventory().setItemInMainHand(item);

        player.sendMessage(ChatColor.GREEN + "Upgraded " + enchantKey + " by " + ChatColor.YELLOW + toAdd
                + ChatColor.GREEN + " levels for " + ChatColor.AQUA + EssenceManager.formatAbbreviated(totalCost)
                + ChatColor.GREEN + " Essence!");
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.1f);

        PickaxeUpgradeSubmenuState.remove(player);
        Bukkit.getScheduler().runTaskLater(
                org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(getClass()),
                () -> PickaxeUpgradeMenu.open(player, pickaxe), 2L);
    }
}
