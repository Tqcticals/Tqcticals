package com.example.harvesterhoe;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;

public class UpgradeSubmenu {

    public static final String TITLE = ChatColor.YELLOW + "✦✦ Upgrade Amount ✦✦";
    private static final int[] AMOUNTS = {1, 10, 25, 50, -1};
    private static final int[] SLOTS = {10, 12, 14, 16, 22};

    public static void open(Player player, String enchantKey, ItemStack hoe) {
        Inventory inv = Bukkit.createInventory(null, 27, TITLE);

        // Fill background with gray glass for style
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

        JavaPlugin plugin = HarvesterHoe.getInstance();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("enchants." + enchantKey);
        int maxLevel = sec.getInt("max-level", 1);
        int currentLevel = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.fromConfigKey(enchantKey));
        int remaining = maxLevel - currentLevel;
        int base = sec.getConfigurationSection("cost").getInt("base", 100);
        int per = sec.getConfigurationSection("cost").getInt("per-level", 0);
        double playerEssence = EssenceManager.getEssence(player);

        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack item = new ItemStack(icons[i]);
            ItemMeta meta = item.getItemMeta();
            int amount = AMOUNTS[i];
            int totalCost = 0;
            int affordableLevels = 0;

            if (amount == -1) {
                // MAX: calculate as many as player can afford
                for (int j = 0; j < remaining; j++) {
                    int cost = base + per * (currentLevel + j);
                    if (totalCost + cost > playerEssence)
                        break;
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
                meta.setDisplayName(
                        (canAfford ? ChatColor.GREEN : ChatColor.RED) +
                                "Upgrade by " + ChatColor.AQUA + names[i]);
                meta.setLore(Arrays.asList(
                        (canAfford ? ChatColor.GRAY + "Click to upgrade this enchant"
                                : ChatColor.RED + "Not enough Essence!"),
                        ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━",
                        ChatColor.GRAY + "Cost: " + (canAfford ? ChatColor.YELLOW : ChatColor.RED) + EssenceManager.formatAbbreviated(totalCost) + " Essence",
                        ChatColor.GRAY + "Levels: " + ChatColor.AQUA + buyAmount
                ));
            }
            item.setItemMeta(meta);
            inv.setItem(SLOTS[i], item);
        }

        // Preview item (detailed)
        ItemStack preview = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta pm = preview.getItemMeta();
        pm.setDisplayName(ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + sec.getString("display", enchantKey));
        pm.setLore(Arrays.asList(
                ChatColor.DARK_GRAY + "━━━━━━━━━━━━━━",
                ChatColor.AQUA + "Current Level: " + ChatColor.GREEN + currentLevel + ChatColor.GRAY + "/" + ChatColor.GREEN + maxLevel,
                ChatColor.GRAY + "Your Essence: " + ChatColor.YELLOW + EssenceManager.formatAbbreviated(playerEssence),
                ChatColor.GRAY + "",
                ChatColor.GRAY + "Choose how many levels to upgrade!"
        ));
        preview.setItemMeta(pm);
        inv.setItem(4, preview); // Top row, middle

        UpgradeSubmenuState.set(player, enchantKey, hoe);
        player.openInventory(inv);
    }

    public static boolean isUpgradeSubmenuTitle(String title) {
        return title != null && title.equals(TITLE);
    }

    public static void handleClick(InventoryClickEvent e, Player p, JavaPlugin plugin) {
        if (!isUpgradeSubmenuTitle(e.getView().getTitle())) return;
        e.setCancelled(true);

        int slot = e.getRawSlot();
        int index = -1;
        for (int i = 0; i < SLOTS.length; i++) {
            if (slot == SLOTS[i]) {
                index = i;
                break;
            }
        }
        if (index == -1) return;

        UpgradeSubmenuState.State state = UpgradeSubmenuState.get(p);
        if (state == null) return;

        String enchantKey = state.enchantKey;
        ItemStack hoe = state.hoe;

        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("enchants." + enchantKey);
        if (sec == null) {
            p.sendMessage(ChatColor.RED + "Enchant not found.");
            return;
        }

        int maxLevel = sec.getInt("max-level", 1);
        int currentLevel = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.fromConfigKey(enchantKey));
        int remaining = maxLevel - currentLevel;

        if (remaining <= 0) {
            p.sendMessage(ChatColor.RED + "This enchant is already max level.");
            return;
        }

        int base = sec.getConfigurationSection("cost").getInt("base", 100);
        int per = sec.getConfigurationSection("cost").getInt("per-level", 0);
        double playerEssence = EssenceManager.getEssence(p);

        int toAdd = 0;
        int totalCost = 0;

        // MAX button → buy as many as affordable
        if (AMOUNTS[index] == -1) {
            for (int i = 0; i < remaining; i++) {
                int cost = base + per * (currentLevel + i);
                if (totalCost + cost > playerEssence) break;
                totalCost += cost;
                toAdd++;
            }

            if (toAdd == 0) {
                p.sendMessage(ChatColor.RED + "Not enough Essence!");
                return;
            }
        } else {
            toAdd = Math.min(AMOUNTS[index], remaining);
            for (int i = 0; i < toAdd; i++) {
                totalCost += base + per * (currentLevel + i);
            }

            if (playerEssence < totalCost) {
                p.sendMessage(ChatColor.RED + "Not enough Essence! Need " +
                        EssenceManager.formatAbbreviated(totalCost));
                return;
            }
        }

        // Deduct & apply
        EssenceManager.addEssence(p, -totalCost);
        EnchantUtil.setEnchantLevel(
                hoe,
                CustomEnchant.fromConfigKey(enchantKey),
                currentLevel + toAdd
        );

        // Update lore
        HoeManager.updateLore(hoe);

        // Put hoe back in hand
        p.getInventory().setItem(p.getInventory().getHeldItemSlot(), hoe);
        p.updateInventory();

        p.sendMessage(ChatColor.GREEN + "Upgraded "
                + sec.getString("display")
                + " by " + ChatColor.YELLOW + toAdd
                + ChatColor.GREEN + " levels for "
                + ChatColor.AQUA + EssenceManager.formatAbbreviated(totalCost)
                + ChatColor.GREEN + " Essence!");

        UpgradeSubmenuState.remove(p);
        Bukkit.getScheduler().runTaskLater(plugin, () -> UpgradeGui.open(p), 2L);
    }
}
