package com.example.harvesterhoe.essencegen;

import com.example.harvesterhoe.HarvesterHoe;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class GiveEssenceGenCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("harvesterhoe.giveessencegen")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /giveessencegen <player> <level>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return true;
        }

        int level;
        try {
            level = Integer.parseInt(args[1]);
            if (level < 1) level = 1;
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "Invalid level.");
            return true;
        }

        target.getInventory().addItem(EssenceGeneratorItem.create(level));
        target.sendMessage(ChatColor.LIGHT_PURPLE + "You received an Essence Generator (Level " + level + ")!");
        sender.sendMessage(ChatColor.GREEN + "Gave an Essence Generator (Level " + level + ") to " + target.getName() + ".");
        return true;
    }
}
