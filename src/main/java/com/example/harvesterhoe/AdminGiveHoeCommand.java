package com.example.harvesterhoe;

import com.example.harvesterhoe.mining.MinerPickaxeManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class AdminGiveHoeCommand implements CommandExecutor {

    private final JavaPlugin plugin;

    public AdminGiveHoeCommand(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Usage:
     * /givehoe <player> hoe
     * /givehoe <player> pickaxe
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!sender.hasPermission("harvesterhoe.admin")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to use this command!");
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /givehoe <player> <hoe|pickaxe>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found!");
            return true;
        }

        String type = args[1].toLowerCase();

        switch (type) {
            case "hoe" -> {
                ItemStack hoe = HoeManager.createBaseHoe(plugin);
                target.getInventory().addItem(hoe);

                target.sendMessage(ChatColor.GREEN + "You have been given a Harvester Hoe!");
                sender.sendMessage(ChatColor.GREEN + "Given a Harvester Hoe to " + target.getName());
            }

            case "pickaxe" -> {
                ItemStack pickaxe = MinerPickaxeManager.createBasePickaxe(plugin);
                target.getInventory().addItem(pickaxe);

                target.sendMessage(ChatColor.AQUA + "You have been given a Miner Pickaxe!");
                sender.sendMessage(ChatColor.AQUA + "Given a Miner Pickaxe to " + target.getName());
            }

            default -> {
                sender.sendMessage(ChatColor.RED + "Invalid type!");
                sender.sendMessage(ChatColor.RED + "Usage: /givehoe <player> <hoe|pickaxe>");
            }
        }

        return true;
    }
}
