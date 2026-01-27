package com.example.harvesterhoe.mining;

import com.example.harvesterhoe.HarvesterHoe;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class MinerPickaxeManager {

    private final Map<UUID, MinerPickaxe> pickaxes = new HashMap<>();

    public MinerPickaxe getPickaxe(Player player) {
        return pickaxes.computeIfAbsent(player.getUniqueId(), MinerPickaxe::new);
    }

    /* ===============================
       PICKAXE ITEM CREATION
       =============================== */

    public static ItemStack createBasePickaxe(JavaPlugin plugin) {
        ItemStack pickaxe = new ItemStack(Material.DIAMOND_PICKAXE);
        ItemMeta meta = pickaxe.getItemMeta();

        meta.setDisplayName("§b⛏ Miner Pickaxe");
        meta.setUnbreakable(true);

        // Mark as miner pickaxe
        meta.getPersistentDataContainer().set(
                new NamespacedKey(plugin, "miner_pickaxe"),
                PersistentDataType.INTEGER,
                1
        );

        // Default lore (will update dynamically later)
        meta.setLore(List.of(
                "§7A powerful mining tool",
                "",
                "§bPickaxe Level: §f1",
                "§6XP: §f0§7/§f1000",
                "",
                "§dPickaxe Prestige: §f0",
                "§7----------------------------",
                "§e§lENCHANTS:",
                "§aFortune §7[§f0§7/§f100§7] §8| §6Next: §e100",
                "§bEfficiency §7[§f0§7/§f100§7] §8| §6Next: §e100",
                "",
                "§7Right-click to open menu"
        ));

        pickaxe.setItemMeta(meta);
        return pickaxe;
    }

    /* ===============================
       PICKAXE LEVELING (NOT PRESTIGE)
       =============================== */

    public void resetAllPickaxes() {
        pickaxes.clear(); // This will wipe the in-memory pickaxe data
        // Optionally also delete the pickaxes.yml file for a full wipe
        File file = new File(HarvesterHoe.getInstance().getDataFolder(), "pickaxes.yml");
        if (file.exists()) file.delete();
    }


    public static int getXPNeededForLevel(int level) {
        var config = HarvesterHoe.getInstance().getConfig();
        String path = "pickaxe-prestige.levels." + level;

        if (config.contains(path)) {
            return config.getInt(path);
        }

        int base = config.getInt("pickaxe-prestige.base-xp", 1000);
        int increment = config.getInt("pickaxe-prestige.increment-xp", 2000);
        return base + (increment * (level - 1));
    }

    public static int getMaxLevelBeforePrestige() {
        return HarvesterHoe.getInstance()
                .getConfig()
                .getInt("pickaxe-prestige.max-level", 100);
    }

    /* ===============================
       PICKAXE PRESTIGE XP
       =============================== */

    public static int getPrestigeXPNeeded(int prestigeLevel) {
        var config = HarvesterHoe.getInstance().getConfig();
        String path = "pickaxe-prestige.levels." + prestigeLevel;

        if (config.contains(path)) {
            return config.getInt(path);
        }

        int base = config.getInt("pickaxe-prestige.base-xp", 1000);
        int increment = config.getInt("pickaxe-prestige.increment-xp", 2000);
        return base + (increment * (prestigeLevel - 1));
    }

    /* ===============================
       ENCHANT HELPERS
       =============================== */

    public static double getProcChance(String enchant, int level) {
        var config = HarvesterHoe.getInstance().getConfig();
        String root = "pickaxe-enchants." + enchant + ".";
        double base = config.getDouble(root + "base", 0.0);
        double perLevel = config.getDouble(root + "per_level", 0.0);
        return base + (perLevel * level);
    }

    public static int getInt(String enchant, String path, int def) {
        return HarvesterHoe.getInstance()
                .getConfig()
                .getInt("pickaxe-enchants." + enchant + "." + path, def);
    }

    public static double getDouble(String enchant, String path, double def) {
        return HarvesterHoe.getInstance()
                .getConfig()
                .getDouble("pickaxe-enchants." + enchant + "." + path, def);
    }

    /* ===============================
       LORE
       =============================== */

    public static List<String> getLoreFor(Player player) {
        MinerPickaxe pickaxe =
                HarvesterHoe.getInstance()
                        .getMinerPickaxeManager()
                        .getPickaxe(player);

        int level = pickaxe.getLevel();
        int xp = pickaxe.getXP();
        int xpNeeded = getXPNeededForLevel(level);
        int prestige = pickaxe.getPrestige();

        List<String> lore = new ArrayList<>();
        lore.add("§7A powerful mining tool");
        lore.add("");
        lore.add("§bPickaxe Level: §f" + level);
        lore.add("§6XP: §f" + xp + "§7/§f" + xpNeeded);
        lore.add("");
        lore.add("§dPickaxe Prestige: §f" + prestige);
        lore.add("§7----------------------------");
        lore.add("§e§lENCHANTS:");

        String[] enchants = {
                "fortune", "efficiency", "essencefinder",
                "moneypouch", "luckystrike", "xpbooster"
        };

        for (String ench : enchants) {
            int enchLevel = pickaxe.getUpgradeLevel(ench);
            int enchMax = getInt(ench, "max-level", 100);
            double baseCost = getDouble(ench, "cost.base", 100.0);
            double perLevel = getDouble(ench, "cost.per-level", 100.0);
            double nextPrice = baseCost + perLevel * enchLevel;

            String display = getEnchantDisplayName(ench);

            if (ench.equals("xpbooster")) {
                double percent = enchLevel *
                        HarvesterHoe.getInstance()
                                .getConfig()
                                .getDouble("pickaxe-enchants.xpbooster.per-level-percent", 5.0);

                lore.add(display + " §7[§f" + enchLevel + "§7/§f" + enchMax +
                        "§7] §8| §b+" + percent + "% XP §8| §6Next: §e" + (int) nextPrice);
            } else {
                lore.add(display + " §7[§f" + enchLevel + "§7/§f" + enchMax +
                        "§7] §8| §6Next: §e" + (int) nextPrice);
            }
        }

        lore.add("");
        lore.add("§7Right-click to open menu");
        return lore;
    }

    private static String getEnchantDisplayName(String key) {
        return switch (key) {
            case "fortune" -> "§aFortune";
            case "efficiency" -> "§bEfficiency";
            case "essencefinder" -> "§dEssence Finder";
            case "moneypouch" -> "§6Money Pouch";
            case "luckystrike" -> "§eLucky Strike";
            case "xpbooster" -> "§3XP Booster";
            default -> "§f" + capitalize(key);
        };
    }

    /* ===============================
       SAVE / LOAD
       =============================== */

    public void saveAllPickaxes() {
        File file = new File(HarvesterHoe.getInstance().getDataFolder(), "pickaxes.yml");
        YamlConfiguration config = new YamlConfiguration();

        for (Map.Entry<UUID, MinerPickaxe> entry : pickaxes.entrySet()) {
            UUID uuid = entry.getKey();
            MinerPickaxe pickaxe = entry.getValue();

            String key = uuid.toString();
            config.set(key + ".level", pickaxe.getLevel());
            config.set(key + ".xp", pickaxe.getXP());
            config.set(key + ".prestige", pickaxe.getPrestige());
            config.set(key + ".prestigeXP", pickaxe.getPrestigeXP());

            for (Map.Entry<String, Integer> upg : pickaxe.getUpgrades().entrySet()) {
                config.set(key + ".upgrades." + upg.getKey(), upg.getValue());
            }
        }

        try {
            config.save(file);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void loadAllPickaxes() {
        File file = new File(HarvesterHoe.getInstance().getDataFolder(), "pickaxes.yml");
        if (!file.exists()) return;

        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

        for (String key : config.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                MinerPickaxe pickaxe = new MinerPickaxe(uuid);

                pickaxe.setLevel(config.getInt(key + ".level", 1));
                pickaxe.setXP(config.getInt(key + ".xp", 0));
                pickaxe.setPrestige(config.getInt(key + ".prestige", 0));
                pickaxe.setPrestigeXP(config.getInt(key + ".prestigeXP", 0));

                ConfigurationSection sec = config.getConfigurationSection(key + ".upgrades");
                if (sec != null) {
                    for (String ench : sec.getKeys(false)) {
                        pickaxe.setUpgradeLevel(ench, sec.getInt(ench, 0));
                    }
                }

                pickaxes.put(uuid, pickaxe);
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
    }

    private static String capitalize(String s) {
        return s == null || s.isEmpty() ? s : s.substring(0, 1).toUpperCase() + s.substring(1);
    }
}
