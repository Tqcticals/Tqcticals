package com.example.harvesterhoe;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

public class EssenceCommand implements CommandExecutor {

    private static final String GIVE_PERMISSION = "harvesterhoe.essence.give";
    private static final String TAKE_PERMISSION = "harvesterhoe.essence.take";

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {

        // /essence → show balance
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Console must use /essence give|take <player> <amount>");
                return true;
            }

            p.sendMessage(ChatColor.AQUA + "Essence: " +
                    ChatColor.GREEN + EssenceManager.formatAbbreviated(
                    EssenceManager.getEssence(p)
            ));
            return true;
        }

        /* ===================== GIVE ===================== */
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {

            if (!sender.hasPermission(GIVE_PERMISSION)) {
                sender.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
                return true;
            }

            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(ChatColor.RED + "Player not found.");
                return true;
            }

            double amount;
            try {
                amount = Double.parseDouble(args[2]);
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatColor.RED + "Invalid amount.");
                return true;
            }

            if (amount <= 0) {
                sender.sendMessage(ChatColor.RED + "Amount must be greater than 0.");
                return true;
            }

            EssenceManager.addEssence(target, amount);

            sender.sendMessage(ChatColor.GREEN + "Gave " +
                    EssenceManager.formatAbbreviated(amount) +
                    " Essence to " + target.getName());

            target.sendMessage(ChatColor.AQUA + "You received " +
                    ChatColor.GREEN + EssenceManager.formatAbbreviated(amount) +
                    ChatColor.AQUA + " Essence!");

            return true;
        }

        /* ===================== TAKE ===================== */
        if (args.length == 3 && args[0].equalsIgnoreCase("take")) {

            if (!sender.hasPermission(TAKE_PERMISSION)) {
                sender.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
                return true;
            }

            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(ChatColor.RED + "Player not found.");
                return true;
            }

            double amount;
            try {
                amount = Double.parseDouble(args[2]);
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatColor.RED + "Invalid amount.");
                return true;
            }

            if (amount <= 0) {
                sender.sendMessage(ChatColor.RED + "Amount must be greater than 0.");
                return true;
            }

            double current = EssenceManager.getEssence(target);
            double removed = Math.min(current, amount);

            EssenceManager.setEssence(target, current - removed);

            sender.sendMessage(ChatColor.YELLOW + "Took " +
                    EssenceManager.formatAbbreviated(removed) +
                    " Essence from " + target.getName());

            target.sendMessage(ChatColor.RED + "You lost " +
                    EssenceManager.formatAbbreviated(removed) +
                    " Essence!");

            return true;
        }

        sender.sendMessage(ChatColor.RED + "Usage:");
        sender.sendMessage(ChatColor.GRAY + "/essence");
        sender.sendMessage(ChatColor.GRAY + "/essence give <player> <amount>");
        sender.sendMessage(ChatColor.GRAY + "/essence take <player> <amount>");
        return true;
    }
}
