package com.example.harvesterhoe;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public class HoeManager {

    private static NamespacedKey HOE_KEY;
    private static NamespacedKey PRESTIGE_KEY;
    private static NamespacedKey PRESTIGE_XP_KEY;
    private static NamespacedKey LEVEL_KEY;
    private static NamespacedKey XP_KEY;
    private static NamespacedKey REBIRTH_KEY;
    private static NamespacedKey MAX_LEVEL_KEY;

    /* ================= INIT ================= */
    public static void init(JavaPlugin plugin) {
        HOE_KEY = new NamespacedKey(plugin, "harvester_hoe");
        PRESTIGE_KEY = new NamespacedKey(plugin, "hoe_prestige");
        PRESTIGE_XP_KEY = new NamespacedKey(plugin, "hoe_prestige_xp");
        LEVEL_KEY = new NamespacedKey(plugin, "farming_level");
        XP_KEY = new NamespacedKey(plugin, "farming_xp");
        REBIRTH_KEY = new NamespacedKey(plugin, "farming_rebirth");
        MAX_LEVEL_KEY = new NamespacedKey(plugin, "hoe_max_level");
    }

    public static boolean isCustomHoe(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer()
                .has(HOE_KEY, PersistentDataType.BYTE);
    }

    /* ================= PRESTIGE ================= */
    public static int getPrestige(ItemStack hoe) {
        if (!hoe.hasItemMeta()) return 0;
        return hoe.getItemMeta().getPersistentDataContainer()
                .getOrDefault(PRESTIGE_KEY, PersistentDataType.INTEGER, 0);
    }

    public static double getPrestigeXP(ItemStack hoe) {
        if (!hoe.hasItemMeta()) return 0D;
        return hoe.getItemMeta().getPersistentDataContainer()
                .getOrDefault(PRESTIGE_XP_KEY, PersistentDataType.DOUBLE, 0D);
    }

    public static void setPrestige(ItemStack hoe, int prestige) {
        ItemMeta meta = hoe.getItemMeta();
        meta.getPersistentDataContainer().set(PRESTIGE_KEY, PersistentDataType.INTEGER, prestige);
        hoe.setItemMeta(meta);
        updateLore(hoe);
    }

    public static void setPrestigeXP(ItemStack hoe, double xp) {
        ItemMeta meta = hoe.getItemMeta();
        meta.getPersistentDataContainer().set(PRESTIGE_XP_KEY, PersistentDataType.DOUBLE, xp);
        hoe.setItemMeta(meta);
        updateLore(hoe);
    }

    public static void resetPrestigeXP(ItemStack hoe) {
        setPrestigeXP(hoe, 0D);
    }

    /* ================= LEVEL / XP ================= */
    public static int getLevel(ItemStack hoe) {
        if (!hoe.hasItemMeta()) return 1;
        return hoe.getItemMeta().getPersistentDataContainer()
                .getOrDefault(LEVEL_KEY, PersistentDataType.INTEGER, 1);
    }

    public static void setLevel(ItemStack hoe, int level) {
        ItemMeta meta = hoe.getItemMeta();
        meta.getPersistentDataContainer().set(LEVEL_KEY, PersistentDataType.INTEGER, level);
        hoe.setItemMeta(meta);
    }

    public static double getXP(ItemStack hoe) {
        if (!hoe.hasItemMeta()) return 0;
        return hoe.getItemMeta().getPersistentDataContainer()
                .getOrDefault(XP_KEY, PersistentDataType.DOUBLE, 0D);
    }

    public static void setXP(ItemStack hoe, double xp) {
        ItemMeta meta = hoe.getItemMeta();
        meta.getPersistentDataContainer().set(XP_KEY, PersistentDataType.DOUBLE, xp);
        hoe.setItemMeta(meta);
    }

    public static void addFarmingXP(ItemStack hoe, double xp) {
        setXP(hoe, getXP(hoe) + xp);
    }

    public static double getXPNeeded(int level) {
        return 175 + (level - 1) * 50;
    }

    /* ================= REBIRTH ================= */
    public static int getRebirth(ItemStack hoe) {
        if (!hoe.hasItemMeta()) return 0;
        return hoe.getItemMeta().getPersistentDataContainer()
                .getOrDefault(REBIRTH_KEY, PersistentDataType.INTEGER, 0);
    }

    public static void setRebirth(ItemStack hoe, int rebirth) {
        ItemMeta meta = hoe.getItemMeta();
        meta.getPersistentDataContainer().set(REBIRTH_KEY, PersistentDataType.INTEGER, rebirth);
        hoe.setItemMeta(meta);
    }

    /* ================= MAX LEVEL ================= */
    public static int getMaxLevel(ItemStack hoe) {
        int base = HarvesterHoe.getInstance()
                .getConfig().getInt("levels.base-max-level", 100);

        if (!hoe.hasItemMeta()) return base;

        return hoe.getItemMeta().getPersistentDataContainer()
                .getOrDefault(MAX_LEVEL_KEY, PersistentDataType.INTEGER, base);
    }

    public static void setMaxLevel(ItemStack hoe, int level) {
        ItemMeta meta = hoe.getItemMeta();
        meta.getPersistentDataContainer().set(MAX_LEVEL_KEY, PersistentDataType.INTEGER, level);
        hoe.setItemMeta(meta);
    }

    /* ================= ENCHANTMENTS ================= */
    public static List<String> getEnchantments(ItemStack hoe) {
        List<String> enchants = new ArrayList<>();
        if (!hoe.hasItemMeta()) return enchants;

        for (CustomEnchant ce : CustomEnchant.values()) {
            int lvl = EnchantUtil.getEnchantLevel(hoe, ce);
            if (lvl > 0) {
                enchants.add(ce.color + ce.display + " " + lvl + "/" + ce.maxLevel);
            }
        }

        return enchants;
    }

    public static void addPrestigeXP(ItemStack hoe, double xp) {
        double current = getPrestigeXP(hoe); // Read from hoe's NBT or however you store it
        setPrestigeXP(hoe, current + xp);    // Write it back to NBT
        updateLore(hoe);                     // If you update the lore to show current prestige XP
    }

    public static void addFarmingXPAndCap(ItemStack hoe, double xp) {
        int level = getLevel(hoe);
        int maxLevel = getMaxLevel(hoe);
        double currentXP = getXP(hoe);

        currentXP += xp;

        // Cap XP at max level
        while (currentXP >= getXPNeeded(level) && level < maxLevel) {
            currentXP -= getXPNeeded(level);
            level++;
        }

        if (level >= maxLevel) {
            level = maxLevel;
            currentXP = getXPNeeded(maxLevel); // Cap XP at needed
        }

        setLevel(hoe, level);
        setXP(hoe, currentXP);

        // Update lore so player sees correct XP
        updateLore(hoe);
    }

    public static void addPrestigeXPAndCap(ItemStack hoe, double xp) {
        int prestigeLevel = getPrestige(hoe);
        double currentPrestigeXP = getPrestigeXP(hoe);

        // Get the XP needed for next prestige from config
        String key = "prestige.requirements.prestige" + (prestigeLevel + 1) + ".xp";
        double neededXP = 0;
        if (HarvesterHoe.getInstance().getConfig().contains(key)) {
            neededXP = HarvesterHoe.getInstance().getConfig().getDouble(key);
        }

        currentPrestigeXP += xp;

        if (neededXP > 0 && currentPrestigeXP > neededXP) {
            currentPrestigeXP = neededXP; // Cap prestige XP
        }

        setPrestigeXP(hoe, currentPrestigeXP);
        updateLore(hoe); // Update lore so it shows correct Prestige XP
    }

    /* ================= LORE ================= */
    public static void updateLore(ItemStack hoe) {
        if (!hoe.hasItemMeta()) return;

        ItemMeta meta = hoe.getItemMeta();
        List<String> lore = new ArrayList<>();
        HarvesterHoe plugin = HarvesterHoe.getInstance();

        int level = getLevel(hoe);
        int rebirth = getRebirth(hoe);
        int maxLevel = getMaxLevel(hoe);
        double xp = getXP(hoe);
        double xpNeeded = getXPNeeded(level);

        // Header
        lore.add(ChatColor.DARK_GRAY + "" + ChatColor.STRIKETHROUGH + "------------------------------");
        lore.add(ChatColor.GOLD + "" + ChatColor.BOLD + "Harvester Hoe");
        lore.add("");

        // Level / XP
        lore.add(ChatColor.AQUA + "Level: " + ChatColor.GREEN + level + ChatColor.GRAY + "/" + ChatColor.GREEN + maxLevel +
                ChatColor.AQUA + "  XP: " + ChatColor.GREEN + EssenceManager.formatAbbreviated(xp) +
                ChatColor.GRAY + "/" + ChatColor.GREEN + EssenceManager.formatAbbreviated(xpNeeded));

        // Rebirth / Prestige
        int prestige = getPrestige(hoe);
        double prestigeXP = getPrestigeXP(hoe);
        String nextPrestigeKey = "prestige.requirements.prestige" + (prestige + 1) + ".xp";
        double nextPrestigeXP = plugin.getConfig().contains(nextPrestigeKey)
                ? plugin.getConfig().getDouble(nextPrestigeKey) : 0;

        lore.add(ChatColor.LIGHT_PURPLE + "Rebirth: " + ChatColor.AQUA + rebirth +
                (nextPrestigeXP > 0 ? ChatColor.LIGHT_PURPLE + " | Prestige: " + ChatColor.AQUA + prestige +
                        ChatColor.GRAY + " (" + ChatColor.GREEN + EssenceManager.formatAbbreviated(prestigeXP) +
                        ChatColor.GRAY + "/" + ChatColor.GREEN + EssenceManager.formatAbbreviated(nextPrestigeXP) + ")" : ""));

        lore.add("");

        // Enchants
        List<String> enchants = getEnchantments(hoe);
        if (!enchants.isEmpty()) {
            lore.add(ChatColor.GRAY + "Enchants:");
            for (String enchant : enchants) {
                lore.add(enchant);
            }
            lore.add("");
        }

        // Footer / Info
        lore.add(ChatColor.GRAY + "" + ChatColor.STRIKETHROUGH + "------------------------------");
        lore.add(ChatColor.GRAY + "When in Main Hand:");
        lore.add(ChatColor.GREEN + "1 Attack Damage");
        lore.add(ChatColor.GREEN + "4 Attack Speed");
        lore.add(ChatColor.GRAY + "" + ChatColor.STRIKETHROUGH + "------------------------------");

        meta.setLore(lore);
        meta.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Harvester Hoe");
        hoe.setItemMeta(meta);
    }

    /* ================= CREATE BASE HOE ================= */
    public static ItemStack createBaseHoe(JavaPlugin plugin) {
        if (HOE_KEY == null) init(plugin);

        ItemStack hoe = new ItemStack(Material.DIAMOND_HOE);
        ItemMeta meta = hoe.getItemMeta();

        meta.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Harvester Hoe");
        meta.setUnbreakable(true);

        meta.getPersistentDataContainer().set(HOE_KEY, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(PRESTIGE_KEY, PersistentDataType.INTEGER, 0);
        meta.getPersistentDataContainer().set(PRESTIGE_XP_KEY, PersistentDataType.DOUBLE, 0D);
        meta.getPersistentDataContainer().set(LEVEL_KEY, PersistentDataType.INTEGER, 1);
        meta.getPersistentDataContainer().set(XP_KEY, PersistentDataType.DOUBLE, 0D);
        meta.getPersistentDataContainer().set(REBIRTH_KEY, PersistentDataType.INTEGER, 0);
        meta.getPersistentDataContainer().set(MAX_LEVEL_KEY, PersistentDataType.INTEGER,
                plugin.getConfig().getInt("levels.base-max-level", 100));

        hoe.setItemMeta(meta);
        updateLore(hoe);
        return hoe;
    }
}
