package com.example.harvesterhoe.essencegen;

import com.example.harvesterhoe.EssenceManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

public class EssenceGeneratorUpgradeGui {

    public static void open(Player p, EssenceGeneratorData gen) {
        Inventory inv = Bukkit.createInventory(null, 27, "§dEssence Generator");

        ItemStack upgrade = new ItemStack(Material.EMERALD);
        ItemMeta meta = upgrade.getItemMeta();
        meta.setDisplayName("§aUpgrade Generator");
        meta.setLore(java.util.List.of(
                "§7Current Level: §d" + gen.getLevel(),
                "§7Cost: §d" + (gen.getLevel() * 500) + " Essence"
        ));
        upgrade.setItemMeta(meta);

        inv.setItem(13, upgrade);
        p.openInventory(inv);
    }
}
