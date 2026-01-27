package com.example.harvesterhoe;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class HoeUpgradeCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Only players can use this command!");
            return true;
        }

        ItemStack hoe = player.getInventory().getItemInMainHand();
        if (!HoeManager.isCustomHoe(hoe)) {
            player.sendMessage(ChatColor.RED + "You must hold your Harvester Hoe to open the upgrade menu!");
            return true;
        }

        UpgradeGui.open(player);
        return true;
    }
}
