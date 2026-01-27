package com.example.harvesterhoe;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class GiveCropXPCommand implements CommandExecutor {

    private final HarvesterHoe plugin;

    public GiveCropXPCommand(HarvesterHoe plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {

        if (args.length != 2) {
            sender.sendMessage("§cUsage: /givecropxp <player> <crop>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage("§cPlayer not found.");
            return true;
        }

        // IMPORTANT: crop is STRING because crops are CLIENT-SIDE
        String cropKey = args[1];

        plugin.rewardForFakeCrop(target, cropKey, true);

        sender.sendMessage("§aGave crop XP for §f" + cropKey + " §ato " + target.getName());
        return true;
    }
}
