package com.skyblockexp.ezcrates.bukkit.animation;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Layouts of the 27-slot opening menu. Each has one or more reels; a reel is a strip of icons with the
 * reward that was already won placed where the reel comes to rest.
 */
public enum GuiStyle {
    /** A horizontal strip running past a marker. */
    ROULETTE(1, 36, 9, 4) {
        @Override
        void draw(ItemStack[] slots, List<List<ItemStack>> strips, int[] positions, int tick, boolean done) {
            background(slots, done, tick);
            slots[4] = pane(Material.LIME_STAINED_GLASS_PANE);
            slots[22] = pane(Material.LIME_STAINED_GLASS_PANE);
            for (int column = 0; column < 9; column++) {
                slots[9 + column] = strips.get(0).get(positions[0] + column).clone();
            }
        }
    },
    /** The prize flickers in the middle inside a ring of chasing lights. */
    SHUFFLE(1, 30, 1, 0) {
        private final int[] ring = {3, 4, 5, 14, 23, 22, 21, 12};

        @Override
        void draw(ItemStack[] slots, List<List<ItemStack>> strips, int[] positions, int tick, boolean done) {
            background(slots, false, 0);
            for (int i = 0; i < ring.length; i++) {
                boolean lit = done || (i + tick / 2) % 4 == 0;
                slots[ring[i]] = pane(done ? Material.LIME_STAINED_GLASS_PANE
                        : lit ? Material.YELLOW_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE);
            }
            slots[13] = strips.get(0).get(positions[0]).clone();
        }
    },
    /** Three columns rolling downwards that stop one after another, all on the prize. */
    REELS(3, 24, 3, 1) {
        @Override
        void draw(ItemStack[] slots, List<List<ItemStack>> strips, int[] positions, int tick, boolean done) {
            background(slots, done, tick);
            for (int reel = 0; reel < 3; reel++) {
                for (int row = 0; row < 3; row++) {
                    slots[row * 9 + 2 + reel * 2] = strips.get(reel).get(positions[reel] + 2 - row).clone();
                }
            }
        }
    },
    /** No menu: the reward is given straight away. */
    NONE(0, 0, 0, 0) {
        @Override
        void draw(ItemStack[] slots, List<List<ItemStack>> strips, int[] positions, int tick, boolean done) {
        }
    };

    private final int reels;
    private final int steps;
    private final int window;
    private final int rest;

    GuiStyle(int reels, int steps, int window, int rest) {
        this.reels = reels;
        this.steps = steps;
        this.window = window;
        this.rest = rest;
    }

    int reels() {
        return reels;
    }

    int steps() {
        return steps;
    }

    /** Icons needed on one strip. */
    int length() {
        return steps + window;
    }

    /** Where on the strip the won reward goes. */
    int winnerIndex() {
        return steps + rest;
    }

    abstract void draw(ItemStack[] slots, List<List<ItemStack>> strips, int[] positions, int tick, boolean done);

    private static void background(ItemStack[] slots, boolean done, int tick) {
        for (int i = 0; i < slots.length; i++) {
            Material glass = !done ? Material.BLACK_STAINED_GLASS_PANE
                    : (i + tick / 4) % 2 == 0 ? Material.LIME_STAINED_GLASS_PANE : Material.GREEN_STAINED_GLASS_PANE;
            slots[i] = pane(glass);
        }
    }

    private static ItemStack pane(Material material) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> meta.setHideTooltip(true));
        return item;
    }
}
