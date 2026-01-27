package com.example.harvesterhoe;

import com.example.harvesterhoe.farmingmobs.FarmingMobTracker;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

import static com.example.harvesterhoe.HoeManager.*;

public class HoeListener implements Listener {

    private static final Map<UUID, AutosellBatch> autosellBatch = new HashMap<>();
    private final HarvesterHoe plugin;
    private final Economy econ;

    public HoeListener(HarvesterHoe plugin, Economy econ) {
        this.plugin = plugin;
        this.econ = econ;
    }

    private static class AutosellBatch {
        double essence = 0.0;
        double money = 0.0;
        int items = 0;

        public void add(double essence, double money, int items) {
            this.essence += essence;
            this.money += money;
            this.items += items;
        }
    }



    /* ===================== HELD ITEM EFFECTS ===================== */
    @EventHandler
    public void onItemHeld(PlayerItemHeldEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            ItemStack hoe = p.getInventory().getItemInMainHand();

            p.removePotionEffect(PotionEffectType.SPEED);
            PotionEffectType haste = PotionEffectType.getByName("FAST_DIGGING");
            if (haste != null) p.removePotionEffect(haste);

            if (!HoeManager.isCustomHoe(hoe)) return;

            int speed = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.SPEED);
            int hasteLvl = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.HASTE);

            if (speed > 0)
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, Integer.MAX_VALUE, speed - 1, true, false));

            if (hasteLvl > 0 && haste != null)
                p.addPotionEffect(new PotionEffect(haste, Integer.MAX_VALUE, hasteLvl - 1, true, false));

            // Refresh XP bossbar when switching held item
            BossBarUtil.setXPBar(
                    p,
                    getLevel(hoe),
                    getXP(hoe),
                    HoeManager.getXPNeeded(getLevel(hoe)),
                    HoeManager.getRebirth(hoe)
            );
        }, 1L);
    }
    // At the top of HoeListener (which implements Listener)
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent e) {
        BossBarUtil.removeXPBar(e.getPlayer());
        BossBarUtil.removeTempBar(e.getPlayer()); // << cleaner (see below)
    }

    @EventHandler
    public void onPlayerCommand(org.bukkit.event.player.PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        String msg = e.getMessage().toLowerCase();

        if (!msg.equalsIgnoreCase("/rebirth")) return;

        ItemStack held = p.getInventory().getItemInMainHand();

        boolean isHoe = HoeManager.isCustomHoe(held);
        boolean isPickaxe = com.example.harvesterhoe.mining.MiningEvents.isMinerPickaxe(held);

        if (!isHoe && !isPickaxe) {
            p.sendMessage(ChatColor.RED + "You must be holding your Harvester Hoe or Miner Pickaxe to rebirth!");
            e.setCancelled(true);
            return;
        }

        // Use HOE for universal rebirth logic (as you described!)
        ItemStack hoe = isHoe ? held : com.example.harvesterhoe.mining.MiningEvents.getHoeFromPlayer(p);
        if (hoe == null) {
            p.sendMessage(ChatColor.RED + "You need your Harvester Hoe in your inventory to rebirth!");
            e.setCancelled(true);
            return;
        }

        int level = HoeManager.getLevel(hoe);
        int maxLevel = HoeManager.getMaxLevel(hoe);

        if (level < maxLevel) {
            p.sendMessage(ChatColor.RED + "You must reach max level to rebirth!");
            e.setCancelled(true);
            return;
        }

        int rebirth = HoeManager.getRebirth(hoe) + 1;
        HoeManager.setRebirth(hoe, rebirth);
        HoeManager.setLevel(hoe, 1);
        HoeManager.setXP(hoe, 0D);

        // INCREASE MAX LEVEL EACH REBIRTH
        int increase = plugin.getConfig().getInt("levels.max-level-per-rebirth", 25);
        HoeManager.setMaxLevel(hoe, maxLevel + increase);

        HoeManager.updateLore(hoe);

        // === Update universal bossbar! ===
        BossBarUtil.setXPBar(
                p,
                HoeManager.getLevel(hoe),
                HoeManager.getXP(hoe),
                HoeManager.getXPNeeded(HoeManager.getLevel(hoe)),
                HoeManager.getRebirth(hoe)
        );
        HarvesterHoe.getInstance().savePlayerData(p, hoe);

        // === REBIRTH REWARD CODE: Read from config! ===
        ConfigurationSection rewards = plugin.getConfig().getConfigurationSection("rebirth.rewards");
        if (rewards != null) {
            // Money
            double money = rewards.getDouble("money", 0);
            if (money > 0) {
                plugin.getEconomy().depositPlayer(p, money);
                p.sendMessage(ChatColor.GOLD + "You received $" + String.format("%,.0f", money) + " for rebirthing!");
            }

            // Essence
            double essence = rewards.getDouble("essence", 0);
            if (essence > 0) {
                EssenceManager.addEssence(p, essence);
                p.sendMessage(ChatColor.LIGHT_PURPLE + "You received " + essence + " Essence for rebirthing!");
            }

            // Commands
            List<String> commands = rewards.getStringList("commands");
            for (String cmd : commands) {
                String toRun = cmd.replace("{player}", p.getName()).replace("%player%", p.getName());
                org.bukkit.Bukkit.dispatchCommand(org.bukkit.Bukkit.getConsoleSender(),
                        org.bukkit.ChatColor.translateAlternateColorCodes('&', toRun));
            }
        }
        // === END REWARD CODE ===

        e.setCancelled(true);
    }

    public static final List<RegrowingCrop> regrowingCrops = new ArrayList<>();

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        ItemStack hoe = p.getInventory().getItemInMainHand();
        Block b = e.getBlock();
        Material crop = b.getType();

        if (!HoeManager.isCustomHoe(hoe)) return;
        if (!isConfiguredCrop(crop)) return;

        int hoePrestige = getPrestige(hoe);
        ConfigurationSection cropSection = plugin.getConfig().getConfigurationSection("crop-drops." + crop.name().toLowerCase());
        if (cropSection == null && crop.name().toLowerCase().endsWith("s")) {
            cropSection = plugin.getConfig().getConfigurationSection("crop-drops." + crop.name().toLowerCase().substring(0, crop.name().length() - 1));
        }

        if (cropSection == null) return;

        int cropPrestige = cropSection.getInt("min-prestige", 0);


        if (hoePrestige < cropPrestige) {
            p.sendMessage(ChatColor.RED + "Your hoe must be Prestige " + cropPrestige + " to farm this crop!");
            e.setCancelled(true);
            return;
        }

        if (b.getBlockData() instanceof Ageable age && age.getAge() < age.getMaximumAge()) return;

        // Cancel default drops
        e.setCancelled(true);
        e.setDropItems(false);
        e.setExpToDrop(0);

        CropReward reward = getCropReward(crop);
        if (reward == null) return;

        int autosell = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.AUTOSELL);
        int fortune = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.FORTUNE);
        int procBooster = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.ENCHANT_PROC_BOOSTER);

        int amount = reward.min + new Random().nextInt(reward.max - reward.min + 1);
        amount += Math.floor(fortune * getEnchantEffect("fortune", "effects.bonus-per-level", 0.0));
        amount = Math.max(1, amount);

        double essence = reward.essence * amount;
        double money = reward.money * amount;

        // ===================== PET HANDLING =====================
        com.example.harvesterhoe.pets.PetType pet = com.example.harvesterhoe.pets.PetManager.getEquippedPet(p);

        // Grant pet XP
        if (pet != null) {
            com.example.harvesterhoe.pets.PetManager.addXp(p, pet, amount); // or reward.xp * amount
        }

        // Farming XP boost
        double xpToAdd = reward.xp * amount;
        if (pet != null) {
            xpToAdd *= (1.0 + com.example.harvesterhoe.pets.PetManager.getTotalXpBoost(p, pet));
        }
        int levelBefore = getLevel(hoe);
        HoeManager.addFarmingXP(hoe, xpToAdd);

        int level = getLevel(hoe);
        int rebirth = HoeManager.getRebirth(hoe);
        double currentXP = getXP(hoe);
        double xpNeeded = HoeManager.getXPNeeded(level);

        int maxLevel = HoeManager.getMaxLevel(hoe);
        boolean justReachedMax = false;

        while (currentXP >= xpNeeded && level < maxLevel) {
            currentXP -= xpNeeded;
            level++;
            xpNeeded = HoeManager.getXPNeeded(level);

            if (level == maxLevel && levelBefore < maxLevel) {
                justReachedMax = true;
                currentXP = Math.min(currentXP, xpNeeded);
                break;
            }
        }

        HoeManager.setXP(hoe, currentXP);
        HoeManager.setLevel(hoe, level);
        HoeManager.setRebirth(hoe, rebirth);
        HoeManager.updateLore(hoe);

        BossBarUtil.setXPBar(p, level, currentXP, xpNeeded, rebirth);

        // Leaderboards
        HarvesterHoe.getInstance().savePlayerData(p, hoe);

        // Max level chat
        if (justReachedMax) {
            p.sendMessage(ChatColor.translateAlternateColorCodes('&',
                    plugin.getConfig().getString("rebirth.max-level-message")
            ));
        }



        // ===================== PRESTIGE XP (Boosted by pet level) =====================
        double prestigeXpToAdd = reward.xp * amount;
        if (pet != null) {
            prestigeXpToAdd *= (1.0 + com.example.harvesterhoe.pets.PetManager.getTotalXpBoost(p, pet));
        }

        int prestigeLevel = HoeManager.getPrestige(hoe);
        String nextKey = "prestige.requirements.prestige" + (prestigeLevel + 1) + ".xp";
        if (plugin.getConfig().contains(nextKey)) {
            double neededPrestigeXP = plugin.getConfig().getDouble(nextKey);
            double currentPrestigeXP = HoeManager.getPrestigeXP(hoe);

            // Cap prestige XP at the needed amount
            currentPrestigeXP = Math.min(currentPrestigeXP + prestigeXpToAdd, neededPrestigeXP);

            HoeManager.setPrestigeXP(hoe, currentPrestigeXP);

            // Update bossbar and lore
            HoeManager.updateLore(hoe);
            sendActionBar(p,
                    ChatColor.YELLOW + "Prestige XP: "
                            + ChatColor.AQUA + EssenceManager.formatAbbreviated(currentPrestigeXP)
                            + ChatColor.GRAY + " / "
                            + ChatColor.GREEN + EssenceManager.formatAbbreviated(neededPrestigeXP)
            );

            // Auto-prestige
            if (HarvesterHoe.getInstance().isAutoprestige(p) && currentPrestigeXP >= neededPrestigeXP) {
                HoePrestigeCommand.prestigeHoe(p, hoe, econ, plugin);
                HoeManager.setPrestigeXP(hoe, 0D);
            }
        }


        // ===== Farming Mob Spawn / Loot Logic / Regrow (keep your existing code here) =====




    // ===== Farming Mob Spawn (with rarities) =====
        if (!FarmingMobTracker.hasMob(p.getUniqueId())) {
            // Rarity chances
            double chanceMythic = 0.000002;
            double chanceElite  = 0.00001;
            double chanceCommon = 0.00014;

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
                Location loc = b.getLocation().add(0.5, 1, 0.5);

                // ✅ VERY IMPORTANT: mark player as pending
                HarvesterHoe.pendingMobType.put(p.getUniqueId(), mobType);

                String cmd =
                        "mm mobs spawn " + mobType + " 1 " +
                                loc.getWorld().getName() + "," +
                                loc.getX() + "," +
                                loc.getY() + "," +
                                loc.getZ() + "," +
                                loc.getYaw() + "," +
                                loc.getPitch();

                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);

                // ❌ DO NOT call FarmingMobTracker.add() here

                // UI feedback
                p.sendTitle(
                        title,
                        ChatColor.YELLOW + "Kill it for bonus rewards!",
                        10, 40, 10
                );

                p.playSound(
                        p.getLocation(),
                        Sound.ENTITY_WITHER_SPAWN,
                        1.0f,
                        1.0f
                );
            }
        }




        // ===================== REST OF YOUR LOGIC (ENCHANTS, LOOT, ETC.) =====================
        double procMult = 1.0 + (procBooster * 0.001);
        essence = handleProcEnchant("crops_booster", CustomEnchant.CROPS_BOOSTER, hoe, b, p, procMult, essence, amount);
        essence = handleProcEnchant("essence_finder", CustomEnchant.ESSENCE_FINDER, hoe, b, p, procMult, essence, amount);
        essence = handleProcEnchant("airstrike", CustomEnchant.AIRSTRIKE, hoe, b, p, procMult, essence, amount);
        handleKeyFinder("key_finder", hoe, b, p, procMult);

        b.setType(Material.AIR);

        final double essenceFinal = essence;
        final double moneyFinal = money;
        final int amountFinal = amount;

        if (autosell > 0) {
            UUID uuid = p.getUniqueId();
            autosellBatch.compute(uuid, (k, v) -> {
                if (v == null) v = new AutosellBatch();
                v.add(essenceFinal, moneyFinal, amountFinal);
                return v;
            });
        } else {
            Material drop = getDropItem(crop);
            if (drop != null) {
                p.getInventory().addItem(new ItemStack(drop, amount));
            }
            if (money > 0) econ.depositPlayer(p, money);
            if (essence > 0) EssenceManager.addEssence(p, essence);
        }

        long regrowDelayTicks = plugin.getConfig().getInt("settings.crop-regrowth-delay", 5) * 20L;
        long regrowAt = System.currentTimeMillis() + regrowDelayTicks * 50L / 20L; // ticks to ms

        RegrowingCrop rc = new RegrowingCrop(b.getLocation(), crop, regrowAt);
        regrowingCrops.add(rc);

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            regrowCrop(b, crop);
            regrowingCrops.removeIf(r -> r.getLocation().equals(b.getLocation()));
        }, regrowDelayTicks);
    }

    // In HoeListener.java, add this static helper:
    public static void queueAutosell(Player p, double essence, double money, int items) {
        UUID uuid = p.getUniqueId();
        autosellBatch.compute(uuid, (k, v) -> {
            if (v == null) v = new AutosellBatch();
            v.add(essence, money, items);
            return v;
        });
    }

    public void handleHarvest(Player p, ItemStack hoe, Material crop, Block fakeBlock) {

        CropReward reward = getCropReward(crop);
        if (reward == null) return;

        int autosell = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.AUTOSELL);
        int fortune = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.FORTUNE);
        int procBooster = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.ENCHANT_PROC_BOOSTER);

        int amount = reward.min + new Random().nextInt(reward.max - reward.min + 1);
        amount += Math.floor(fortune * getEnchantEffect("fortune", "effects.bonus-per-level", 0.0));
        amount = Math.max(1, amount);

        // ================= BASE REWARDS =================
        double essence = reward.essence * amount;
        double money   = reward.money   * amount;

        // ================= PROC MULT ====================
        double procMult = 1.0 + (procBooster * 0.001);

        // ================= ENCHANT PROCS (ONCE) =========
        essence = handleProcEnchant(
                "crops_booster",
                CustomEnchant.CROPS_BOOSTER,
                hoe,
                fakeBlock,
                p,
                procMult,
                essence,
                amount
        );

        essence = handleProcEnchant(
                "essence_finder",
                CustomEnchant.ESSENCE_FINDER,
                hoe,
                fakeBlock,
                p,
                procMult,
                essence,
                amount
        );

        essence = handleProcEnchant(
                "airstrike",
                CustomEnchant.AIRSTRIKE,
                hoe,
                fakeBlock,
                p,
                procMult,
                essence,
                amount
        );

        // ================= NON‑ESSENCE PROCS ============
        handleKeyFinder("key_finder", hoe, fakeBlock, p, procMult);

        // ================= PAYOUT (FINAL VALUES) ========
        if (autosell > 0) {
            queueAutosell(p, essence, money, amount);
        } else {
            if (money > 0)
                HarvesterHoe.getInstance().getEconomy().depositPlayer(p, money);

            if (essence > 0)
                EssenceManager.addEssence(p, essence);
        }
    }




    /* ===================== AUTOSELL BATCH PAYOUT ===================== */
    public static void payoutBatches(HarvesterHoe plugin) {
        autosellBatch.forEach((uuid, batch) -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) return;
            if (batch.essence <= 0 && batch.money <= 0) return;

            if (batch.money > 0) plugin.getEconomy().depositPlayer(player, batch.money);
            if (batch.essence > 0) EssenceManager.addEssence(player, batch.essence);

            player.sendMessage("");
            player.sendMessage(ChatColor.AQUA + "" + ChatColor.BOLD + " Auto Sell Summary");
            player.sendMessage("");
            player.sendMessage(ChatColor.GREEN + "* Money Made: " + ChatColor.YELLOW + "$" + String.format("%,.0f", batch.money));
            player.sendMessage(ChatColor.GOLD + "* Essence Harvested: " + ChatColor.YELLOW + "·" + String.format("%,.0f", batch.essence));
            player.sendMessage("");
            player.sendMessage(ChatColor.GRAY + "(( " + ChatColor.WHITE + batch.items + ChatColor.GRAY + " items were sold ))");
        });
        autosellBatch.clear();
    }

    /* ===================== GUI HANDLING ===================== */
    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent e) {
        if (!e.getAction().toString().contains("RIGHT")) return;
        Player p = e.getPlayer();
        if (!HoeManager.isCustomHoe(p.getInventory().getItemInMainHand())) return;
        UpgradeGui.open(p);
        e.setCancelled(true);
    }

    @EventHandler
    public void onInvClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String title = e.getView().getTitle();

        if (UpgradeGui.isUpgradeGuiTitle(title)) {
            e.setCancelled(true);
            UpgradeGui.handleClick(e, p);
            return;
        }

        if (UpgradeSubmenu.isUpgradeSubmenuTitle(title)) {
            e.setCancelled(true);
            UpgradeSubmenu.handleClick(e, p, plugin);
            return;
        }


        if (PrestigeConfirmGui.isConfirmTitle(title)) {
            e.setCancelled(true);
            if (e.getRawSlot() == 11) {
                ItemStack hoe = p.getInventory().getItemInMainHand();
                int current = getPrestige(hoe);
                double xp = HoeManager.getPrestigeXP(hoe);

                String nextPrestigeKey = "prestige.requirements.prestige" + (current + 1);
                if (!plugin.getConfig().isConfigurationSection(nextPrestigeKey)) {
                    p.sendMessage(ChatColor.RED + "Your hoe is already at MAX Prestige!");
                    p.closeInventory();
                    return;
                }
                ConfigurationSection nextPrestigeSection = plugin.getConfig().getConfigurationSection(nextPrestigeKey);
                double needed = nextPrestigeSection.getDouble("xp", -1);
                if (needed < 0) {
                    p.sendMessage(ChatColor.RED + "Could not find required XP for next prestige!");
                    p.closeInventory();
                    return;
                }
                if (xp < needed) {
                    p.sendMessage(ChatColor.RED + "You need "
                            + ChatColor.YELLOW + EssenceManager.formatAbbreviated(needed)
                            + ChatColor.RED + " XP to prestige!");
                    p.closeInventory();
                    return;
                    }
                // Prestige code...
                HoeManager.setPrestige(hoe, current + 1);
                HoeManager.resetPrestigeXP(hoe);
                p.sendMessage(ChatColor.GOLD + "Your hoe is now Prestige "
                        + ChatColor.AQUA + (current + 1) + ChatColor.GOLD + "!");
                p.closeInventory();
            }
            if (e.getRawSlot() == 15) p.closeInventory();
        }

    }

    @EventHandler
    public void onInvClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player p && UpgradeGui.isUpgradeGuiTitle(e.getView().getTitle()))
            UpgradeGui.cleanup(p);
    }

    public static void regrowCrop(Block b, Material crop) {
        Block below = b.getRelative(0, -1, 0);

        // ===== CORALS (special case) =====
        if (crop.name().endsWith("_CORAL")) {
            b.setType(crop, false);

            BlockData data = b.getBlockData();
            if (data instanceof Waterlogged wl) {
                wl.setWaterlogged(false);
                b.setBlockData(wl, false);
            }
            return;
        }

        // ===== NETHER WART =====
        if (crop == Material.NETHER_WART) {
            if (below.getType() != Material.SOUL_SAND)
                below.setType(Material.SOUL_SAND, false);

            b.setType(Material.NETHER_WART, false);
            Ageable age = (Ageable) b.getBlockData();
            age.setAge(age.getMaximumAge());
            b.setBlockData(age, false);
            return;
        }

        // ===== NORMAL FARMLAND CROPS =====
        if (below.getType() != Material.FARMLAND)
            below.setType(Material.FARMLAND, false);

        b.setType(crop, false);

        if (b.getBlockData() instanceof Ageable age) {
            age.setAge(age.getMaximumAge());
            b.setBlockData(age, false);
        }
    }





    public static void sendActionBar(Player p, String msg) {
        p.spigot().sendMessage(
                net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                new net.md_5.bungee.api.chat.TextComponent(msg)
        );
    }
    private Material getDropItem(Material crop) {
        return switch (crop) {
            case POTATOES -> Material.POTATO;
            case CARROTS -> Material.CARROT;
            case BEETROOTS -> Material.BEETROOT;
            case WHEAT -> Material.WHEAT;
            case NETHER_WART -> Material.NETHER_WART;

            // CORALS → give the block itself
            case BRAIN_CORAL -> Material.BRAIN_CORAL;
            case BUBBLE_CORAL -> Material.BUBBLE_CORAL;
            case FIRE_CORAL -> Material.FIRE_CORAL;
            case TUBE_CORAL -> Material.TUBE_CORAL;
            case HORN_CORAL -> Material.HORN_CORAL;

            default -> null;
        };
    }


    private boolean isConfiguredCrop(Material mat) {
        // Try both plural and singular (for wheat, potato, beetroot)
        String name = mat.name().toLowerCase();
        if (plugin.getConfig().isConfigurationSection("crop-drops." + name))
            return true;
        // Fallback: if ends with 's', try without 's'
        if (name.endsWith("s") && plugin.getConfig().isConfigurationSection("crop-drops." + name.substring(0, name.length()-1)))
            return true;
        // For wheat: item is wheat, block is wheat
        return false;
    }
    private CropReward getCropReward(Material mat) {
        String name = mat.name().toLowerCase();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("crop-drops." + name);
        if (sec == null && name.endsWith("s"))
            sec = plugin.getConfig().getConfigurationSection("crop-drops." + name.substring(0, name.length()-1));
        if (sec == null) return null;
        return new CropReward(
                sec.getInt("min"),
                sec.getInt("max"),
                sec.getDouble("essence"),
                sec.getDouble("money"),
                sec.getDouble("xp", 0)
        );
    }


    private double getEnchantEffect(String enchant, String path, double def) {
        return plugin.getConfig().getDouble("enchants." + enchant + "." + path, def);
    }


    public static double handleProcEnchantStatic(
            HarvesterHoe plugin,
            String key,
            CustomEnchant enchant,
            ItemStack hoe,
            Player p,
            double procMult,
            double essence,
            int amount
    ) {
        int lvl = EnchantUtil.getEnchantLevel(hoe, enchant);
        if (lvl <= 0) return essence;

        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("enchants." + key);
        if (sec == null || !sec.getBoolean("proc.enabled", true)) return essence;
        if (key.equals("crops_booster")) {
            double mult = sec.getConfigurationSection("effects").getDouble("extra-multiplier", 0);
            int extra = (int) Math.floor(amount * mult);
            amount += extra;
        }

        double chance = Math.min(
                sec.getDouble("proc.max-chance"),
                (sec.getDouble("proc.base-chance")
                        + lvl * sec.getDouble("proc.per-level-chance")) * procMult
        );

        if (Math.random() > chance) return essence;

        double bonus = sec.getDouble("effects.bonus-base")
                + lvl * sec.getDouble("effects.bonus-per-level");

        essence += bonus;

        BossBarUtil.showTempBossBar(
                p,
                ChatColor.translateAlternateColorCodes('&',
                        sec.getString("message", "&aProc! +{bonus}")
                                .replace("{bonus}", EssenceManager.formatAbbreviated(bonus))),
                BarColor.YELLOW,
                80
        );

        return essence;
    }

    public static void handleKeyFinderStatic(
            HarvesterHoe plugin,
            ItemStack hoe,
            Player p,
            double procMult
    ) {
        int lvl = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.KEY_FINDER);
        if (lvl <= 0) return;

        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("enchants.key_finder");
        if (sec == null || !sec.getBoolean("proc.enabled", true)) return;

        double chance = Math.min(
                sec.getDouble("proc.max-chance"),
                sec.getDouble("proc.base-chance")
                        + lvl * sec.getDouble("proc.per-level-chance")
        );

        if (Math.random() > chance) return;

        Bukkit.dispatchCommand(
                Bukkit.getConsoleSender(),
                sec.getString("command").replace("{player}", p.getName())
        );
    }


    private double handleProcEnchant(String key, CustomEnchant enchant, ItemStack hoe,
                                     Block b, Player p, double procMult,
                                     double essence, int amount) {

        int lvl = EnchantUtil.getEnchantLevel(hoe, enchant);
        if (lvl <= 0) return essence;

        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("enchants." + key);
        if (sec == null || !sec.getConfigurationSection("proc").getBoolean("enabled", true)) return essence;

        double chance = Math.min(
                sec.getConfigurationSection("proc").getDouble("max-chance"),
                (sec.getConfigurationSection("proc").getDouble("base-chance")
                        + lvl * sec.getConfigurationSection("proc").getDouble("per-level-chance")) * procMult
        );

        if (Math.random() > chance) return essence;

        double bonus = sec.getConfigurationSection("effects").getDouble("bonus-base")
                + lvl * sec.getConfigurationSection("effects").getDouble("bonus-per-level");

        essence += bonus;
        sendEffect(sec, b, p, bonus, amount, key);
        return essence;
    }

    private void handleKeyFinder(String key, ItemStack hoe, Block b, Player p, double procMult) {
        int lvl = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.KEY_FINDER);
        if (lvl <= 0) return;

        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("enchants." + key);
        if (sec == null || !sec.getConfigurationSection("proc").getBoolean("enabled", true)) return;

        double chance = Math.min(
                sec.getConfigurationSection("proc").getDouble("max-chance"),
                sec.getConfigurationSection("proc").getDouble("base-chance")
                        + lvl * sec.getConfigurationSection("proc").getDouble("per-level-chance")
        );

        if (Math.random() > chance) return;

        if (sec.contains("command")) {
            Bukkit.dispatchCommand(
                    Bukkit.getConsoleSender(),
                    sec.getString("command").replace("{player}", p.getName())
            );
        }

        if (sec.contains("message")) {
            sendBossBar(p,
                    ChatColor.translateAlternateColorCodes('&', sec.getString("message")),
                    key);
        }
    }

    private void sendEffect(ConfigurationSection sec, Block b, Player p,
                            double bonus, int amount, String key) {

        if (sec.contains("message")) {
            String msg = ChatColor.translateAlternateColorCodes('&',
                    sec.getString("message")
                            .replace("{bonus}", EssenceManager.formatAbbreviated(bonus))
                            .replace("{extra}", String.valueOf(amount))
            );
            sendBossBar(p, msg, key);
        }

        if (sec.getBoolean("lightning", false))
            b.getWorld().strikeLightningEffect(b.getLocation());

        if (sec.contains("sound"))
            p.playSound(p.getLocation(), Sound.valueOf(sec.getString("sound")), 1, 1);

        if (sec.contains("particles"))
            b.getWorld().spawnParticle(
                    Particle.valueOf(sec.getString("particles")),
                    b.getLocation().add(0.5, 0.5, 0.5),
                    20, 0.3, 0.3, 0.3
            );
    }

    private void sendBossBar(Player p, String msg, String key) {
        BarColor color = BarColor.PURPLE;
        if (key.contains("airstrike")) color = BarColor.RED;
        else if (key.contains("crops")) color = BarColor.YELLOW;
        else if (key.contains("essence")) color = BarColor.GREEN;
        else if (key.contains("key")) color = BarColor.BLUE;

        BossBarUtil.showTempBossBar(p, msg, color, 100); // 100 ticks (5 seconds)
    }

    private static class CropReward {
        final int min, max;
        final double essence, money, xp;

        CropReward(int min, int max, double essence, double money, double xp) {
            this.min = min;
            this.max = max;
            this.essence = essence;
            this.money = money;
            this.xp = xp;
        }
    }
}


