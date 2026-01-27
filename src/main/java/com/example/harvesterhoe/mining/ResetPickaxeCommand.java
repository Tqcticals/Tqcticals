package com.example.harvesterhoe.commands;

import com.example.harvesterhoe.HarvesterHoe;
import com.example.harvesterhoe.mining.MinerPickaxe;
import com.example.harvesterhoe.mining.MinerPickaxeManager;
import com.example.harvesterhoe.mining.MiningEvents;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class ResetPickaxeCommand implements CommandExecutor {
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("harvesterhoe.admin")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission.");
            return true;
        }

        if (args.length != 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /resetpickaxe <player>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found or not online.");
            return true;
        }

        ItemStack hand = target.getInventory().getItemInMainHand();
        if (!MiningEvents.isMinerPickaxe(hand)) {
            sender.sendMessage(ChatColor.RED + "Player must be holding their custom Miner Pickaxe!");
            return true;
        }

        MinerPickaxeManager manager = HarvesterHoe.getInstance().getMinerPickaxeManager();
        MinerPickaxe pickaxe = manager.getPickaxe(target);

        pickaxe.setLevel(1);
        pickaxe.setXP(0);
        pickaxe.setPrestige(0);
        pickaxe.setPrestigeXP(0);
        pickaxe.getUpgrades().clear();

        // Update item meta
        ItemMeta meta = hand.getItemMeta();
        meta.setDisplayName("§b⛏ Miner Pickaxe");
        meta.setLore(MinerPickaxeManager.getLoreFor(target));
        meta.setUnbreakable(true);
        hand.setItemMeta(meta);
        target.getInventory().setItemInMainHand(hand);
        target.updateInventory();

        sender.sendMessage(ChatColor.GREEN + "Reset " + target.getName() + "'s pickaxe!");
        target.sendMessage(ChatColor.RED + "Your Miner Pickaxe has been reset by an admin!");

        return true;
    }
}
