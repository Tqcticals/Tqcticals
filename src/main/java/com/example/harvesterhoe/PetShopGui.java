package com.example.harvesterhoe.pets;

import com.example.harvesterhoe.EssenceManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import com.example.harvesterhoe.pets.PetType;
import java.text.NumberFormat;
import java.util.*;
import com.example.harvesterhoe.pets.PetBoostType;
public class PetShopGui implements Listener {

    public static final Map<PetType, Integer> PET_PRICES = new HashMap<>();

    public static void loadPrices(FileConfiguration config) {
        for (com.example.harvesterhoe.pets.PetType type : com.example.harvesterhoe.pets.PetType.values()) {
            String key = "petshop." + type.name().toLowerCase();
            int defPrice = switch (type) {
                case COW -> 1_000_000;
                case RABBIT -> 10_000_000;
                case CHICKEN -> 100_000;
                case SILVERFISH -> 10_000_000;
                case BAT -> 25_000_000;
                case ENDER_DRAGON -> 50_000_000;
                // --- Essence pets ---
                case FARM_FAIRY -> 5_000_000;
                case WHEAT_SPIRIT -> 15_000_000;
                case HARVEST_GOLEM -> 30_000_000;
                case ORE_SPRITE -> 50_000_000;
                case CRYSTAL_GOLEM -> 75_000_000;
                case ANCIENT_MINER -> 150_000_000;
            };
            PET_PRICES.put(type, config.getInt(key, defPrice));
        }
    }

