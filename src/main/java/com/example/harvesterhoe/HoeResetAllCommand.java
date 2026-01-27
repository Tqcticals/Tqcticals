package com.example.harvesterhoe.commands;

import com.example.harvesterhoe.EssenceManager;
import com.example.harvesterhoe.HarvesterHoe;
import com.example.harvesterhoe.HoeManager;
import com.example.harvesterhoe.mining.MinerPickaxeManager;
import com.example.harvesterhoe.pets.PetManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.io.File;

public class HoeResetAllCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(ChatColor.RED + "Only operators can use this command!");
            return true;
        }

        Bukkit.broadcastMessage(ChatColor.RED + "" + ChatColor.BOLD + "All Harvester Hoe plugin data is being reset by " + sender.getName() + "!");

        // 1. Reset essence
        EssenceManager.resetAllBalances();

        // 2. Delete/reset hoe data
        File dataFile = new File(HarvesterHoe.getInstance().getDataFolder(), "data.yml");
        if (dataFile.exists()) dataFile.delete();

        // 3. Reset all pets and pet data
        PetManager.resetAllData();

        // 4. Reset mining pickaxes
        MinerPickaxeManager pickaxeManager = HarvesterHoe.getInstance().getMinerPickaxeManager();
        pickaxeManager.resetAllPickaxes();

        // 5. (Optional) Any additional custom resets
        // e.g., regrowing_crops.yml, custom leaderboard files, etc.

        // 6. Save all after clearing
        EssenceManager.saveBalances();
        PetManager.save();
        pickaxeManager.saveAllPickaxes();

        sender.sendMessage(ChatColor.GREEN + "All Harvester Hoe plugin data reset.");
        Bukkit.getLogger().warning("[HarvesterHoe] " + sender.getName() + " reset ALL player data!");
        return true;
    }
}
