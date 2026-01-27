package com.example.harvesterhoe.mining;

import com.example.harvesterhoe.BossBarUtil;
import com.example.harvesterhoe.EssenceManager;
import com.example.harvesterhoe.HarvesterHoe;
import com.example.harvesterhoe.HoeManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

public class MiningEvents implements Listener {
    private final MinerPickaxeManager pickaxeManager;

    private static final Map<Material, OreReward> REWARDS = new HashMap<>();
    static {
        REWARDS.put(Material.DEEPSLATE_DIAMOND_ORE, new OreReward(500, 500));
        REWARDS.put(Material.DEEPSLATE_EMERALD_ORE, new OreReward(300, 300));
        REWARDS.put(Material.DEEPSLATE_IRON_ORE, new OreReward(250, 250));
        REWARDS.put(Material.DEEPSLATE_GOLD_ORE, new OreReward(200, 200));
        REWARDS.put(Material.DEEPSLATE_COAL_ORE, new OreReward(150, 150));
        REWARDS.put(Material.DIAMOND_ORE, new OreReward(120, 120));
        REWARDS.put(Material.EMERALD_ORE, new OreReward(80, 80));
        REWARDS.put(Material.IRON_ORE, new OreReward(50, 50));
        REWARDS.put(Material.GOLD_ORE, new OreReward(30, 30));
        REWARDS.put(Material.COAL_ORE, new OreReward(20, 20));
        // Add more ores as needed!
    }

    public MiningEvents(MinerPickaxeManager pickaxeManager) {
        this.pickaxeManager = pickaxeManager;
    }

