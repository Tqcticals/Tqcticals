package com.example.harvesterhoe;

import com.example.harvesterhoe.essencegen.GiveEssenceGenCommand;
import com.example.harvesterhoe.farmingmobs.FarmingMobMythicListener;
import com.example.harvesterhoe.farmingmobs.FarmingMobTracker;
import com.example.harvesterhoe.mining.*;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import com.example.harvesterhoe.essencegen.EssenceGeneratorManager;

import java.io.File;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static com.example.harvesterhoe.HoeManager.*;

public class HarvesterHoe extends JavaPlugin {

    private static HarvesterHoe instance;

    public static final java.util.Map<java.util.UUID, String> pendingMobType = new java.util.concurrent.ConcurrentHashMap<>();


    public RegeneratingOreManager oreManager;

    public static HarvesterHoe getInstance() {
        return instance;
    }

    private final Set<UUID> autoprestigeEnabled = new HashSet<>();
    public boolean isAutoprestige(Player player) {
        return autoprestigeEnabled.contains(player.getUniqueId());
    }
    public void setAutoprestige(Player player, boolean enabled) {
        if (enabled) autoprestigeEnabled.add(player.getUniqueId());
        else autoprestigeEnabled.remove(player.getUniqueId());
    }

    private MinerPickaxeManager minerPickaxeManager;

    private Economy econ;
    public static double getPrestigeXPNeeded(int nextPrestigeLevel) {
        // Replace HarvesterHoe.getInstance() with your main class instance if different
        String key = "prestige.requirements.prestige" + nextPrestigeLevel + ".xp";
        if (HarvesterHoe.getInstance().getConfig().contains(key)) {
            return HarvesterHoe.getInstance().getConfig().getDouble(key);
        }
        // Fallback: set a high value if config entry missing
        return Double.MAX_VALUE;
    }

