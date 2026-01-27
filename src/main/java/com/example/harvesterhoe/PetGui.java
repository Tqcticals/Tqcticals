package com.example.harvesterhoe.pets;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import java.util.ArrayList;
import java.util.List;
import com.example.harvesterhoe.pets.PetManager;
import com.example.harvesterhoe.pets.PetType;
import com.example.harvesterhoe.pets.PetBoostType;
public class PetGui {

    public static final String TITLE = ChatColor.AQUA + "Your Pets";

    public static void open(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, TITLE);

        // Filler
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fm = filler.getItemMeta();
        fm.setDisplayName(" ");
        filler.setItemMeta(fm);
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, filler);

        int startSlot = 10; // Start under the header, centered
        int categorySpace = 18; // Slots to leave between categories

        for (PetType.PetCategory category : PetType.PetCategory.values()) {
            // Centered header for each category
            int headerSlot = startSlot - 1;
            ItemStack header = new ItemStack(Material.PAPER);
            ItemMeta hm = header.getItemMeta();
            hm.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + category.name() + " PETS");
            List<String> headerLore = new ArrayList<>();
            headerLore.add(ChatColor.DARK_GRAY + "Category: " + category.name());
            hm.setLore(headerLore);
            header.setItemMeta(hm);
            inv.setItem(headerSlot, header);

            int slot = startSlot;
            for (PetType type : PetType.values()) {
                if (type.getCategory() != category) continue;
                ItemStack item = getPetHead(type, player);
                inv.setItem(slot, item);
                slot++;
            }
            startSlot += categorySpace; // Jump to the next row for next category
        }

        player.openInventory(inv);
    }

    // Modern, colored lore, with /pet reminder and state
    private static ItemStack getPetHead(PetType type, Player player) {
        ItemStack item = com.example.harvesterhoe.util.SkullUtil.createHead(
                ChatColor.GREEN + type.getDisplayName(),
                type.getBase64Skin()
        );
        SkullMeta meta = (SkullMeta) item.getItemMeta();

        boolean unlocked = PetManager.hasPet(player, type);
        boolean equipped = PetManager.getEquippedPet(player) == type;
        int level = PetManager.getLevel(player, type);
        double xp = PetManager.getXp(player, type);
        double xpNeeded = PetManager.getXpForNextLevel(type, level);

        // ---- Show correct boost ----
        String boostLabel = type.getBoostType() == PetBoostType.XP ? "XP Boost" : "Essence Boost";
        double boost = (type.getBoostType() == com.example.harvesterhoe.pets.PetBoostType.XP)
                ? PetManager.getTotalXpBoost(player, type)
                : PetManager.getTotalEssenceBoost(player, type);

        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "Level: " + ChatColor.AQUA + level + "/" + type.getMaxLevel());
        lore.add(ChatColor.GRAY + "XP: " + ChatColor.AQUA + (int) xp + ChatColor.GRAY + "/" + ChatColor.AQUA + (int) xpNeeded);
        lore.add(ChatColor.GRAY + boostLabel + ": " + ChatColor.AQUA + (int) (boost * 100) + "%");
        lore.add(" ");

        if (!unlocked) {
            lore.add(ChatColor.RED + "" + ChatColor.BOLD + "Locked");
            lore.add(ChatColor.GRAY + "Buy this pet in the Pet Shop!");
        } else if (equipped) {
            lore.add(ChatColor.YELLOW + "" + ChatColor.BOLD + "Currently Equipped");
            lore.add(ChatColor.GRAY + "Click to " + ChatColor.RED + "unequip" + ChatColor.GRAY + ".");
            lore.add(ChatColor.DARK_GRAY + "Tip: Use " + ChatColor.AQUA + "/pet" + ChatColor.DARK_GRAY + " to equip/unequip pets!");
        } else {
            lore.add(ChatColor.GREEN + "Unlocked");
            lore.add(ChatColor.GRAY + "Click to " + ChatColor.AQUA + "equip" + ChatColor.GRAY + ".");
            lore.add(ChatColor.DARK_GRAY + "Tip: Use " + ChatColor.AQUA + "/pet" + ChatColor.DARK_GRAY + " to equip/unequip pets!");
        }
        meta.setLore(lore);
        meta.setDisplayName(ChatColor.GREEN + type.getDisplayName());
        item.setItemMeta(meta);
        return item;
    }

    public static void handleClick(InventoryClickEvent e, Player player) {
        if (e.getClickedInventory() != null && e.getClickedInventory().equals(e.getView().getTopInventory())) {
            ItemStack clicked = e.getCurrentItem();
            if (clicked == null || !clicked.hasItemMeta()) return;

            String name = ChatColor.stripColor(clicked.getItemMeta().getDisplayName());
            PetType type = PetType.fromName(name);
            if (type == null) return;

            if (!PetManager.hasPet(player, type)) {
                player.sendMessage(ChatColor.RED + "You don't own this pet!");
                return;
            }

            if (PetManager.getEquippedPet(player) == type) {
                PetManager.unequipPet(player);
                player.sendMessage(ChatColor.YELLOW + "Unequipped your " + type.getDisplayName() + " Pet.");
            } else {
                PetManager.equipPet(player, type);
                player.sendMessage(ChatColor.AQUA + "Equipped " + type.getDisplayName() + " Pet!");
            }
            Bukkit.getScheduler().runTaskLater(
                    Bukkit.getPluginManager().getPlugin("HarvesterHoe"),
                    () -> open(player),
                    1L
            );
        }
    }
}
