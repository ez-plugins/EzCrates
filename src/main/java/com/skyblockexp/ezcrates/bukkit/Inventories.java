package com.skyblockexp.ezcrates.bukkit;

import java.util.Arrays;
import java.util.List;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

final class Inventories {
    private Inventories() {
    }

    /** Whether all items fit in the main inventory, so a reward is given whole or not at all. */
    static boolean fits(PlayerInventory inventory, List<ItemStack> items) {
        ItemStack[] slots = Arrays.stream(inventory.getStorageContents())
                .map(slot -> slot == null || slot.getType().isAir() ? null : slot.clone())
                .toArray(ItemStack[]::new);
        for (ItemStack item : items) {
            int left = item.getAmount();
            for (int i = 0; i < slots.length && left > 0; i++) {
                if (slots[i] != null && slots[i].isSimilar(item)) {
                    int moved = Math.max(0, Math.min(left, slots[i].getMaxStackSize() - slots[i].getAmount()));
                    slots[i].setAmount(slots[i].getAmount() + moved);
                    left -= moved;
                }
            }
            for (int i = 0; i < slots.length && left > 0; i++) {
                if (slots[i] == null) {
                    slots[i] = item.clone();
                    slots[i].setAmount(Math.min(left, item.getMaxStackSize()));
                    left -= slots[i].getAmount();
                }
            }
            if (left > 0) {
                return false;
            }
        }
        return true;
    }
}
