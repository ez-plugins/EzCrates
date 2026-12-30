package com.skyblockexp.ezcrates.bukkit.animation;

import com.skyblockexp.ezcrates.core.animation.Reel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * One player's spinning menu. It only shows a reward that is already recorded; it never gives anything.
 * Exactly one of {@code finish} and {@code abandon} runs. Used only on the player's thread.
 */
final class OpeningMenu implements InventoryHolder {
    /** How long the result stays on screen before the menu closes. */
    private static final int HOLD = 40;

    private final Player player;
    private final GuiStyle style;
    private final Inventory inventory;
    private final List<List<ItemStack>> strips = new ArrayList<>();
    private final List<Reel> reels = new ArrayList<>();
    private final int duration;
    private final Runnable finish;
    private final Runnable abandon;
    private Plugin plugin;
    private int tick;
    private int lastPosition;
    private boolean ended;

    OpeningMenu(Player player, Component title, AnimationSettings settings, ItemStack prize,
            Supplier<ItemStack> decoy, Runnable finish, Runnable abandon) {
        this.player = player;
        this.style = settings.gui();
        this.duration = settings.duration();
        this.finish = finish;
        this.abandon = abandon;
        this.inventory = Bukkit.createInventory(this, 27, title);
        for (int reel = 0; reel < style.reels(); reel++) {
            List<ItemStack> strip = new ArrayList<>();
            for (int i = 0; i < style.length(); i++) {
                strip.add(i == style.winnerIndex() ? prize : decoy.get());
            }
            strips.add(strip);
            // Later reels spin longer, so they stop one by one.
            reels.add(new Reel(style.steps(), duration * (2 * reel + 5) / (2 * style.reels() + 3)));
        }
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /** Shows the menu and starts spinning. */
    void start(Plugin plugin) {
        this.plugin = plugin;
        render();
        if (player.openInventory(inventory) == null) {
            end(true); // another plugin refused the menu; skip straight to the result
            return;
        }
        schedule();
    }

    /** One tick at a time, so an ended menu simply stops asking for the next one. */
    private void schedule() {
        if (player.getScheduler().runDelayed(plugin, task -> tick(), () -> end(false), 1) == null) {
            end(false);
        }
    }

    private void tick() {
        if (ended) {
            return;
        }
        if (!player.isOnline()) {
            end(false);
            return;
        }
        tick++;
        if (tick <= duration) {
            render();
            int position = reels.get(reels.size() - 1).position(tick);
            if (position != lastPosition) {
                lastPosition = position;
                player.playSound(player.getLocation(), "minecraft:block.note_block.hat", 0.6f, 1.4f);
            }
            if (tick == duration) {
                player.playSound(player.getLocation(), "minecraft:entity.player.levelup", 0.8f, 1.2f);
            }
        } else if (tick <= duration + HOLD) {
            if (tick % 4 == 0) {
                render();
            }
        } else {
            player.closeInventory(); // the close event ends this menu
            end(true); // in case no event came
        }
        if (!ended) {
            schedule();
        }
    }

    private void render() {
        int[] positions = reels.stream().mapToInt(reel -> reel.position(tick)).toArray();
        ItemStack[] slots = new ItemStack[inventory.getSize()];
        style.draw(slots, strips, positions, tick, tick >= duration);
        inventory.setContents(slots);
    }

    /** @param reveal true to deliver the reward now, false to leave it in the claim queue */
    void end(boolean reveal) {
        if (ended) {
            return;
        }
        ended = true;
        (reveal ? finish : abandon).run();
    }

    /** Closes the menu without running either callback, for when the plugin stops. */
    void discard() {
        ended = true;
        player.closeInventory();
    }
}