    public static ItemStack getHoeFromPlayer(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && HoeManager.isCustomHoe(item)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isMinerPickaxe(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(
                new NamespacedKey(HarvesterHoe.getInstance(), "miner_pickaxe"),
                PersistentDataType.INTEGER
        );
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        ItemStack pickaxeItem = player.getInventory().getItemInMainHand();

        if (!isMinerPickaxe(pickaxeItem)) return;

        Block block = event.getBlock();
        Material oreType = block.getType();
        OreReward reward = REWARDS.get(oreType);
        if (reward == null) return;

        MinerPickaxe pickaxe = pickaxeManager.getPickaxe(player);
        ItemStack hoe = getHoeFromPlayer(player);

        // =========================
        // 1. Get requirements for this ore from config section:
        // =========================
        ConfigurationSection req = HarvesterHoe.getInstance()
                .getConfig()
                .getConfigurationSection("mining-requirements." + oreType.name());

        int reqHoePrestige = req != null ? req.getInt("hoe-prestige", 0) : 0;
        int reqPickaxePrestige = req != null ? req.getInt("pickaxe-prestige", 0) : 0;

        int hoePrestige = (hoe != null) ? HoeManager.getPrestige(hoe) : 0;
        int pickaxePrestige = pickaxe.getPrestige();

        // =========================
        // 2. REQUIREMENT CHECK FIRST!
        // =========================
        if (hoePrestige < reqHoePrestige || pickaxePrestige < reqPickaxePrestige) {
            event.setCancelled(true); // Don't let them break the block at all!
            player.spigot().sendMessage(
                    net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                    new net.md_5.bungee.api.chat.TextComponent(
                            "§cRequires §eHoe Prestige " + reqHoePrestige +
                                    " §cand §ePickaxe Prestige " + reqPickaxePrestige
                    )
            );
            return;
        }

        // =========================
        // 3. Now do your normal mining logic
        // =========================

        event.setCancelled(true);
        event.setDropItems(false);
        event.setExpToDrop(0);

        Material brokenType = block.getType(); // the ore type before breaking
        long respawnDelay = 30; // in seconds, for example
        long respawnTime = System.currentTimeMillis() + (respawnDelay * 1000L);

        RegeneratingOre ore = new RegeneratingOre(block.getLocation(), brokenType, respawnTime);
        HarvesterHoe.getInstance().oreManager.addOre(ore);
        block.setType(Material.BEDROCK);

        Bukkit.getScheduler().runTaskLater(HarvesterHoe.getInstance(), () -> {
            block.setType(brokenType);
            HarvesterHoe.getInstance().oreManager.removeOre(ore);
        }, respawnDelay * 20L);

        // ...rest of your rewards, procs, XP/essence logic goes here...
        int fortune = pickaxe.getUpgradeLevel("fortune");
        int essenceFinder = pickaxe.getUpgradeLevel("essencefinder");
        int luckyStrike = pickaxe.getUpgradeLevel("luckystrike");
        int moneyPouch = pickaxe.getUpgradeLevel("moneypouch");

        int totalEssence = reward.baseEssence;
        int xpBooster = pickaxe.getUpgradeLevel("xpbooster");
        int totalXP = reward.baseXP;
        if (xpBooster > 0) {
            totalXP = (int) Math.round(totalXP * (1 + (xpBooster * 0.10)));
// Mining Pet XP Boost
            com.example.harvesterhoe.pets.PetType equippedPet = com.example.harvesterhoe.pets.PetManager.getEquippedPet(player);
            if (equippedPet != null && equippedPet.getCategory() == com.example.harvesterhoe.pets.PetType.PetCategory.MINING) {
                double petBoost = com.example.harvesterhoe.pets.PetManager.getTotalXpBoost(player, equippedPet);
                totalXP = (int) Math.round(totalXP * (1 + petBoost));
            }
        }





        if (fortune > 0) {
            totalEssence = (int)Math.round(totalEssence * (1 + (fortune * 0.3)));
        }

        boolean efProc = false;
        if (essenceFinder > 0 && Math.random() < MinerPickaxeManager.getProcChance("essencefinder", essenceFinder)) {
            totalEssence += essenceFinder * 10;
            efProc = true;
        }

        boolean lsProc = false;
        if (luckyStrike > 0 && Math.random() < MinerPickaxeManager.getProcChance("luckystrike", luckyStrike)) {
            totalEssence *= 2;
            lsProc = true;
        }

        boolean mpProc = false;
        double money = 0;
        if (moneyPouch > 0 && Math.random() < MinerPickaxeManager.getProcChance("moneypouch", moneyPouch)) {
            money = Math.random() * (100_000 * moneyPouch);
            if (HarvesterHoe.getInstance().getEconomy() != null) {
                HarvesterHoe.getInstance().getEconomy().depositPlayer(player, money);
            }
            mpProc = true;
        }

        // Pickaxe XP (leveling)
        pickaxe.setXP(pickaxe.getXP() + totalXP);
        while (true) {
            int level = pickaxe.getLevel();
            int needed = MinerPickaxeManager.getXPNeededForLevel(level);
            if (pickaxe.getXP() < needed) break;

            pickaxe.setXP(pickaxe.getXP() - needed);
            pickaxe.setLevel(level + 1);
            player.sendMessage("§b⛏ Pickaxe leveled up to §e" + (level + 1));
        }

        updatePickaxeLore(player, pickaxeItem, pickaxe);

        // Hoe XP + Bossbar
        if (hoe != null) {
            HoeManager.addFarmingXPAndCap(hoe, reward.baseXP);
            BossBarUtil.setXPBar(
                    player,
                    HoeManager.getLevel(hoe),
                    HoeManager.getXP(hoe),
                    HoeManager.getXPNeeded(HoeManager.getLevel(hoe)),
                    HoeManager.getRebirth(hoe)
            );
        }

        // --- Pet Essence Boost (MINING ONLY PETS) ---
        com.example.harvesterhoe.pets.PetType equippedPet = com.example.harvesterhoe.pets.PetManager.getEquippedPet(player);
        if (equippedPet != null
                && equippedPet.getCategory() == com.example.harvesterhoe.pets.PetType.PetCategory.MINING
                && equippedPet.getBoostType() == com.example.harvesterhoe.pets.PetBoostType.ESSENCE) {

            double petEssenceBoost = com.example.harvesterhoe.pets.PetManager.getTotalEssenceBoost(player, equippedPet);
            if (petEssenceBoost > 0) {
                totalEssence = (int)Math.round(totalEssence * (1 + petEssenceBoost));
            }
        }


        // Essence + ActionBar
        EssenceManager.addEssence(player, totalEssence);

        StringBuilder ab = new StringBuilder("§b+" + totalXP + " XP §7| §d+" + totalEssence + " Essence");
        if (efProc) ab.append(" §a[Essence Finder]");
        if (lsProc) ab.append(" §e[Lucky Strike]");
        if (mpProc) ab.append(" §6[Money Pouch +$" + String.format("%,.0f", money) + "]");

        player.spigot().sendMessage(
                net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                new net.md_5.bungee.api.chat.TextComponent(ab.toString())
        );
    }


    private void updatePickaxeLore(Player player, ItemStack item, MinerPickaxe pickaxe) {
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§b⛏ Miner Pickaxe");
        meta.setLore(MinerPickaxeManager.getLoreFor(player));
        meta.setUnbreakable(true);
        item.setItemMeta(meta);
        player.getInventory().setItemInMainHand(item);
    }
}
