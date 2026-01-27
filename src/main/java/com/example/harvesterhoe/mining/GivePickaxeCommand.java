package com.example.harvesterhoe.mining;

import com.example.harvesterhoe.HarvesterHoe;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public class GivePickaxeCommand implements CommandExecutor {

    private final HarvesterHoe plugin;

    public GivePickaxeCommand(HarvesterHoe plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }

        ItemStack pickaxe = new ItemStack(Material.DIAMOND_PICKAXE);
        ItemMeta meta = pickaxe.getItemMeta();

        meta.setDisplayName("§b⛏ Miner Pickaxe");
        meta.setLore(MinerPickaxeManager.getLoreFor(player));

        // Properly tag as miner_pickaxe
        meta.getPersistentDataContainer().set(
                new NamespacedKey(plugin, "miner_pickaxe"),
                PersistentDataType.INTEGER,
                1
        );
        meta.setUnbreakable(true);
        pickaxe.setItemMeta(meta);
        player.getInventory().addItem(pickaxe);

        player.sendMessage("§aYou have received a Miner Pickaxe!");
        return true;
    }
}
