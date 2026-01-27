package com.example.harvesterhoe.essencegen;

import com.example.harvesterhoe.EssenceManager;
import com.example.harvesterhoe.HarvesterHoe;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.*;

public class EssenceGeneratorManager {

    private static final Map<Location, EssenceGeneratorData> generators = new HashMap<>();
    private static File file;

    public static void loadAll() {
        file = new File(HarvesterHoe.getInstance().getDataFolder(), "generators.yml");
        if (!file.exists()) return;

        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        for (String key : cfg.getKeys(false)) {
            UUID owner = UUID.fromString(cfg.getString(key + ".owner"));
            int level = cfg.getInt(key + ".level");

            String[] split = key.split(",");
            Location loc = new Location(
                    Bukkit.getWorld(split[0]),
                    Integer.parseInt(split[1]),
                    Integer.parseInt(split[2]),
                    Integer.parseInt(split[3])
            );
            generators.put(loc, new EssenceGeneratorData(owner, loc, level));
        }
    }




    public static void saveAll() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (EssenceGeneratorData gen : generators.values()) {
            Location l = gen.getLocation();
            String key = l.getWorld().getName() + "," +
                    l.getBlockX() + "," +
                    l.getBlockY() + "," +
                    l.getBlockZ();

            cfg.set(key + ".owner", gen.getOwner().toString());
            cfg.set(key + ".level", gen.getLevel());
        }
        try { cfg.save(file); } catch (Exception ignored) {}
    }

    public static void add(EssenceGeneratorData gen) {
        generators.put(gen.getLocation(), gen);
    }

    public static void tickAllGenerators() {
        for (EssenceGeneratorData gen : generators.values()) {
            gen.decrementTimer();
            HologramManager.updateHologram(
                    gen.getLocation(),
                    gen.getLevel(),
                    gen.getSecondsLeft(),
                    gen.getEssenceAmount()
            );
            if (gen.getSecondsLeft() <= 0) {
                gen.resetTimer();
                Player p = Bukkit.getPlayer(gen.getOwner());
                if (p != null) EssenceManager.addEssence(p, gen.getEssenceAmount());
            }
        }
    }

    public static void remove(Location loc) {
        generators.remove(loc);
    }

    public static EssenceGeneratorData get(Location loc) {
        return generators.get(loc);
    }



    public static void payoutAll() {
        for (EssenceGeneratorData gen : generators.values()) {
            Player p = Bukkit.getPlayer(gen.getOwner());
            if (p == null) continue;

            double amount = 100 * gen.getLevel();
            EssenceManager.addEssence(p, amount);
        }
    }
}
