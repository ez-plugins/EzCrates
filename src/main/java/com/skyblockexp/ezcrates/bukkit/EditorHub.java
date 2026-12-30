package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.core.Storage;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** The editor's screens about a crate as a whole: hub, crate list, placement and management. */
final class EditorHub {
    private static final int PAGE = 45;

    private final Editor editor;

    EditorHub(Editor editor) {
        this.editor = editor;
    }

    /** The first screen for a crate. A crate that is broken or gone still gets one, to remove it from. */
    void open(Player player, String id) {
        if (editor.drafts.containsKey(id)) {
            editor.rewards.open(player, id, 0);
            return;
        }
        boolean hasFile = editor.files.file(id).exists();
        CrateConfig config = editor.plugin.crates().get(id);
        Storage.Location at = editor.blockOf(player, id);
        if (!hasFile && at == null) {
            openList(player, 0);
            return;
        }
        EditorMenu menu = new EditorMenu(27, "Manage: " + id);
        List<String> info = new ArrayList<>();
        if (!hasFile) {
            info.add("This crate has no file any more.");
        } else if (config == null) {
            info.add("This crate cannot be opened:");
            info.add(String.valueOf(editor.files.problem(id)));
            info.add("Fix the file, then run /ezcrates reload");
        } else {
            info.add(config.crate().rewards().size() + " rewards, total weight " + config.crate().totalWeight());
        }
        if (at != null) {
            info.add("Block: " + describe(at));
            info.add(switch (editor.plugin.editorOpenOn()) {
                case "right-click" -> "Sneak and right-click to open it as a player";
                default -> "Right-click to open it as a player";
            });
        }
        menu.button(4, config == null ? Material.BARRIER : Material.CHEST, id, info, null);
        if (config != null && hasFile) {
            menu.button(10, Material.DIAMOND, "Rewards", List.of("Add, change and order rewards"),
                    (p, click) -> editor.rewards.open(p, id, 0));
            menu.button(12, Material.PAINTING, "Appearance", List.of("Name, key, animation and floating text"),
                    (p, click) -> editor.appearance.open(p, id));
        }
        if (at != null) {
            menu.button(14, Material.COMPASS, "This block", List.of("Remove it or change its crate"),
                    (p, click) -> openPlacement(p, id));
        } else if (config != null) {
            menu.button(14, Material.CHEST, "Place this crate", List.of("Then right-click a block"),
                    (p, click) -> editor.startPlacing(p, id));
        }
        menu.button(16, Material.ANVIL, "Manage crates", List.of("Duplicate, delete or create"),
                (p, click) -> openManage(p, id));
        menu.button(18, Material.BOOKSHELF, "All crates", List.of(), (p, click) -> openList(p, 0));
        menu.button(26, Material.BARRIER, "Close", List.of(), (p, click) -> p.closeInventory());
        player.openInventory(menu.getInventory());
    }

    /** All crates, including broken and unsaved ones, to pick one. */
    void openList(Player player, int page) {
        List<String> ids = ids();
        if (ids.isEmpty()) {
            player.closeInventory();
            Messages.info(player, "There are no crates yet. Make one with /ezcrates create <id>");
            return;
        }
        int shown = Math.min(page, (ids.size() - 1) / PAGE);
        EditorMenu menu = picker("Edit a crate", ids, shown, (p, id) -> editor.openHub(p, id),
                (p, next) -> openList(p, next));
        menu.button(49, Material.EMERALD, "New crate", List.of("You type its id in chat"),
                (p, click) -> askNewCrate(p, () -> openList(p, shown)));
        player.openInventory(menu.getInventory());
    }

    private List<String> ids() {
        Set<String> ids = new TreeSet<>(editor.files.ids());
        ids.addAll(editor.drafts.keySet());
        return new ArrayList<>(ids);
    }

    private EditorMenu picker(String title, List<String> ids, int page, BiConsumer<Player, String> chosen,
            BiConsumer<Player, Integer> turn) {
        EditorMenu menu = new EditorMenu(54, title);
        for (int slot = 0; slot < PAGE && page * PAGE + slot < ids.size(); slot++) {
            String id = ids.get(page * PAGE + slot);
            boolean usable = editor.plugin.crates().containsKey(id);
            menu.button(slot, usable ? Material.CHEST : Material.BARRIER, id,
                    List.of(usable ? "Click to choose" : "Not usable yet: no reward, or a file error"),
                    (p, click) -> chosen.accept(p, id));
        }
        if (page > 0) {
            menu.button(45, Material.ARROW, "Previous page", List.of(), (p, click) -> turn.accept(p, page - 1));
        }
        if ((page + 1) * PAGE < ids.size()) {
            menu.button(53, Material.ARROW, "Next page", List.of(), (p, click) -> turn.accept(p, page + 1));
        }
        return menu;
    }

