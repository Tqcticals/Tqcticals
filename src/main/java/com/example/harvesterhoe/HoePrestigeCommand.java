package com.example.harvesterhoe;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class HoePrestigeCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) return false;

        // Permission check
        if (!p.hasPermission("hoe.prestige")) {
            p.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
            return true;
        }

        ItemStack hoe = p.getInventory().getItemInMainHand();
        if (!HoeManager.isCustomHoe(hoe)) {
            p.sendMessage(ChatColor.RED + "Hold your Harvester Hoe to prestige it!");
            return true;
        }
        prestigeHoe(p, hoe, HarvesterHoe.getInstance().getEconomy(), HarvesterHoe.getInstance());
        return true;
    }


    public static void prestigeHoe(Player p, ItemStack hoe, Economy econ, HarvesterHoe plugin) {
        int currentPrestige = HoeManager.getPrestige(hoe);

        // ✅ Prestige ONLY
        HoeManager.setPrestige(hoe, currentPrestige + 1);
        HoeManager.resetPrestigeXP(hoe);

        HoeManager.updateLore(hoe);
        plugin.savePlayerData(p, hoe);

        // === PRESTIGE REWARDS (use a separate section!) ===
        ConfigurationSection rewards = plugin.getConfig().getConfigurationSection("prestige.rewards");
        if (rewards != null) {
            double rewardMoney = rewards.getDouble("money", 0);
            if (rewardMoney > 0) {
                econ.depositPlayer(p, rewardMoney);
                p.sendMessage(ChatColor.GOLD + "You received $" +
                        String.format("%,.0f", rewardMoney) + " for prestiging!");
            }

            double rewardEssence = rewards.getDouble("essence", 0);
            if (rewardEssence > 0) {
                EssenceManager.addEssence(p, rewardEssence);
                p.sendMessage(ChatColor.LIGHT_PURPLE +
                        "You received " + rewardEssence + " Essence for prestiging!");
            }

            for (String cmd : rewards.getStringList("commands")) {
                Bukkit.dispatchCommand(
                        Bukkit.getConsoleSender(),
                        ChatColor.translateAlternateColorCodes('&',
                                cmd.replace("{player}", p.getName()))
                );
            }
        }

        p.sendMessage(ChatColor.YELLOW + "Your hoe is now Prestige " +
                ChatColor.AQUA + (currentPrestige + 1));
        p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);

        // Refresh bossbar WITHOUT touching level/xp
        BossBarUtil.setXPBar(
                p,
                HoeManager.getLevel(hoe),
                HoeManager.getXP(hoe),
                HoeManager.getXPNeeded(HoeManager.getLevel(hoe)),
                HoeManager.getRebirth(hoe)
        );
    }
}
