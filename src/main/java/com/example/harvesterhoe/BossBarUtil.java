package com.example.harvesterhoe;

import com.example.harvesterhoe.mining.MiningEvents;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BossBarUtil {

    private static final Map<UUID, BossBar> xpBars = new HashMap<>();
    private static final Map<UUID, BossBar> tempBars = new HashMap<>();

    /* ================= TEMP PROC BAR ================= */

    public static void showTempBossBar(Player player, String message, BarColor color, int durationTicks) {
        UUID uuid = player.getUniqueId();

        BossBar old = tempBars.remove(uuid);
        if (old != null) old.removeAll();

        BossBar bar = Bukkit.createBossBar(message, color, BarStyle.SOLID);
        bar.addPlayer(player);
        tempBars.put(uuid, bar);

        Bukkit.getScheduler().runTaskLater(HarvesterHoe.getInstance(), () -> {
            BossBar current = tempBars.get(uuid);
            if (current == bar) {
                bar.removeAll();
                tempBars.remove(uuid);
            }
        }, Math.max(durationTicks, 100L));
    }

    public static void removeTempBar(Player player) {
        UUID uuid = player.getUniqueId();
        BossBar bar = tempBars.remove(uuid);
        if (bar != null) bar.removeAll();
    }

    /* ================= HOE XP / REBIRTH BAR ================= */

    public static void setXPBar(Player player, int level, double xp, double xpNeeded, int rebirth) {
        UUID uuid = player.getUniqueId();

        // 🔥 FIX: find hoe ANYWHERE in inventory
        ItemStack hoe = MiningEvents.getHoeFromPlayer(player);

        int maxLevel = 0;
        if (hoe != null && HoeManager.isCustomHoe(hoe)) {
            maxLevel = HoeManager.getMaxLevel(hoe);
        }

        BossBar bar = xpBars.get(uuid);

        double displayXP = xp;
        if (maxLevel > 0 && level >= maxLevel) {
            displayXP = xpNeeded;
        }

        double progress = xpNeeded <= 0
                ? 1.0
                : Math.min(1.0, displayXP / xpNeeded);

        String title =
                ChatColor.AQUA + "Level " + ChatColor.BOLD + level +
                        ChatColor.AQUA + "/" + ChatColor.BOLD + maxLevel +
                        ChatColor.GRAY + " | " +
                        ChatColor.LIGHT_PURPLE + "Rebirth " + ChatColor.BOLD + rebirth +
                        ChatColor.GRAY + " | " +
                        ChatColor.GREEN + EssenceManager.formatAbbreviated(displayXP) +
                        ChatColor.GRAY + "/" +
                        ChatColor.GREEN + EssenceManager.formatAbbreviated(xpNeeded) +
                        ChatColor.GREEN + " XP";

        if (bar == null) {
            bar = Bukkit.createBossBar(title, BarColor.BLUE, BarStyle.SOLID);
            xpBars.put(uuid, bar);
            bar.addPlayer(player);
        } else {
            bar.setTitle(title);
        }

        bar.setProgress(progress);
        bar.setVisible(true);
    }

    /* ================= CLEANUP ================= */

    public static void clearAll() {
        xpBars.values().forEach(BossBar::removeAll);
        xpBars.clear();

        tempBars.values().forEach(BossBar::removeAll);
        tempBars.clear();
    }

    public static void removeXPBar(Player player) {
        UUID uuid = player.getUniqueId();
        BossBar bar = xpBars.remove(uuid);
        if (bar != null) bar.removeAll();
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        removeXPBar(event.getPlayer());
        removeTempBar(event.getPlayer());
    }
}
