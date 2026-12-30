package com.skyblockexp.ezcrates.bukkit;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** One editor screen: buttons and what they do. Nothing in it can be taken out. */
final class EditorMenu implements InventoryHolder {
    private final Inventory inventory;
    private final Map<Integer, BiConsumer<Player, ClickType>> actions = new HashMap<>();
    /** What clicking an item in the player's own inventory does, or null for nothing. */
    private BiConsumer<Player, ItemStack> ownItem;

    EditorMenu(int size, String title) {
        inventory = Bukkit.createInventory(this, size, Component.text(title));
    }

    void button(int slot, ItemStack icon, BiConsumer<Player, ClickType> action) {
        inventory.setItem(slot, icon);
        if (action != null) {
            actions.put(slot, action);
        }
    }

    void button(int slot, Material material, String name, List<String> lore, BiConsumer<Player, ClickType> action) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(line(name, NamedTextColor.WHITE));
            meta.lore(lore.stream().map(text -> line(text, NamedTextColor.GRAY)).toList());
        });
        button(slot, item, action);
    }

    void onOwnItem(BiConsumer<Player, ItemStack> handler) {
        ownItem = handler;
    }

    BiConsumer<Player, ClickType> action(int slot) {
        return actions.get(slot);
    }

    BiConsumer<Player, ItemStack> ownItemAction() {
        return ownItem;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
