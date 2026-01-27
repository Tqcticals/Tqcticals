package com.example.harvesterhoe.mining;

import com.example.harvesterhoe.EssenceManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;

public class PickaxeUpgradeSubmenu {

    public static final String TITLE = ChatColor.YELLOW + "✦✦ Upgrade Amount ✦✦";
    private static final int[] AMOUNTS = {1, 10, 25, 50, -1};
    private static final int[] SLOTS = {10, 12, 14, 16, 22};

    public static void open(Player player, String enchantKey, MinerPickaxe pickaxe) {
        Inventory inv = Bukkit.createInventory(null, 27, TITLE);

        // Glass background
        ItemStack bg = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta bgMeta = bg.getItemMeta();
        bgMeta.setDisplayName(" ");
        bg.setItemMeta(bgMeta);
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, bg);

        String[] names = {"1", "10", "25", "50", "MAX"};
        Material[] icons = {
                Material.IRON_NUGGET,
                Material.GOLD_NUGGET,
                Material.EMERALD,
                Material.DIAMOND,
                Material.NETHER_STAR
        };

        int maxLevel = MinerPickaxeManager.getInt(enchantKey, "max-level", 1);
        int currentLevel = pickaxe.getUpgradeLevel(enchantKey);
        int remaining = maxLevel - currentLevel;
        double base = MinerPickaxeManager.getDouble(enchantKey, "cost.base", 100.0);
        double per = MinerPickaxeManager.getDouble(enchantKey, "cost.per-level", 0.0);
        double playerEssence = EssenceManager.getEssence(player);

        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack item = new ItemStack(icons[i]);
            ItemMeta meta = item.getItemMeta();
            int amount = AMOUNTS[i];
            double totalCost = 0;
            int affordableLevels = 0;

            if (amount == -1) { // MAX
                for (int j = 0; j < remaining; j++) {
                    double cost = base + per * (currentLevel + j);
                    if (totalCost + cost > playerEssence) break;
                    totalCost += cost;
                    affordableLevels++;
                }
                meta.setDisplayName(ChatColor.GOLD + "Upgrade by " + ChatColor.AQUA + "MAX");
                if (affordableLevels == 0) {
                    meta.setLore(Arrays.asList(
                            ChatColor.RED + "✗ You can't afford any levels.",
                            ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━",
                            ChatColor.GRAY + "Cost: " + ChatColor.RED + EssenceManager.formatAbbreviated(base) + "+",
                            ChatColor.GRAY + "Levels: " + ChatColor.RED + "0"
                    ));
                } else {
                    meta.setLore(Arrays.asList(
                            ChatColor.GREEN + "✓ Upgrade as many levels as possible.",
                            ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━",
                            ChatColor.GRAY + "Cost: " + ChatColor.YELLOW + EssenceManager.formatAbbreviated(totalCost) + " Essence",
                            ChatColor.GRAY + "Levels: " + ChatColor.AQUA + affordableLevels
                    ));
                }
            } else {
                int buyAmount = Math.min(amount, remaining);
                for (int j = 0; j < buyAmount; j++) {
                    totalCost += base + per * (currentLevel + j);
                }
                boolean canAfford = playerEssence >= totalCost;
                meta.setDisplayName((canAfford ? ChatColor.GREEN : ChatColor.RED) + "Upgrade by " + ChatColor.AQUA + names[i]);
                meta.setLore(Arrays.asList(
                        (canAfford ? ChatColor.GRAY + "Click to upgrade this enchant" : ChatColor.RED + "Not enough Essence!"),
                        ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━",
                        ChatColor.GRAY + "Cost: " + (canAfford ? ChatColor.YELLOW : ChatColor.RED) + EssenceManager.formatAbbreviated(totalCost) + " Essence",
                        ChatColor.GRAY + "Levels: " + ChatColor.AQUA + buyAmount
                ));
            }
            item.setItemMeta(meta);
            inv.setItem(SLOTS[i], item);
        }

        // Preview item (use config display name if you want)
        ItemStack preview = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta pm = preview.getItemMeta();
        pm.setDisplayName(ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + enchantKey);
        pm.setLore(Arrays.asList(
                ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━",
                ChatColor.AQUA + "Current Level: " + ChatColor.GREEN + currentLevel + ChatColor.GRAY + "/" + ChatColor.GREEN + maxLevel,
                ChatColor.GRAY + "Your Essence: " + ChatColor.YELLOW + EssenceManager.formatAbbreviated(playerEssence),
                ChatColor.GRAY + "",
                ChatColor.GRAY + "Choose how many levels to upgrade!"
        ));
        preview.setItemMeta(pm);
        inv.setItem(4, preview);

        // Optional: "Back" button
        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        backMeta.setDisplayName(ChatColor.RED + "Back to Upgrades");
        back.setItemMeta(backMeta);
        inv.setItem(18, back);

        PickaxeUpgradeSubmenuState.set(player, enchantKey, pickaxe);
        player.openInventory(inv);
    }

    public static boolean isUpgradeSubmenuTitle(String title) {
        return title != null && title.equals(TITLE);
    }
}
