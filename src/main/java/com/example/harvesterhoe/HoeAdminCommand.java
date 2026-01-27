package com.example.harvesterhoe;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class HoeAdminCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!sender.hasPermission("harvesterhoe.admin")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission.");
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /hoeadmin resetessence <player>");
            sender.sendMessage(ChatColor.RED + "Usage: /hoeadmin setessence <player> <amount>");
            return true;
        }

        String sub = args[0].toLowerCase();
        String playerName = args[1];
        Player target = Bukkit.getPlayerExact(playerName);

        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return true;
        }

        switch (sub) {
            case "resetessence":
                EssenceManager.setEssence(target, 0);
                sender.sendMessage(ChatColor.GREEN + "Reset " + playerName + "'s essence.");
                target.sendMessage(ChatColor.YELLOW + "Your essence has been reset by an admin.");
                break;

            case "setessence":
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.RED + "Usage: /hoeadmin setessence <player> <amount>");
                    return true;
                }
                try {
                    double amount = Double.parseDouble(args[2]);
                    EssenceManager.setEssence(target, amount);
                    sender.sendMessage(ChatColor.GREEN + "Set " + playerName + "'s essence to " + amount + ".");
                    target.sendMessage(ChatColor.YELLOW + "Your essence was set to " + amount + " by an admin.");
                } catch (NumberFormatException e) {
                    sender.sendMessage(ChatColor.RED + "Invalid number.");
                }
                break;

            // More subcommands can go here

            default:
                sender.sendMessage(ChatColor.RED + "Unknown subcommand.");
        }

        return true;
    }
}
