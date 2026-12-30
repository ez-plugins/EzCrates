package com.skyblockexp.ezcrates.bukkit;

import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Physical keys, recognised only by hidden item data. Each one carries its own serial, which opens a
 * crate once; copies of the item carry the same serial.
 */
final class Keys {
    private final NamespacedKey tag;
    private final NamespacedKey serialTag;

    Keys(Plugin plugin) {
        tag = new NamespacedKey(plugin, "key");
        serialTag = new NamespacedKey(plugin, "serial");
    }

    ItemStack create(CrateConfig config, UUID serial) {
        ItemStack item = new ItemStack(config.keyMaterial());
        item.editMeta(meta -> {
            meta.displayName(config.keyName());
            meta.getPersistentDataContainer().set(tag, PersistentDataType.STRING, config.crate().id());
            meta.getPersistentDataContainer().set(serialTag, PersistentDataType.STRING, serial.toString());
        });
        return item;
    }

    /** The crate this item opens, or null if it is not a key. */
    String crateOf(ItemStack item) {
        return read(item, tag);
    }

    /** The key's serial, or null if it has none. */
    UUID serialOf(ItemStack item) {
        String serial = read(item, serialTag);
        try {
            return serial == null ? null : UUID.fromString(serial);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String read(ItemStack item, NamespacedKey key) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }
}