    private void openPlacement(Player player, String id) {
        Storage.Location at = editor.blockOf(player, id);
        if (at == null) {
            open(player, id);
            return;
        }
        EditorMenu menu = new EditorMenu(27, "Block: " + id);
        menu.button(4, Material.COMPASS, describe(at), List.of("Crate: " + id), null);
        menu.button(11, Material.ENDER_CHEST, "Change crate", List.of("Put another crate on this block"),
                (p, click) -> openReplacement(p, id, 0));
        if (editor.plugin.crates().containsKey(id)) {
            menu.button(13, Material.CHEST, "Place another", List.of("Then right-click a block"),
                    (p, click) -> editor.startPlacing(p, id));
        }
        menu.button(15, Material.TNT, "Remove this crate block", List.of("Shift-click to remove",
                "The crate and its keys are kept"), (p, click) -> {
                    if (click.isShiftClick() && editor.blockOf(p, id) != null) {
                        p.closeInventory();
                        editor.plugin.removeCrate(p, at);
                    }
                });
        Editor.back(menu, 18, p -> open(p, id));
        player.openInventory(menu.getInventory());
    }

    private void openReplacement(Player player, String id, int page) {
        List<String> ids = new ArrayList<>(editor.plugin.crates().keySet());
        ids.remove(id);
        EditorMenu menu = picker("Change to", ids, page, (p, other) -> {
            Storage.Location at = editor.blockOf(p, id);
            if (at != null && editor.plugin.crates().containsKey(other)) {
                editor.plugin.placeCrate(p, at, other);
                editor.openFromBlock(p, other, at);
            } else {
                open(p, id);
            }
        }, (p, next) -> openReplacement(p, id, next));
        Editor.back(menu, 49, p -> openPlacement(p, id));
        player.openInventory(menu.getInventory());
    }

    private void openManage(Player player, String id) {
        EditorMenu menu = new EditorMenu(27, "Manage crates");
        if (editor.files.file(id).exists()) {
            menu.button(11, Material.WRITABLE_BOOK, "Duplicate " + id, List.of("You type the new id in chat"),
                    (p, click) -> editor.ask(p, "Type the id of the copy", () -> openManage(p, id), text -> {
                        String copy = text.toLowerCase(java.util.Locale.ROOT);
                        if (editor.duplicate(p, id, copy)) {
                            editor.openHub(p, copy);
                        } else {
                            openManage(p, id);
                        }
                    }));
            menu.button(15, Material.LAVA_BUCKET, "Delete " + id, List.of("Asks you to confirm"),
                    (p, click) -> openDelete(p, id));
        }
        menu.button(13, Material.EMERALD, "New crate", List.of("You type its id in chat"),
                (p, click) -> askNewCrate(p, () -> openManage(p, id)));
        Editor.back(menu, 18, p -> open(p, id));
        player.openInventory(menu.getInventory());
    }

    private void openDelete(Player player, String id) {
        long placed = editor.plugin.blocks().values().stream().filter(id::equals).count();
        EditorMenu menu = new EditorMenu(27, "Delete " + id + "?");
        menu.button(4, Material.PAPER, "Before you delete", List.of(
                "The file moves to crates/.trash",
                "Players keep their keys; they work again",
                "if a crate with this id is made again",
                "Placed blocks: " + placed + " (they stay; right-click to remove)"), null);
        menu.button(11, Material.ARROW, "Keep it", List.of(), (p, click) -> openManage(p, id));
        menu.button(15, Material.LAVA_BUCKET, "Delete " + id, List.of("Shift-click to delete"), (p, click) -> {
            if (click.isShiftClick() && editor.delete(p, id)) {
                Messages.info(p, "Deleted crate " + id + ".");
                openList(p, 0);
            }
        });
        player.openInventory(menu.getInventory());
    }

    private void askNewCrate(Player player, Runnable back) {
        editor.ask(player, "Type the id of the new crate", back, text -> {
            String id = text.toLowerCase(java.util.Locale.ROOT);
            if (Editor.validId(id) && !editor.exists(id)) {
                editor.create(player, id);
            } else {
                Messages.error(player, "Use a new id with only a-z, 0-9, _ and -");
                back.run();
            }
        });
    }

    private static String describe(Storage.Location at) {
        return at.world() + " " + at.x() + ", " + at.y() + ", " + at.z();
    }
}
