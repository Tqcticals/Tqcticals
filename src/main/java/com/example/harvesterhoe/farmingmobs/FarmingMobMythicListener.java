package com.example.harvesterhoe.farmingmobs;

import com.example.harvesterhoe.HarvesterHoe;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.UUID;

public class FarmingMobMythicListener implements Listener {

    @EventHandler
    public void onMythicMobSpawn(io.lumine.mythic.bukkit.events.MythicMobSpawnEvent event) {
        String mobType = event.getMobType().getInternalName();

        // Always cast to LivingEntity!
        LivingEntity mobEntity = (LivingEntity) event.getEntity();
        mobEntity.setRemoveWhenFarAway(false);

        for (UUID player : HarvesterHoe.pendingMobType.keySet()) {
            if (HarvesterHoe.pendingMobType.get(player).equalsIgnoreCase(mobType)) {
                UUID mob = mobEntity.getUniqueId();
                FarmingMobTracker.add(player, mob);
                HarvesterHoe.pendingMobType.remove(player);

                // Add your despawn timer (see previous message)
                long despawnDelayTicks = 20L * 60; // 60 seconds
                UUID mobUUID = mobEntity.getUniqueId();

                Bukkit.getScheduler().runTaskLater(HarvesterHoe.getInstance(), () -> {
                    if (!mobEntity.isDead() && mobEntity.isValid()) {
                        mobEntity.remove();
                        FarmingMobTracker.removeByMob(mobUUID);
                    }
                }, despawnDelayTicks);

                break;
            }
        }
    }


    @EventHandler
    public void onMythicMobDeath(io.lumine.mythic.bukkit.events.MythicMobDeathEvent event) {
        String mobType = event.getMobType().getInternalName();
        if (mobType.startsWith("FarmingZombie")) {
            UUID mob = event.getEntity().getUniqueId();
            FarmingMobTracker.removeByMob(mob);
        }
    }

    @EventHandler
    public void onMythicMobDespawn(io.lumine.mythic.bukkit.events.MythicMobDespawnEvent event) {
        String mobType = event.getMobType().getInternalName();
        if (mobType.startsWith("FarmingZombie")) {
            UUID mob = event.getEntity().getUniqueId();
            FarmingMobTracker.removeByMob(mob);
        }
    }
}
