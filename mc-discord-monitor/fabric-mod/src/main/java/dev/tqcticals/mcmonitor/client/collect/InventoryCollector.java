package dev.tqcticals.mcmonitor.client.collect;

import dev.tqcticals.mcmonitor.client.config.ModConfig;
import dev.tqcticals.mcmonitor.client.protocol.Payloads;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Produces the text-only inventory summary.
 *
 * <p>Slot numbering follows vanilla's player inventory layout, which is stable across versions:
 * <ul>
 *   <li>0-8: hotbar</li>
 *   <li>9-35: main inventory</li>
 *   <li>36-39: armor (boots, leggings, chestplate, helmet)</li>
 *   <li>40: offhand</li>
 * </ul>
 *
 * <p>Only the display name, count and durability are read. Item NBT / component data is
 * deliberately not touched: it can contain arbitrary text written by other players, it is large,
 * and none of it is needed for a "what am I carrying" summary.
 */
public final class InventoryCollector {

    private static final int HOTBAR_END = 8;
    private static final int MAIN_END = 35;
    private static final int ARMOR_START = 36;
    private static final int ARMOR_END = 39;
    private static final int OFFHAND_SLOT = 40;

    /** Hard cap on reported entries, so a modded inventory cannot produce an unbounded payload. */
    private static final int MAX_ENTRIES = 64;

    private InventoryCollector() {
    }

    /**
     * Reads the player's inventory. Must be called on the client thread.
     *
     * @return the summary, or null if inventory sharing is disabled or there is no player
     */
    public static Payloads.Inventory collect(LocalPlayer player, ModConfig config) {
        if (player == null || !Boolean.TRUE.equals(config.privacy.shareInventory)) {
            return null;
        }

        Inventory inventory = player.getInventory();
        Payloads.Inventory result = new Payloads.Inventory();
        int empty = 0;

        int size = Math.min(inventory.getContainerSize(), OFFHAND_SLOT + 1);
        for (int slot = 0; slot < size; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.isEmpty()) {
                empty++;
                continue;
            }
            if (result.items.size() >= MAX_ENTRIES) {
                break;
            }
            Payloads.ItemEntry entry = new Payloads.ItemEntry();
            entry.slot = slot;
            entry.section = sectionFor(slot);
            entry.name = stack.getHoverName().getString();
            entry.count = stack.getCount();
            if (stack.isDamageableItem()) {
                entry.damage = stack.getDamageValue();
                entry.maxDamage = stack.getMaxDamage();
            }
            entry.enchanted = stack.isEnchanted();
            result.items.add(entry);
        }

        result.emptySlots = empty;
        if (Boolean.TRUE.equals(config.privacy.shareHeldItem)) {
            ItemStack held = player.getMainHandItem();
            result.selectedItem = held.isEmpty() ? "empty hand" : StatusCollector.describeStack(held);
        }
        return result;
    }

    private static String sectionFor(int slot) {
        if (slot <= HOTBAR_END) {
            return "hotbar";
        }
        if (slot <= MAIN_END) {
            return "main";
        }
        if (slot >= ARMOR_START && slot <= ARMOR_END) {
            return "armor";
        }
        if (slot == OFFHAND_SLOT) {
            return "offhand";
        }
        return "main";
    }
}
