package com.example.harvesterhoe.util;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;

import java.net.URL;
import java.util.Base64;
import java.util.UUID;

public class SkullUtil {

    public static ItemStack createHead(String displayName, String base64, String... lore) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();

        meta.setDisplayName(displayName);

        if (lore.length > 0) {
            meta.setLore(java.util.Arrays.asList(lore));
        }

        try {
            // Decode base64 to extract the skin URL
            String decoded = new String(Base64.getDecoder().decode(base64));
            String url = decoded.split("\"url\":\"")[1].split("\"")[0];

            PlayerProfile profile = Bukkit.createPlayerProfile(UUID.randomUUID());
            PlayerTextures textures = profile.getTextures();
            textures.setSkin(new URL(url));
            profile.setTextures(textures);

            meta.setOwnerProfile(profile);
        } catch (Exception e) {
            e.printStackTrace();
        }

        head.setItemMeta(meta);
        return head;
    }
}
