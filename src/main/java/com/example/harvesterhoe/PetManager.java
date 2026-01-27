package com.example.harvesterhoe.pets;

import com.example.harvesterhoe.HarvesterHoe;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import com.example.harvesterhoe.pets.PetBoostType;
import java.io.File;
import java.io.IOException;
import java.util.*;

public class PetManager {

    // === STORAGE ===
    private static final Map<UUID, com.example.harvesterhoe.pets.PetType> equippedPets = new HashMap<>();
    private static final Map<UUID, Set<com.example.harvesterhoe.pets.PetType>> unlockedPets = new HashMap<>();
    private static final Map<UUID, Map<com.example.harvesterhoe.pets.PetType, Integer>> petLevels = new HashMap<>();
    private static final Map<UUID, Map<com.example.harvesterhoe.pets.PetType, Double>> petXp = new HashMap<>();


    public static void resetAllPets(UUID uuid) {
        // Remove from all memory maps
        equippedPets.remove(uuid);
        unlockedPets.remove(uuid);
        petLevels.remove(uuid);
        petXp.remove(uuid);

        // Remove from YAML
        if (data != null) {
            String base = "players." + uuid;
            data.set(base + ".unlocked", null);
            data.set(base + ".equipped", null);
            data.set(base + ".levels", null);
            data.set(base + ".xp", null);
            save();
        }
    }



    private static File file;
    private static FileConfiguration data;

    // === FILE SETUP ===
    public static void setup() {
        File folder = Bukkit.getPluginManager()
                .getPlugin("HarvesterHoe")
                .getDataFolder();
        if (!folder.exists()) folder.mkdirs();

        file = new File(folder, "player_pets.yml");
        if (!file.exists()) {
            try { file.createNewFile(); }
            catch (IOException e) { e.printStackTrace(); }
        }
        data = YamlConfiguration.loadConfiguration(file);
    }


    // Add this to PetManager.java, anywhere in the class
    public static void resetAllData() {
        equippedPets.clear();
        unlockedPets.clear();
        petLevels.clear();
        petXp.clear();
        if (data != null) data.set("players", null);
        save();
    }


    // === LOAD DATA ===
    public static void load() {
        equippedPets.clear();
        unlockedPets.clear();
        petLevels.clear();
        petXp.clear();

        if (!data.contains("players")) return;
        for (String uuidStr : data.getConfigurationSection("players").getKeys(false)) {
            UUID uuid = UUID.fromString(uuidStr);

            // Unlocked pets
            Set<com.example.harvesterhoe.pets.PetType> pets = new HashSet<>();
            for (String s : data.getStringList("players." + uuidStr + ".unlocked")) {
                try { pets.add(com.example.harvesterhoe.pets.PetType.valueOf(s)); } catch (Exception ignored) {}
            }
            unlockedPets.put(uuid, pets);

            // Equipped pet
            String eq = data.getString("players." + uuidStr + ".equipped");
            if (eq != null) {
                try { equippedPets.put(uuid, com.example.harvesterhoe.pets.PetType.valueOf(eq)); } catch (Exception ignored) {}
            }

            // Levels
            Map<com.example.harvesterhoe.pets.PetType, Integer> levels = new HashMap<>();
            if (data.contains("players." + uuidStr + ".levels")) {
                for (String key : data.getConfigurationSection("players." + uuidStr + ".levels").getKeys(false)) {
                    try {
                        levels.put(com.example.harvesterhoe.pets.PetType.valueOf(key),
                                data.getInt("players." + uuidStr + ".levels." + key));
                    } catch (Exception ignored) {}
                }
            }
            petLevels.put(uuid, levels);

            // XP
            Map<com.example.harvesterhoe.pets.PetType, Double> xpMap = new HashMap<>();
            if (data.contains("players." + uuidStr + ".xp")) {
                for (String key : data.getConfigurationSection("players." + uuidStr + ".xp").getKeys(false)) {
                    try {
                        xpMap.put(com.example.harvesterhoe.pets.PetType.valueOf(key),
                                data.getDouble("players." + uuidStr + ".xp." + key));
                    } catch (Exception ignored) {}
                }
            }
            petXp.put(uuid, xpMap);
        }
    }