    public FileConfiguration getDataConfig() {
        File file = new File(getDataFolder(), "data.yml");
        if (!file.exists()) {
            try {
                file.getParentFile().mkdirs();
                file.createNewFile();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return YamlConfiguration.loadConfiguration(file);
    }
    public static void addPrestigeXP(ItemStack hoe, double amount) {
        double currentXP = getPrestigeXP(hoe);
        int prestige = getPrestige(hoe);
        double needed = getPrestigeXPNeeded(prestige + 1); // Assumes you have this, or similar

        double newXP = Math.min(currentXP + amount, needed);

        setPrestigeXP(hoe, newXP); // Your code should store the new value
        updateLore(hoe); // Updates the lore with new values
    }
    public MinerPickaxeManager getMinerPickaxeManager() {
        return minerPickaxeManager;
    }
    public static MinerPickaxeManager getMinerPickaxeManagerStatic() {
        return getInstance().minerPickaxeManager;
    }

    public void savePlayerData(Player player, ItemStack hoe) {
        File file = new File(getDataFolder(), "data.yml");
        FileConfiguration data = YamlConfiguration.loadConfiguration(file);
        String path = "players." + player.getUniqueId();
        data.set(path + ".name", player.getName());
        data.set(path + ".rebirth", HoeManager.getRebirth(hoe));
        data.set(path + ".level", HoeManager.getLevel(hoe));
        data.set(path + ".xp", HoeManager.getXP(hoe));
        data.set(path + ".essence", EssenceManager.getEssence(player));
        // ...add any other fields you need
        try {
            data.save(file);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    // Reward crop from actual blocks
    public void rewardCrop(Player player, Material mat, boolean fromCommand) {
        ItemStack hoe = player.getInventory().getItemInMainHand();
        if (!HoeManager.isCustomHoe(hoe)) {
            if (fromCommand) player.sendMessage("§cYou must be holding your Harvester Hoe.");
            return;
        }

        ConfigurationSection sec = HarvesterHoe.getInstance().getConfig().getConfigurationSection("crop-drops." + mat.name().toLowerCase());
        if (sec == null && mat.name().toLowerCase().endsWith("s"))
            sec = HarvesterHoe.getInstance().getConfig().getConfigurationSection("crop-drops." + mat.name().toLowerCase().substring(0, mat.name().length() - 1));

        if (sec == null) {
            if (fromCommand) player.sendMessage("§cUnknown crop type: §f" + mat.name());
            return;
        }

        int min = sec.getInt("min");
        int max = sec.getInt("max");
        double essence = sec.getDouble("essence");
        double money = sec.getDouble("money");
        double xp = sec.getDouble("xp");
        int requiredPrestige = sec.getInt("min-prestige", 0);
        int hoePrestige = HoeManager.getPrestige(hoe);

        if (hoePrestige < requiredPrestige) {
            player.spigot().sendMessage(
                    net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                    new net.md_5.bungee.api.chat.TextComponent(
                            ChatColor.RED + "You need Prestige " + requiredPrestige + " to farm this crop!"
                    )
            );
            return;
        }


        int fortune = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.FORTUNE);
        int amount = min + new Random().nextInt(max - min + 1);
        amount += Math.floor(fortune * HarvesterHoe.getInstance().getConfig().getDouble("enchants.fortune.effects.bonus-per-level", 0.0));
        amount = Math.max(1, amount);

        double totalEssence = essence * amount;
        double totalMoney = money * amount;

// ===== GET PET =====
        com.example.harvesterhoe.pets.PetType equippedPet =
                com.example.harvesterhoe.pets.PetManager.getEquippedPet(player);

// ===== ESSENCE PET BOOST (FIX) =====
        if (equippedPet != null &&
                equippedPet.getBoostType() == com.example.harvesterhoe.pets.PetBoostType.ESSENCE) {
            double petEssenceBoost =
                    com.example.harvesterhoe.pets.PetManager.getTotalEssenceBoost(player, equippedPet);
            totalEssence = Math.round(totalEssence * (1 + petEssenceBoost));
        }

// ===== XP PET BOOST (UNCHANGED) =====
        double petXpBoost = 1.0;
        if (equippedPet != null) {
            petXpBoost += com.example.harvesterhoe.pets.PetManager
                    .getTotalXpBoost(player, equippedPet);
        }
        double totalXP = xp * amount * petXpBoost;

        com.example.harvesterhoe.pets.PetType pet = com.example.harvesterhoe.pets.PetManager.getEquippedPet(player);
        if (pet != null) {
            com.example.harvesterhoe.pets.PetManager.addXp(player, pet, totalXP);
        }

        HoeManager.addFarmingXPAndCap(hoe, totalXP);
        HarvesterHoe.addPrestigeXP(hoe, totalXP);
        double neededPrestigeXP = HarvesterHoe.getPrestigeXPNeeded(HoeManager.getPrestige(hoe) + 1);
// Autoprestige logic (identical to block break)
        if (HarvesterHoe.getInstance().isAutoprestige(player)) {
            double currentPrestigeXP = HoeManager.getPrestigeXP(hoe);
            if (currentPrestigeXP >= neededPrestigeXP) {
                HoePrestigeCommand.prestigeHoe(player, hoe, HarvesterHoe.getInstance().getEconomy(), HarvesterHoe.getInstance());
                HoeManager.setPrestigeXP(hoe, 0D); // reset after prestige
            }
        }

        HoeListener listener = new HoeListener(this, econ);
        listener.handleHarvest(
                player,
                hoe,
                mat,
                player.getLocation().getBlock() // fake block
        );


        HoeManager.updateLore(hoe);
        player.getInventory().setItemInMainHand(hoe);
        BossBarUtil.setXPBar(
                player,
                HoeManager.getLevel(hoe),
                HoeManager.getXP(hoe),
                HoeManager.getXPNeeded(HoeManager.getLevel(hoe)),
                HoeManager.getRebirth(hoe)
        );

        if (fromCommand) {
            HoeListener.sendActionBar(player,
                    ChatColor.YELLOW + "Prestige XP: "
                            + ChatColor.AQUA + EssenceManager.formatAbbreviated(HoeManager.getPrestigeXP(hoe))
                            + ChatColor.GRAY + " / "
                            + ChatColor.GREEN + EssenceManager.formatAbbreviated(neededPrestigeXP)
            );
        }
    }

    // Reward crop from "fake" crops (e.g., commands)
    public void rewardForFakeCrop(Player player, String cropName, boolean fromCommand) {
        String key = cropName.split("\\[")[0].toLowerCase();

        ConfigurationSection sec = HarvesterHoe.getInstance().getConfig().getConfigurationSection("crop-drops." + key);
        if (sec == null) {
            if (fromCommand) player.sendMessage("§cUnknown crop type: §f" + key);
            return;
        }

        ItemStack hoe = player.getInventory().getItemInMainHand();
        if (!HoeManager.isCustomHoe(hoe)) {
            if (fromCommand) player.sendMessage("§cYou must be holding your Harvester Hoe.");
            return;
        }

        int min = sec.getInt("min");
        int max = sec.getInt("max");
        double essence = sec.getDouble("essence");
        double money = sec.getDouble("money");
        double xp = sec.getDouble("xp");
        int requiredPrestige = sec.getInt("min-prestige", 0);
        int hoePrestige = HoeManager.getPrestige(hoe);

        if (hoePrestige < requiredPrestige) {
            player.spigot().sendMessage(
                    net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                    new net.md_5.bungee.api.chat.TextComponent(
                            ChatColor.RED + "You need Prestige " + requiredPrestige + " to farm this crop!"
                    )
            );
            return;
        }

        int fortune = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.FORTUNE);
        int autosell = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.AUTOSELL);

        int amount = min + new Random().nextInt(max - min + 1);
        amount += Math.floor(fortune * HarvesterHoe.getInstance().getConfig().getDouble("enchants.fortune.effects.bonus-per-level", 0.0));
        amount = Math.max(1, amount);

        double totalEssence = essence * amount;
        double totalMoney = money * amount;

// ===== GET PET =====
        com.example.harvesterhoe.pets.PetType equippedPet =
                com.example.harvesterhoe.pets.PetManager.getEquippedPet(player);

// ===== ESSENCE PET BOOST (FIX) =====
        if (equippedPet != null &&
                equippedPet.getBoostType() == com.example.harvesterhoe.pets.PetBoostType.ESSENCE) {
            double petEssenceBoost =
                    com.example.harvesterhoe.pets.PetManager.getTotalEssenceBoost(player, equippedPet);
            totalEssence = Math.round(totalEssence * (1 + petEssenceBoost));
        }

// ===== XP PET BOOST (UNCHANGED) =====
        double petXpBoost = 1.0;
        if (equippedPet != null) {
            petXpBoost += com.example.harvesterhoe.pets.PetManager
                    .getTotalXpBoost(player, equippedPet);
        }
        double totalXP = xp * amount * petXpBoost;

        if (equippedPet != null) {
            com.example.harvesterhoe.pets.PetManager.addXp(player, equippedPet, totalXP);
        }

        HoeManager.addFarmingXPAndCap(hoe, totalXP);
        HarvesterHoe.addPrestigeXP(hoe, totalXP);
        double neededPrestigeXP = HarvesterHoe.getPrestigeXPNeeded(HoeManager.getPrestige(hoe) + 1);
// Autoprestige logic (identical to block break)
        if (HarvesterHoe.getInstance().isAutoprestige(player)) {
            double currentPrestigeXP = HoeManager.getPrestigeXP(hoe);
            if (currentPrestigeXP >= neededPrestigeXP) {
                HoePrestigeCommand.prestigeHoe(player, hoe, HarvesterHoe.getInstance().getEconomy(), HarvesterHoe.getInstance());
                HoeManager.setPrestigeXP(hoe, 0D); // reset after prestige
            }
        }

        // ==== ENCHANT PROC LOGIC (must be BEFORE payout) ====
        int procBooster = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.ENCHANT_PROC_BOOSTER);
        double procMult = 1.0 + (procBooster * 0.001);

        double essenceAfterCrops = HoeListener.handleProcEnchantStatic(HarvesterHoe.getInstance(), "crops_booster", CustomEnchant.CROPS_BOOSTER, hoe, player, procMult, totalEssence, amount);
        double essenceAfterEssence = HoeListener.handleProcEnchantStatic(HarvesterHoe.getInstance(), "essence_finder", CustomEnchant.ESSENCE_FINDER, hoe, player, procMult, essenceAfterCrops, amount);
        double essenceFinal = HoeListener.handleProcEnchantStatic(HarvesterHoe.getInstance(), "airstrike", CustomEnchant.AIRSTRIKE, hoe, player, procMult, essenceAfterEssence, amount);

        HoeListener.handleKeyFinderStatic(HarvesterHoe.getInstance(), hoe, player, procMult);

        // ==== PAYOUT with the proc-boosted essence value ====
        if (autosell > 0) {
            HoeListener.queueAutosell(player, essenceFinal, totalMoney, amount);
        } else {
            getEconomy().depositPlayer(player, totalMoney);
            EssenceManager.addEssence(player, essenceFinal);
        }

        HoeManager.updateLore(hoe);
        player.getInventory().setItemInMainHand(hoe);
        BossBarUtil.setXPBar(
                player,
                HoeManager.getLevel(hoe),
                HoeManager.getXP(hoe),
                HoeManager.getXPNeeded(HoeManager.getLevel(hoe)),
                HoeManager.getRebirth(hoe)
        );

        HoeListener.sendActionBar(player,
                "§a+§b" + String.format("%.1f", totalXP) + " XP §7| §6$" + String.format("%.1f", totalMoney) + " §7| §d" + String.format("%.1f", essenceFinal) + " Essence"
        );

// Farming Mob Spawn (for fake crops)
        if (!FarmingMobTracker.hasMob(player.getUniqueId())) {
            // Rarity chances (use your values, or tweak)
            double chanceMythic = 0.000002;
            double chanceElite  = 0.00001;
            double chanceCommon = 0.0014;

            double r = Math.random();
            String mobType = null;
            String title = null;

            if (r < chanceMythic) {
                mobType = "FarmingZombieMythic";
                title = ChatColor.LIGHT_PURPLE + "⚠ Mythic Farming Mob Spawned!";
            } else if (r < chanceMythic + chanceElite) {
                mobType = "FarmingZombieElite";
                title = ChatColor.AQUA + "⚠ Elite Farming Mob Spawned!";
            } else if (r < chanceMythic + chanceElite + chanceCommon) {
                mobType = "FarmingZombie";
                title = ChatColor.RED + "⚠ Farming Mob Spawned!";
            }

            if (mobType != null) {
                Location loc = player.getLocation().add(0.5, 1, 0.5); // Use actual harvest/fake crop loc if available!

                // Mark player as pending for mob spawn
                HarvesterHoe.pendingMobType.put(player.getUniqueId(), mobType);

                String cmd =
                        "mm mobs spawn " + mobType + " 1 " +
                                loc.getWorld().getName() + "," +
                                loc.getX() + "," +
                                loc.getY() + "," +
                                loc.getZ() + "," +
                                loc.getYaw() + "," +
                                loc.getPitch();

                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);

                // Title/sound feedback
                player.sendTitle(
                        title,
                        ChatColor.YELLOW + "Kill it for bonus rewards!",
                        10, 40, 10
                );
                player.playSound(
                        player.getLocation(),
                        Sound.ENTITY_WITHER_SPAWN,
                        1.0f,
                        1.0f
                );
            }
        }

    }



    @Override
    public void onEnable() {
        instance = this;

        if (!setupEconomy()) {
            getLogger().severe("Vault not found, disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }


        Bukkit.getPluginManager().registerEvents(
                new com.example.harvesterhoe.essencegen.EssenceGeneratorListener(), this
        );

        Bukkit.getScheduler().runTaskTimer(
                this,
                com.example.harvesterhoe.essencegen.EssenceGeneratorManager::payoutAll,
                20L * 30,
                20L * 30
        );

        com.example.harvesterhoe.essencegen.EssenceGeneratorManager.loadAll();



        oreManager = new RegeneratingOreManager(this);
        oreManager.loadOres();

        saveDefaultConfig();
        reloadGuiConfig(); // Load gui.yml
        EssenceManager.setup(this);
        HoeManager.init(this);
        LevelManager.init(this);
        com.example.harvesterhoe.pets.PetManager.setup();
        com.example.harvesterhoe.pets.PetManager.load();

        this.getCommand("hoeadmin").setExecutor(new HoeAdminCommand());
        if (getCommand("givehoe") != null) getCommand("givehoe").setExecutor(new HoeCommand(this));
        if (getCommand("essence") != null) getCommand("essence").setExecutor(new EssenceCommand());
        if (getCommand("essencetop") != null) getCommand("essencetop").setExecutor(new EssenceTopCommand());
        this.getCommand("givehoe").setExecutor(new com.example.harvesterhoe.AdminGiveHoeCommand(this));

        Bukkit.getPluginManager().registerEvents(new FarmingMobMythicListener(), this);

        minerPickaxeManager = new MinerPickaxeManager();
        minerPickaxeManager.loadAllPickaxes();

        // Register events/commands that need it, using this instance!
        getCommand("givepickaxe").setExecutor(new GivePickaxeCommand(this));
        getServer().getPluginManager().registerEvents(new com.example.harvesterhoe.mining.MiningInteractListener(), this);
        getServer().getPluginManager().registerEvents(new MiningEvents(minerPickaxeManager), this);

        Bukkit.getPluginManager().registerEvents(new LevelListener(), this);
        HoeListener hoeListener = new HoeListener(this, econ);
        getServer().getPluginManager().registerEvents(hoeListener, this);
        getServer().getPluginManager().registerEvents(new SweetBerryProtectionListener(), this);
        getCommand("hoeprestige").setExecutor(new HoePrestigeCommand());
        getCommand("pet")   .setExecutor(new com.example.harvesterhoe.pets.PetCommand());
        getCommand("petgive").setExecutor(new com.example.harvesterhoe.pets.PetGiveCommand());
        getServer().getPluginManager().registerEvents(new com.example.harvesterhoe.GuiListener(), this);
        getCommand("pet").setExecutor(new com.example.harvesterhoe.pets.PetCommand());
        getServer().getPluginManager().registerEvents(new com.example.harvesterhoe.pets.PetShopGui(), this);
        getCommand("petshopreset").setExecutor(new com.example.harvesterhoe.commands.PetShopResetCommand());
        this.getCommand("givecropxp").setExecutor(new GiveCropXPCommand(this));
        getCommand("givepickaxe").setExecutor(new GivePickaxeCommand(this));
        getServer().getPluginManager().registerEvents(new PickaxeUpgradeSubmenuHandler(), this);
        getCommand("resetpickaxe").setExecutor(new com.example.harvesterhoe.commands.ResetPickaxeCommand());
        getCommand("pets").setExecutor(new com.example.harvesterhoe.pets.PetCommand());
        this.getCommand("giveessencegen").setExecutor(new com.example.harvesterhoe.essencegen.GiveEssenceGenCommand());
        getServer().getPluginManager().registerEvents(new com.example.harvesterhoe.essencegen.EssenceGeneratorGuiListener(), this);


        saveDefaultConfig();
        com.example.harvesterhoe.pets.PetShopGui.loadPrices(getConfig());  // <-- ADD THIS LINE
        reloadGuiConfig(); // Load gui.yml

        // In your main plugin or a separate command class:
        getCommand("petshop").setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            com.example.harvesterhoe.pets.PetShopGui.open(p);
            return true;
        });




        Bukkit.getScheduler().runTaskTimer(
                this,
                () -> EssenceGeneratorManager.tickAllGenerators(),
                20L, 20L
        );

        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new EssencePlaceholder(this).register();
            new HarvesterHoeExpansion(this).register();
            new HarvesterHoeLeaderboardExpansion(this).register();
        }

        // ======= Load regrowing crops and schedule them =======
        File file = new File(getDataFolder(), "regrowing_crops.yml");
        if (file.exists()) {
            FileConfiguration config = YamlConfiguration.loadConfiguration(file);
            if (config.contains("crops")) {
                for (String key : config.getConfigurationSection("crops").getKeys(false)) {
                    String worldName = config.getString("crops." + key + ".world");
                    World world = getServer().getWorld(worldName);
                    int x = config.getInt("crops." + key + ".x");
                    int y = config.getInt("crops." + key + ".y");
                    int z = config.getInt("crops." + key + ".z");
                    org.bukkit.Material cropType = org.bukkit.Material.valueOf(config.getString("crops." + key + ".crop"));
                    long regrowAt = config.getLong("crops." + key + ".regrowAt");
                    org.bukkit.Location loc = new org.bukkit.Location(world, x, y, z);

                    long delay = regrowAt - System.currentTimeMillis();
                    if (delay < 0) delay = 0;
                    // Schedule regrow task
                    Bukkit.getScheduler().runTaskLater(this, () -> {
                        hoeListener.regrowCrop(world.getBlockAt(loc), cropType);
                        HoeListener.regrowingCrops.removeIf(r -> r.getLocation().equals(loc));
                    }, delay / 50L);

                    HoeListener.regrowingCrops.add(new RegrowingCrop(loc, cropType, regrowAt));
                }
            }
            file.delete();
        }

        getLogger().info("HarvesterHoe enabled");
    }

    @Override
    public void onDisable() {
        // ===== CRITICAL: remove ALL bossbars on reload =====
        BossBarUtil.clearAll();
        EssenceGeneratorManager.saveAll();

        EssenceManager.saveBalances();
        com.example.harvesterhoe.pets.PetManager.save();
        if (minerPickaxeManager != null) minerPickaxeManager.saveAllPickaxes();
        // ======= Save regrowing crops =======
        File file = new File(getDataFolder(), "regrowing_crops.yml");
        YamlConfiguration config = new YamlConfiguration();
        int i = 0;
        for (RegrowingCrop rc : HoeListener.regrowingCrops) {
            String path = "crops." + i++;
            config.set(path + ".world", rc.getLocation().getWorld().getName());
            config.set(path + ".x", rc.getLocation().getBlockX());
            config.set(path + ".y", rc.getLocation().getBlockY());
            config.set(path + ".z", rc.getLocation().getBlockZ());
            config.set(path + ".crop", rc.getCropType().name());
            config.set(path + ".regrowAt", rc.getRegrowAt());
        }
        try { config.save(file); } catch (Exception ex) { ex.printStackTrace(); }

        oreManager.saveOres();

        getLogger().info("HarvesterHoe disabled");
    }




    public Economy getEconomy() {
        return econ;
    }

    private FileConfiguration guiConfig;
    private File guiConfigFile;

    public FileConfiguration getGuiConfig() {
        if (guiConfig == null) reloadGuiConfig();
        return guiConfig;
    }

    public void reloadGuiConfig() {
        if (guiConfigFile == null)
            guiConfigFile = new File(getDataFolder(), "gui.yml");

        if (!guiConfigFile.exists()) {
            saveResource("gui.yml", false);
        }
        guiConfig = YamlConfiguration.loadConfiguration(guiConfigFile);
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) return false;
        RegisteredServiceProvider<Economy> rsp =
                getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) return false;
        econ = rsp.getProvider();
        return econ != null;
    }
}
