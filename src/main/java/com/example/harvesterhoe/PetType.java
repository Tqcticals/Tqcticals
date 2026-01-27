package com.example.harvesterhoe.pets;
import com.example.harvesterhoe.pets.PetBoostType;
public enum PetType {

    // ===== FARMING PETS =====
    CHICKEN("Chicken", PetCategory.FARMING, PetBoostType.XP, 0.10, 0.02, 25,
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNzE5OTc4NTI5MzFlMmY4ZmJjZjlmMThjYTM3ODljNDU2NWU1MWQxZjk4ZjBjYWYwMTc2Y2YzZTg2NmMxNDQ5YSJ9fX0="),
    COW("Cow", PetCategory.FARMING, PetBoostType.XP, 0.20, 0.03, 50,
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOGY4Y2UzOTE1YTIxMTY4ZDgzOTQyMTQ1NTJjZGI1NjUyZTg1NWU5ZTM4MjAwMWQ1OTY5NzJmZTNjMDA5ZWE3ZCJ9fX0="),
    RABBIT("Rabbit", PetCategory.FARMING, PetBoostType.XP, 0.30, 0.04, 100,
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNTQzY2QxMzFmYzExZGYxZDczOTc5MzYyN2QxMGFmY2E0MzgyNWFjYWNlM2Y3OWQ1MmQ4OWMyZTM2YjE3M2QyIn19fQ=="),

    // ===== FARMING ESSENCE PETS =====
    FARM_FAIRY("Farm Fairy", PetCategory.FARMING, PetBoostType.ESSENCE, 0.05, 0.01, 100, "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYjU5MmU4MWJmYTZkZGQxZWEzNDM5ODc2YzU1MDllYzA4OTE1ZDE0MWYwMTFhZDZjZTQyYWY1NDgyN2I5NGJkYiJ9fX0="),
    WHEAT_SPIRIT("Wheat Spirit", PetCategory.FARMING, PetBoostType.ESSENCE, 0.10, 0.015, 120, "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYTkzM2NlYjllYjdkZWRkOWFhNDQwNmYyMDI5Y2YyN2Q5OWFmMzZiYWJiZDQ1OTUwYjFiMjNhYTcyNjhjZWM5MyJ9fX0="),
    HARVEST_GOLEM("Harvest Golem", PetCategory.FARMING, PetBoostType.ESSENCE, 0.20, 0.02, 150, "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYjY5ZDBkNDcxMTE1M2EwODljNTU2N2E3NDliMjc4NzljNzY5ZDNiZGNlYTZmZGE5ZDZmNjZlOTNkZDhjNDUxMiJ9fX0="),

    // ===== MINING PETS =====
    SILVERFISH("Silverfish", PetCategory.MINING, PetBoostType.XP, 0.12, 0.03, 75,
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYmZlMTMyMzdlMTEwOWNhYjcyNjRkYzUzYjBhYTY5N2NmOWE3YzYyYzk4NGEyNjlmYjA3NTVhMjg4OTEyYmJjYSJ9fX0="),
    BAT("Bat", PetCategory.MINING, PetBoostType.XP, 0.25, 0.04, 100,
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNDg0MmM3OTI5NmJjYjI4ZmRkMjE5ZGQ2OTZiZWQzMDVkOWMwMzlkMDdmNzE1MDdkZTU3MDdlNGZlN2I5MzNlZiJ9fX0="),
    ENDER_DRAGON("Ender Dragon", PetCategory.MINING, PetBoostType.XP, 0.50, 0.06, 150,
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNmM2YzExYmZhNTQxNzFlOWIyNThlOTU0YTNmNjViYjY0MmMyNmFjZWQzYjk4ZmZiZjI4ZTA1OTY2ZGU5NmUyYiJ9fX0="),

    // ===== MINING ESSENCE PETS =====
    ORE_SPRITE("Ore Sprite", PetCategory.MINING, PetBoostType.ESSENCE, 0.07, 0.01, 100, "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNDAwZmIyY2M1ZGRiZmZkNTYzYTYxOWU4NWEwZWFhODEzMDFhYmMxZTJiYjI3M2ZhYTFmNjgwMjcwYjBiNWExYyJ9fX0="),
    CRYSTAL_GOLEM("Crystal Golem", PetCategory.MINING, PetBoostType.ESSENCE, 0.15, 0.02, 125, "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTQ4MzYwZDcwOWEyNjEyMGQ2MTNhOWYwNTQ0NzQ2ZDhiZTVkMjRhMDVjYWQ2MDg2YThhOTMwYzJiYmQ2YjkyMiJ9fX0="),
    ANCIENT_MINER("Ancient Miner", PetCategory.MINING, com.example.harvesterhoe.pets.PetBoostType.ESSENCE, 0.30, 0.03, 150, "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYTIzNmIwZTYzZWNiYmUyYTAwOTBlNGJkNGYwNDNkMzZiNjA2OGQyNWJiOTgxMzg5NzY1NDUwZDhkN2VlNmQ4YyJ9fX0=");

    // =========================

    public enum PetCategory { FARMING, MINING }

    private final String displayName;
    private final PetCategory category;
    private final PetBoostType boostType;
    private final double baseBoost;
    private final double perLevelBoost;
    private final int maxLevel;
    private final String base64Skin;

    PetType(String displayName, PetCategory category, PetBoostType boostType,
            double baseBoost, double perLevelBoost, int maxLevel, String base64Skin) {
        this.displayName = displayName;
        this.category = category;
        this.boostType = boostType;
        this.baseBoost = baseBoost;
        this.perLevelBoost = perLevelBoost;
        this.maxLevel = maxLevel;
        this.base64Skin = base64Skin;
    }

    public String getDisplayName() { return displayName; }
    public PetCategory getCategory() { return category; }
    public PetBoostType getBoostType() { return boostType; }
    public double getBaseBoost() { return baseBoost; }
    public double getPerLevelBoost() { return perLevelBoost; }
    public int getMaxLevel() { return maxLevel; }
    public String getBase64Skin() { return base64Skin; }

    public static PetType fromName(String name) {
        for (PetType type : values()) {
            if (type.displayName.equalsIgnoreCase(name)) return type;
        }
        return null;
    }
}