    // === SAVE DATA ===
    public static void save() {
        data.set("players", null);
        for (UUID uuid : unlockedPets.keySet()) {
            String base = "players." + uuid;

            // Unlocked
            List<String> unlocked = new ArrayList<>();
            for (com.example.harvesterhoe.pets.PetType pt : unlockedPets.get(uuid)) unlocked.add(pt.name());
            data.set(base + ".unlocked", unlocked);

            // Equipped
            com.example.harvesterhoe.pets.PetType eq = equippedPets.get(uuid);
            if (eq != null) data.set(base + ".equipped", eq.name());

            // Levels
            if (petLevels.containsKey(uuid)) {
                for (Map.Entry<com.example.harvesterhoe.pets.PetType, Integer> e : petLevels.get(uuid).entrySet()) {
                    data.set(base + ".levels." + e.getKey().name(), e.getValue());
                }
            }
            // XP
            if (petXp.containsKey(uuid)) {
                for (Map.Entry<com.example.harvesterhoe.pets.PetType, Double> e : petXp.get(uuid).entrySet()) {
                    data.set(base + ".xp." + e.getKey().name(), e.getValue());
                }
            }
        }
        try { data.save(file); }
        catch (IOException e) { e.printStackTrace(); }
    }

    // === LEVELING ===
    public static double getXpForNextLevel(com.example.harvesterhoe.pets.PetType type, int level) {
        // Use your config as before, if you want leveling for both
        double base = 100;
        double perLevel = 50;
        return base + (level - 1) * perLevel;
    }

    public static int getLevel(Player player, com.example.harvesterhoe.pets.PetType type) {
        return petLevels.getOrDefault(player.getUniqueId(), Collections.emptyMap())
                .getOrDefault(type, 1);
    }
    public static double getXp(Player player, com.example.harvesterhoe.pets.PetType type) {
        return petXp.getOrDefault(player.getUniqueId(), Collections.emptyMap())
                .getOrDefault(type, 0.0);
    }
    public static void addXp(Player player, com.example.harvesterhoe.pets.PetType type, double amount) {
        if (!hasPet(player, type)) return;
        UUID uuid = player.getUniqueId();
        int level = getLevel(player, type);
        if (level >= type.getMaxLevel()) return;

        double xp = getXp(player, type) + amount;
        double required;

        while (level < type.getMaxLevel() && xp >= (required = getXpForNextLevel(type, level))) {
            xp -= required;
            level++;
            player.sendMessage(ChatColor.LIGHT_PURPLE +
                    "Your " + type.getDisplayName() +
                    " Pet leveled up to " + ChatColor.AQUA + "Level " + level);
        }
        if (level >= type.getMaxLevel()) xp = 0;

        petLevels.computeIfAbsent(uuid, k -> new HashMap<>()).put(type, level);
        petXp.computeIfAbsent(uuid, k -> new HashMap<>()).put(type, xp);
        save();
    }
    public static double getTotalXpBoost(Player player, com.example.harvesterhoe.pets.PetType type) {
        if (type.getBoostType() != PetBoostType.XP) return 0;
        int level = getLevel(player, type);
        return type.getBaseBoost() + type.getPerLevelBoost() * (level - 1);
    }
    public static double getTotalEssenceBoost(Player player, com.example.harvesterhoe.pets.PetType type) {
        if (type.getBoostType() != com.example.harvesterhoe.pets.PetBoostType.ESSENCE) return 0;
        int level = getLevel(player, type);
        return type.getBaseBoost() + type.getPerLevelBoost() * (level - 1);
    }

    // === PET CONTROL ===
    public static void unlockPet(Player player, com.example.harvesterhoe.pets.PetType type) {
        unlockedPets.computeIfAbsent(player.getUniqueId(), k -> new HashSet<>()).add(type);
        save();
    }
    public static boolean hasPet(Player player, com.example.harvesterhoe.pets.PetType type) {
        return unlockedPets.getOrDefault(player.getUniqueId(), Collections.emptySet())
                .contains(type);
    }
    public static Set<com.example.harvesterhoe.pets.PetType> getUnlockedPets(Player player) {
        return unlockedPets.getOrDefault(player.getUniqueId(), Collections.emptySet());
    }
    public static void equipPet(Player player, com.example.harvesterhoe.pets.PetType type) {
        if (!hasPet(player, type)) return;
        equippedPets.put(player.getUniqueId(), type);
        save();
    }
    public static void unequipPet(Player player) {
        equippedPets.remove(player.getUniqueId());
        save();
    }
    public static com.example.harvesterhoe.pets.PetType getEquippedPet(Player player) {
        return equippedPets.get(player.getUniqueId());
    }
}
