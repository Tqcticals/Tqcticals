package com.example.harvesterhoe;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PrestigeConfirmGui {

    public static final String TITLE =
            ChatColor.GOLD + "" + ChatColor.BOLD + "Confirm Prestige";

    private static final Map<UUID, ItemStack> PRESTIGE_HOE = new HashMap<>();

    public static void open(Player player, ItemStack hoe) {
        JavaPlugin plugin = JavaPlugin.getPlugin(HarvesterHoe.class);
        FileConfiguration cfg = plugin.getConfig();

        int prestige = HoeManager.getPrestige(hoe);
        double currentXP = HoeManager.getPrestigeXP(hoe);
        double requiredXP = cfg.getDouble(
                "prestige.requirements.prestige" + (prestige + 1) + ".xp",
                1000
        );

        Inventory inv = Bukkit.createInventory(null, 27, TITLE);

        /* === YES BUTTON === */
        ItemStack yes = new ItemStack(Material.LIME_CONCRETE);
        ItemMeta yesMeta = yes.getItemMeta();
        if (yesMeta != null) {
            yesMeta.setDisplayName(ChatColor.GREEN + "" + ChatColor.BOLD + "YES - Prestige");

            yesMeta.setLore(List.of(
                    ChatColor.GRAY + "Requirement:",
                    ChatColor.YELLOW + "XP: "
                            + ChatColor.AQUA + EssenceManager.formatAbbreviated(currentXP)
                            + ChatColor.GRAY + " / "
                            + ChatColor.GREEN + EssenceManager.formatAbbreviated(requiredXP),
                    "",
                    currentXP >= requiredXP
                            ? ChatColor.GREEN + "Click to confirm!"
                            : ChatColor.RED + "Not enough XP!"
            ));

            yes.setItemMeta(yesMeta);
        }

        /* === NO BUTTON === */
        ItemStack no = new ItemStack(Material.RED_CONCRETE);
        ItemMeta noMeta = no.getItemMeta();
        if (noMeta != null) {
            noMeta.setDisplayName(ChatColor.RED + "" + ChatColor.BOLD + "NO - Cancel");
            no.setItemMeta(noMeta);
        }

        inv.setItem(11, yes);
        inv.setItem(13, hoe.clone());
        inv.setItem(15, no);

        PRESTIGE_HOE.put(player.getUniqueId(), hoe);
        player.openInventory(inv);
    }

    public static boolean isConfirmTitle(String title) {
        return title != null && title.equals(TITLE);
    }

    public static ItemStack getHoe(Player player) {
        return PRESTIGE_HOE.get(player.getUniqueId());
    }

    public static void clear(Player player) {
        PRESTIGE_HOE.remove(player.getUniqueId());
    }
}
