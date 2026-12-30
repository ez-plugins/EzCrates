package com.skyblockexp.ezcrates.bukkit.animation;

import com.skyblockexp.ezcrates.core.animation.ParticlePreset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.plugin.Plugin;

/** Entry point for opening animations: the menu first, then the particles around the crate. */
public final class Animations implements Listener {
    private final Plugin plugin;
    private final Set<OpeningMenu> menus = ConcurrentHashMap.newKeySet();

    public Animations(Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Spins the menu. Must run on the player's thread. Exactly one callback runs, unless the plugin stops.
     *
     * @param prize icon of the reward already won
     * @param decoy supplies the other icons that roll past
     * @param finish runs when the menu closes, whether it finished or the player closed it
     * @param abandon runs instead if the player left
     */
    public void openMenu(Player player, Component title, AnimationSettings settings,
            org.bukkit.inventory.ItemStack prize, Supplier<org.bukkit.inventory.ItemStack> decoy,
            Runnable finish, Runnable abandon) {
        OpeningMenu[] menu = new OpeningMenu[1];
        menu[0] = new OpeningMenu(player, title, settings, prize, decoy, () -> {
            menus.remove(menu[0]);
            finish.run();
        }, () -> {
            menus.remove(menu[0]);
            abandon.run();
        });
        menus.add(menu[0]);
        menu[0].start(plugin);
    }

    /** Plays one of the presets around the block; does nothing if the list is empty. */
    public void playAround(Block block, List<ParticlePreset> presets) {
        if (!presets.isEmpty()) {
            ChestEffects.play(plugin, block, presets.get(ThreadLocalRandom.current().nextInt(presets.size())));
        }
    }

    /** Closes every open menu. Their rewards stay in the claim queue. */
    public void shutdown() {
        for (OpeningMenu menu : menus) {
            try {
                menu.discard();
            } catch (RuntimeException e) {
                // Folia may refuse this during shutdown; the player is about to be disconnected anyway.
                plugin.getLogger().fine("Could not close an opening menu: " + e.getMessage());
            }
        }
        menus.clear();
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof OpeningMenu) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof OpeningMenu) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof OpeningMenu menu) {
            menu.end(event.getReason() != InventoryCloseEvent.Reason.DISCONNECT);
        }
    }
}
