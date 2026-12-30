package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.core.Crate;
import com.skyblockexp.ezcrates.core.Reward;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** A read-only list of a crate's rewards and their odds. It never touches keys or claims. */
final class PreviewMenu implements InventoryHolder {
    static final int PAGE = 45;
    static final int PREVIOUS = 45;
    static final int NEXT = 53;

    private final CrateConfig config;
    private final int page;
    private final Inventory inventory;

    private PreviewMenu(CrateConfig config, int page) {
        this.config = config;
        this.page = page;
        List<Reward> rewards = config.crate().rewards();
        boolean paged = rewards.size() > PAGE;
        int size = paged ? 54 : (rewards.size() + 8) / 9 * 9;
        inventory = Bukkit.createInventory(this, size, config.name());
        for (int slot = 0; slot < PAGE && page * PAGE + slot < rewards.size(); slot++) {
            inventory.setItem(slot, entry(config, rewards.get(page * PAGE + slot)));
        }
        if (page > 0) {
            inventory.setItem(PREVIOUS, button("Previous page"));
        }
        if ((page + 1) * PAGE < rewards.size()) {
            inventory.setItem(NEXT, button("Next page"));
        }
    }

    static void open(Player player, CrateConfig config) {
        player.openInventory(new PreviewMenu(config, 0).inventory);
    }

    /** Handles a click that has already been cancelled. */
    void click(Player player, int slot) {
        ItemStack item = slot >= PAGE && slot < inventory.getSize() ? inventory.getItem(slot) : null;
        if (item != null) {
            player.openInventory(new PreviewMenu(config, page + (slot == NEXT ? 1 : -1)).inventory);
        }
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /** The chance of a reward as a percentage, from the same weights the picker uses. */
    static String odds(Crate crate, Reward reward) {
        double percent = crate.chance(reward) * 100;
        if (percent < 0.01) {
            return "<0.01%";
        }
        DecimalFormat format = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(percent) + "%";
    }

    private static ItemStack entry(CrateConfig config, Reward reward) {
        ItemStack icon = config.icon(reward.id());
        List<Component> lore = new ArrayList<>(icon.lore() == null ? List.of() : icon.lore());
        if (reward.type() == Reward.Type.ITEM && reward.data().size() > 1) {
            for (String data : reward.data()) {
                ItemStack item = ItemStack.deserializeBytes(Base64.getDecoder().decode(data));
                lore.add(plain(item.getAmount() + "x ", NamedTextColor.GRAY).append(item.effectiveName()));
            }
        }
        lore.add(plain("Chance: " + odds(config.crate(), reward), NamedTextColor.YELLOW));
        icon.lore(lore);
        return icon;
    }

    private static ItemStack button(String label) {
        ItemStack item = new ItemStack(Material.ARROW);
        item.editMeta(meta -> meta.displayName(plain(label, NamedTextColor.WHITE)));
        return item;
    }

    private static Component plain(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
