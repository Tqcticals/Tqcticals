package dev.tqcticals.mcmonitor.client.collect;

import net.fabricmc.loader.api.FabricLoader;

/** Reads the mod and Minecraft versions from the Fabric loader, with a safe fallback. */
public final class Versions {

    private Versions() {
    }

    public static final String MOD_ID = "mcmonitor";

    public static String modVersion() {
        return version(MOD_ID);
    }

    public static String minecraftVersion() {
        return version("minecraft");
    }

    private static String version(String modId) {
        try {
            return FabricLoader.getInstance()
                    .getModContainer(modId)
                    .map(container -> container.getMetadata().getVersion().getFriendlyString())
                    .orElse("unknown");
        } catch (RuntimeException ex) {
            return "unknown";
        }
    }
}
