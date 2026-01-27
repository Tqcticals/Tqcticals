package com.example.harvesterhoe;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class HoeCommand implements CommandExecutor {

    private final HarvesterHoe plugin;

    public HoeCommand(HarvesterHoe plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Only players can use this command!");
            return true;
        }

        ItemStack hoe = HoeManager.createBaseHoe(plugin);
        player.getInventory().addItem(hoe);

        player.sendMessage(ChatColor.GREEN + "You have been given a Harvester Hoe!");
        return true;
    }
}
