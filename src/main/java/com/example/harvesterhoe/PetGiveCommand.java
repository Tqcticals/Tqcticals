package com.example.harvesterhoe.pets;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class PetGiveCommand implements CommandExecutor {
    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /petgive <player> <pet>");
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found!");
            return true;
        }

        com.example.harvesterhoe.pets.PetType type = com.example.harvesterhoe.pets.PetType.fromName(args[1]);
        if (type == null) {
            sender.sendMessage(ChatColor.RED + "Unknown pet: " + args[1]);
            return true;
        }

        com.example.harvesterhoe.pets.PetManager.unlockPet(target, type);
        target.sendMessage(ChatColor.AQUA + "You received the " + type.getDisplayName() + " Pet!");
        sender.sendMessage(ChatColor.GREEN + "Gave " + type.getDisplayName() + " Pet to " + target.getName());
        return true;
    }
}
