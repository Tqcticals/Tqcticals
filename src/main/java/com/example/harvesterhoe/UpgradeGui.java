package com.example.harvesterhoe;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class UpgradeGui {

    /* =========================
       CONFIG ACCESS
       ========================= */

    private static FileConfiguration gui() {
        return HarvesterHoe.getInstance().getGuiConfig();
    }

    public static String getTitle() {
        return gui().getString("upgrade-gui.title", "&3&l✦ Harvester Hoe Upgrades ✦");
    }

    public static int getHoeSlot() {
        return gui().getInt("upgrade-gui.hoe-slot", 4);
    }

    public static int getPrestigeSlot() {
        return gui().getInt("upgrade-gui.prestige-slot", 31);
    }
    public static int getAutoprestigeSlot() {
        return gui().getInt("upgrade-gui.autoprestige-slot", 29); // Pick a free slot!
    }

    public static List<Integer> getEnchantSlots() {
        return gui().getIntegerList("upgrade-gui.enchant-slots");
    }
    public static int getCropInfoSlot() {
        return gui().getInt("upgrade-gui.cropinfo-slot", 5); // Pick a free slot!
    }

    private static Material getIcon(String key) {
        String mat = gui().getString("upgrade-gui.icons." + key, "ENCHANTED_BOOK");
        Material m = Material.matchMaterial(mat);
        return m != null ? m : Material.ENCHANTED_BOOK;
    }

    /* =========================
       OPEN GUI
       ========================= */

    public static void open(Player player) {
        ItemStack hoe = player.getInventory().getItemInMainHand();
        if (!HoeManager.isCustomHoe(hoe)) return;

        // Apply color to title
        Inventory inv = Bukkit.createInventory(null, 36, ChatColor.translateAlternateColorCodes('&', getTitle()));

        // Fill background for a premium look
        ItemStack bg = new ItemStack(Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        ItemMeta bgMeta = bg.getItemMeta();
        bgMeta.setDisplayName(" ");
        bg.setItemMeta(bgMeta);
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, bg);

        /* === Hoe Preview === */
        inv.setItem(getHoeSlot(), hoe.clone());

        /* === Crop Info Button === */
        ItemStack cropInfo = new ItemStack(Material.EMERALD_BLOCK);
        ItemMeta cim = cropInfo.getItemMeta();
        if (cim != null) {
            cim.setDisplayName(ChatColor.GREEN + "" + ChatColor.BOLD + "✦ Crop Info ✦");
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "View all crop unlocks & rewards!");
            lore.add(ChatColor.YELLOW + "See XP, Money, Essence, Prestige, etc.");
            lore.add("");
            lore.add(ChatColor.AQUA + "Click to view all crop info.");
            cim.setLore(lore);
            cropInfo.setItemMeta(cim);
        }
        inv.setItem(getCropInfoSlot(), cropInfo);


        /* === Prestige Button === */
        ItemStack prestige = new ItemStack(Material.NETHER_STAR);
        ItemMeta pm = prestige.getItemMeta();
        if (pm != null) {
            pm.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "✦ "
                    + ChatColor.YELLOW + "" + ChatColor.BOLD + "Prestige Hoe "
                    + ChatColor.GOLD + "" + ChatColor.BOLD + "✦");

            List<String> prestigeLore = new ArrayList<>();
            prestigeLore.add(ChatColor.DARK_GRAY + "➖➖➖➖➖➖➖➖➖");
            prestigeLore.add(ChatColor.GRAY + "Prestige resets your hoe's level,");
            prestigeLore.add(ChatColor.GRAY + "increases its max level, and");
            prestigeLore.add(ChatColor.GRAY + "unlocks better crops & rewards!");
            prestigeLore.add("");
            prestigeLore.add(ChatColor.YELLOW + "" + ChatColor.BOLD + "Click to Prestige!");
            prestigeLore.add(ChatColor.DARK_GRAY + "➖➖➖➖➖➖➖➖➖");
            pm.setLore(prestigeLore);
            prestige.setItemMeta(pm);
        }
        inv.setItem(getPrestigeSlot(), prestige);


        // === Autoprestige Toggle Button ===
        boolean autoprestige = HarvesterHoe.getInstance().isAutoprestige(player);
        ItemStack apToggle = new ItemStack(autoprestige ? Material.LIME_DYE : Material.GRAY_DYE);
        ItemMeta apMeta = apToggle.getItemMeta();
        if (apMeta != null) {
            apMeta.setDisplayName((autoprestige ? ChatColor.GREEN : ChatColor.GRAY)
                    + "Autoprestige: " + (autoprestige ? "ON" : "OFF"));
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.YELLOW + "Automatically prestige your hoe when possible.");
            lore.add(ChatColor.GRAY + "Click to toggle!");
            apMeta.setLore(lore);
            apToggle.setItemMeta(apMeta);
        }
        inv.setItem(getAutoprestigeSlot(), apToggle);


        /* === Enchants === */
        ConfigurationSection enchants = Bukkit.getPluginManager()
                .getPlugin("HarvesterHoe")
                .getConfig()
                .getConfigurationSection("enchants");

        if (enchants == null) return;

        List<Integer> slots = getEnchantSlots();
        int index = 0;

        for (String key : enchants.getKeys(false)) {
            if (index >= slots.size()) break;

            ConfigurationSection sec = enchants.getConfigurationSection(key);
            if (sec == null) continue;

            int level = EnchantUtil.getEnchantLevel(hoe, CustomEnchant.fromConfigKey(key));
            int max = sec.getInt("max-level", 1);

            ItemStack item = new ItemStack(getIcon(key));
            ItemMeta meta = item.getItemMeta();
            if (meta == null) continue;

            String displayName = sec.getString("display", key);
            meta.setDisplayName(ChatColor.AQUA + "" + ChatColor.BOLD + "✧ " + displayName + " ✧");

            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.DARK_GRAY + "➖➖➖➖➖➖➖➖");
            lore.add(ChatColor.GRAY + "Level: " + ChatColor.AQUA + level + ChatColor.GRAY + " / " + ChatColor.AQUA + max);

            // Add config-based or hardcoded description
            String desc = sec.getString("description");
            if (desc != null) {
                lore.add(ChatColor.WHITE + desc);
            } else {
                switch (key) {
                    case "autosell" -> lore.add(ChatColor.GOLD + "Auto-sell crops for Essence & Money.");
                    case "fortune" -> lore.add(ChatColor.GOLD + "Increase your crop yields.");
                    case "crops_booster" -> lore.add(ChatColor.GOLD + "Chance to boost harvested crops.");
                    case "essence_finder" -> lore.add(ChatColor.GOLD + "Find extra Essence from crops.");
                    case "key_finder" -> lore.add(ChatColor.GOLD + "Chance to win keys!");
                    case "money_booster" -> lore.add(ChatColor.GOLD + "Boost all crop profits.");
                    case "essence_booster" -> lore.add(ChatColor.GOLD + "Boost all Essence gains.");
                    case "enchant_proc_booster" -> lore.add(ChatColor.GOLD + "Boosts chance of all procs.");
                    case "airstrike" -> lore.add(ChatColor.GOLD + "Summon " + ChatColor.YELLOW + "Lightning" + ChatColor.GOLD + " for bonus Essence!");
                    default -> lore.add(ChatColor.GRAY + "Upgrade your hoe with this enchant.");
                }
            }

            lore.add(ChatColor.DARK_GRAY + "➖➖➖➖➖➖➖➖");

            if (level >= max) {
                lore.add(ChatColor.GREEN + "" + ChatColor.BOLD + "MAXED OUT!");
            } else {
                int base = sec.getConfigurationSection("cost").getInt("base", 100);
                int per = sec.getConfigurationSection("cost").getInt("per-level", 0);
                int nextCost = base + per * level;
                lore.add(ChatColor.YELLOW + "" + ChatColor.BOLD + "Next Level: " +
                        ChatColor.AQUA + EssenceManager.formatAbbreviated(nextCost) + ChatColor.YELLOW + " Essence");
                lore.add(ChatColor.GRAY + "Click to upgrade!");
            }

            lore.add("");
            lore.add(ChatColor.DARK_GRAY + "Your Essence: " + ChatColor.AQUA + EssenceManager.formatAbbreviated(EssenceManager.getEssence(player)));
            meta.setLore(lore);
            item.setItemMeta(meta);

            inv.setItem(slots.get(index++), item);
        }
        player.openInventory(inv);
    }

    /* =========================
       CLICK HANDLER
       ========================= */

    public static void handleClick(InventoryClickEvent e, Player player) {
        int slot = e.getRawSlot();

        // Prestige
        if (slot == getPrestigeSlot()) {
            PrestigeConfirmGui.open(player, player.getInventory().getItemInMainHand());
            return;
        }

        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;

        String name = clicked.getItemMeta().getDisplayName();
        if (name == null) return;

        if (slot == getCropInfoSlot()) {
            player.closeInventory();

            Bukkit.getScheduler().runTaskLater(
                    HarvesterHoe.getInstance(),
                    () -> CropInfoGui.open(player),
                    1L
            );
            return;
        }


        if (slot == getAutoprestigeSlot()) {
            boolean current = HarvesterHoe.getInstance().isAutoprestige(player);
            HarvesterHoe.getInstance().setAutoprestige(player, !current);
            player.sendMessage(ChatColor.AQUA + "Autoprestige " + (current ? "disabled" : "enabled") + "!");
            // Reopen the GUI to update button state
            Bukkit.getScheduler().runTaskLater(
                    HarvesterHoe.getInstance(),
                    () -> UpgradeGui.open(player),
                    1L
            );
            return;
        }


        ConfigurationSection enchants = Bukkit.getPluginManager()
                .getPlugin("HarvesterHoe")
                .getConfig()
                .getConfigurationSection("enchants");

        if (enchants == null) return;

        for (String key : enchants.getKeys(false)) {
            String display = enchants.getString(key + ".display", key);
            if (name.contains(display)) {
                UpgradeSubmenu.open(player, key, player.getInventory().getItemInMainHand());
                return;
            }
        }
    }


    /* =========================
       HELPERS
       ========================= */

    public static boolean isUpgradeGuiTitle(String title) {
        return title != null && title.equals(ChatColor.translateAlternateColorCodes('&', getTitle()));
    }

    public static void cleanup(Player player) {
        // nothing needed
    }
}