    public static void open(Player p) {
        // Group pets
        List<PetType> xpPets = new ArrayList<>();
        List<PetType> essencePets = new ArrayList<>();
        for (PetType type : PetType.values()) {
            if (type.getBoostType() == PetBoostType.XP) xpPets.add(type);
            else essencePets.add(type);
        }

        // We'll do ONE row per category, always at least one
        int rowsPerSection = 1;
        int totalRows = 1 + rowsPerSection + 1 + 1 + rowsPerSection; // header + pets + spacer + header + pets
        int size = 6 * 9; // 6 rows always

        Inventory inv = Bukkit.createInventory(null, size, ChatColor.AQUA + "" + ChatColor.BOLD + "Pet Shop");

        // Filler
        ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = glass.getItemMeta();
        meta.setDisplayName(" ");
        glass.setItemMeta(meta);
        for (int i = 0; i < size; i++) inv.setItem(i, glass);

        // Headers
        ItemStack xpHead = new ItemStack(Material.LIME_STAINED_GLASS_PANE);
        ItemMeta xpMeta = xpHead.getItemMeta();
        xpMeta.setDisplayName(ChatColor.GREEN + "" + ChatColor.BOLD + "Farming (XP) Pets");
        xpHead.setItemMeta(xpMeta);
        inv.setItem(1, xpHead); // Row 0, slot 1 (nicely left, looks better)

        ItemStack essenceHead = new ItemStack(Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        ItemMeta essMeta = essenceHead.getItemMeta();
        essMeta.setDisplayName(ChatColor.AQUA + "" + ChatColor.BOLD + "Mining (Essence) Pets");
        essenceHead.setItemMeta(essMeta);
        inv.setItem(28, essenceHead); // Row 3, slot 1

        // XP pets centered in row 1
        int xpRow = 9; // Start at slot 9
        int xpStart = xpRow + (9 - xpPets.size()) / 2;
        for (int i = 0; i < xpPets.size(); i++) {
            inv.setItem(xpStart + i, buildPetItem(p, xpPets.get(i)));
        }

        // Spacer is row 2 (slots 18-26), already filled with glass

        // Essence pets centered in row 4
        int essenceRow = 36;
        int essenceStart = essenceRow + (9 - essencePets.size()) / 2;
        for (int i = 0; i < essencePets.size(); i++) {
            inv.setItem(essenceStart + i, buildPetItem(p, essencePets.get(i)));
        }

        p.openInventory(inv);
    }





    private static ItemStack buildPetItem(Player p, PetType type) {
        Material mat = switch (type) {
            case COW -> Material.COW_SPAWN_EGG;
            case RABBIT -> Material.RABBIT_SPAWN_EGG;
            case CHICKEN -> Material.CHICKEN_SPAWN_EGG;
            case SILVERFISH -> Material.SILVERFISH_SPAWN_EGG;
            case BAT -> Material.BAT_SPAWN_EGG;
            case ENDER_DRAGON -> Material.ENDER_DRAGON_SPAWN_EGG;
            // --- Essence pets: Use thematic or placeholder icons
            case FARM_FAIRY -> Material.ALLIUM;               // Purple flower
            case WHEAT_SPIRIT -> Material.WHEAT;
            case HARVEST_GOLEM -> Material.IRON_GOLEM_SPAWN_EGG;
            case ORE_SPRITE -> Material.LAPIS_LAZULI;
            case CRYSTAL_GOLEM -> Material.DIAMOND_BLOCK;
            case ANCIENT_MINER -> Material.NETHERITE_PICKAXE;
        };
        String color = switch (type) {
            case COW -> ChatColor.GREEN + "" + ChatColor.BOLD;
            case RABBIT -> ChatColor.AQUA + "" + ChatColor.BOLD;
            case CHICKEN -> ChatColor.YELLOW + "" + ChatColor.BOLD;
            case SILVERFISH -> ChatColor.GRAY + "" + ChatColor.BOLD;
            case BAT -> ChatColor.DARK_PURPLE + "" + ChatColor.BOLD;
            case ENDER_DRAGON -> ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD;
            // --- Essence pets
            case FARM_FAIRY -> ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD;
            case WHEAT_SPIRIT -> ChatColor.GOLD + "" + ChatColor.BOLD;
            case HARVEST_GOLEM -> ChatColor.WHITE + "" + ChatColor.BOLD;
            case ORE_SPRITE -> ChatColor.BLUE + "" + ChatColor.BOLD;
            case CRYSTAL_GOLEM -> ChatColor.AQUA + "" + ChatColor.BOLD;
            case ANCIENT_MINER -> ChatColor.DARK_GRAY + "" + ChatColor.BOLD;
        };
        String name = color + type.getDisplayName() + " Pet";
        int price = PET_PRICES.getOrDefault(type, 100_000);

        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);

        boolean unlocked = com.example.harvesterhoe.pets.PetManager.hasPet(p, type);

        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "Category: " + ChatColor.AQUA + capitalize(type.getCategory().name()));
        lore.add(" ");
        // Show base stats (auto XP/Essence)
        String boostLabel = type.getBoostType() == com.example.harvesterhoe.pets.PetBoostType.XP ? "XP Boost" : "Essence Boost";
        lore.add(ChatColor.DARK_AQUA + "Base " + boostLabel + ": "
                + ChatColor.AQUA + "+" + (int)(type.getBaseBoost() * 100) + "%");
        lore.add(ChatColor.DARK_AQUA + "Per Level: "
                + ChatColor.AQUA + "+" + (int)(type.getPerLevelBoost() * 100) + "%");
        lore.add(ChatColor.DARK_AQUA + "Max Level: " + ChatColor.AQUA + type.getMaxLevel());
        lore.add(" ");
        if (unlocked) {
            lore.add(ChatColor.GREEN + "" + ChatColor.BOLD + "Unlocked!");
            lore.add(ChatColor.GRAY + "Do " + ChatColor.AQUA + "/pet" + ChatColor.GRAY + " to equip.");
            lore.add(" ");
            lore.add(ChatColor.DARK_GRAY + "You already own this pet.");
        } else {
            NumberFormat nf = NumberFormat.getInstance();
            String formattedPrice = nf.format(price);
            lore.add(ChatColor.GRAY + "Price: " + ChatColor.WHITE + formattedPrice + " Essence");
            lore.add(" ");
            lore.add(ChatColor.YELLOW + "Click to buy!");
        }
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }


    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (!e.getView().getTitle().equals(ChatColor.AQUA + "" + ChatColor.BOLD + "Pet Shop")) return;
        e.setCancelled(true);

        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;

        String stripped = ChatColor.stripColor(clicked.getItemMeta().getDisplayName());
        PetType clickedType = null;
        for (PetType type : PetType.values()) {
            if (stripped.startsWith(type.getDisplayName() + " Pet")) {
                clickedType = type;
                break;
            }
        }
        if (clickedType == null) return;

        if (com.example.harvesterhoe.pets.PetManager.hasPet(p, clickedType)) {
            p.sendMessage(ChatColor.GREEN + "You already unlocked the " + clickedType.getDisplayName() + " Pet!");
            p.closeInventory();
            return;
        }
        int price = PET_PRICES.getOrDefault(clickedType, 100_000);
        double essence = EssenceManager.getEssence(p);
        if (essence < price) {
            p.sendMessage(ChatColor.RED + "You do not have enough essence for this pet.");
            p.closeInventory();
            return;
        }
        if (!EssenceManager.takeEssence(p, price)) {
            p.sendMessage(ChatColor.RED + "You do not have enough essence.");
            p.closeInventory();
            return;
        }
        com.example.harvesterhoe.pets.PetManager.unlockPet(p, clickedType);
        p.sendMessage(ChatColor.GREEN + "You bought a " + clickedType.getDisplayName() + " Pet!");
        p.sendMessage(ChatColor.GRAY + "Do " + ChatColor.AQUA + "/pet" + ChatColor.GRAY + " to equip it.");
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        p.closeInventory();
    }

    private static String capitalize(String str) {
        return str.substring(0, 1).toUpperCase() + str.substring(1).toLowerCase();
    }
}
