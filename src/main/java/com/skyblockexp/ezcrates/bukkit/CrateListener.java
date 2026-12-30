package com.skyblockexp.ezcrates.bukkit;

import java.util.Arrays;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Crate clicks, block protection and keeping keys from being used as ordinary items. */
final class CrateListener implements Listener {
    private final EzCratesPlugin plugin;

    CrateListener(EzCratesPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean isCrate(Block block) {
        return plugin.blocks().containsKey(EzCratesPlugin.location(block));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(PlayerInteractEvent event) {
        if (plugin.editor().handlePlacement(event)) {
            return;
        }
        Block block = event.getClickedBlock();
        boolean preview = event.getAction() == Action.LEFT_CLICK_BLOCK;
        if (!preview && event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null) {
            return;
        }
        String crate = plugin.blocks().get(EzCratesPlugin.location(block));
        if (crate == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!preview && event.getHand() == EquipmentSlot.HAND && plugin.editor().opensFor(player, crate)) {
            plugin.editor().openFromBlock(player, crate, EzCratesPlugin.location(block));
            return;
        }
        if (event.getHand() == EquipmentSlot.HAND && player.hasPermission("ezcrates.use")) {
            if (preview) {
                plugin.preview(player, crate);
            } else {
                plugin.open(player, crate, block);
            }
        }
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof PreviewMenu menu) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                // Changing inventories is not allowed inside the click event itself.
                int slot = event.getRawSlot();
                plugin.onPlayer(player, p -> {
                    if (p.getOpenInventory().getTopInventory().getHolder() == menu) {
                        menu.click(p, slot);
                    }
                }, null);
            }
        }
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof PreviewMenu) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.stats().track(player.getUniqueId());
        plugin.alerts().scan(player);
        plugin.service().pending(player.getUniqueId()).thenAccept(pending -> {
            if (!pending.isEmpty()) {
                plugin.onPlayer(player,
                        p -> Messages.info(p, "You have " + pending.size() + " reward(s) waiting: /crates claim"), null);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.stats().forget(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (isCrate(event.getBlock())) {
            event.setCancelled(true);
            Messages.error(event.getPlayer(), "This is a crate. Admins remove it by right-clicking it, or with /ezcrates remove");
        }
    }

    @EventHandler
    public void onBurn(BlockBurnEvent event) {
        if (isCrate(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isCrate);
    }

    @EventHandler
    public void onExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isCrate);
    }

    @EventHandler
    public void onPiston(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(this::isCrate)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPiston(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::isCrate)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (plugin.keys().crateOf(event.getItemInHand()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent event) {
        if (Arrays.stream(event.getInventory().getMatrix()).anyMatch(item -> plugin.keys().crateOf(item) != null)) {
            event.getInventory().setResult(null);
        }
    }
}
