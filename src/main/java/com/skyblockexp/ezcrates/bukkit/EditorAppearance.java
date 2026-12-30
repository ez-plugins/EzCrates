package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.core.animation.ParticlePreset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * The editor's screens about how a crate looks. "Default" removes the setting from the crate file, so
 * the value in config.yml applies.
 */
final class EditorAppearance {
    private static final int PAGE = 45;

    private final Editor editor;

    EditorAppearance(Editor editor) {
        this.editor = editor;
    }

    void open(Player player, String id) {
        CrateConfig config = editor.plugin.crates().get(id);
        YamlConfiguration yaml = config == null ? null : editor.yaml(player, id);
        if (yaml == null) {
            editor.hub.open(player, id);
            return;
        }
        Runnable here = () -> open(player, id);
        EditorMenu menu = new EditorMenu(45, "Appearance: " + id);

        ItemStack name = new ItemStack(Material.NAME_TAG);
        name.editMeta(meta -> {
            meta.displayName(config.name());
            meta.lore(List.of(EditorMenu.line("Crate name. Click to type a new one",
                    net.kyori.adventure.text.format.NamedTextColor.GRAY)));
        });
        menu.button(10, name, (p, click) -> editor.ask(p, "Type the new crate name", here,
                text -> set(p, id, "display-name", text, here)));
        menu.button(12, config.keyMaterial(), "Key item",
                List.of("Hold an item and click", "Keys players already have keep their look"), (p, click) -> {
                    ItemStack held = p.getInventory().getItemInMainHand();
                    if (held.getType().isAir()) {
                        Messages.error(p, "Hold the item the key should look like.");
                        return;
                    }
                    set(p, id, "key.material", held.getType().name(), here);
                });
        menu.button(14, Material.TRIPWIRE_HOOK, "Key name",
                List.of("Now: " + yaml.getString("key.name", id + " key"), "Click to type a new one"),
                (p, click) -> editor.ask(p, "Type the new key name", here,
                        text -> set(p, id, "key.name", text, here)));

        menu.button(20, Material.CLOCK, "Opening animation: " + yaml.getString("animation.gui", "default"),
                List.of("Click for the next style"), (p, click) -> editor.change(p, id, file -> {
                    List<String> styles = Arrays.asList(null, "roulette", "shuffle", "reels", "none");
                    String now = file.getString("animation.gui");
                    int at = now == null ? 0 : styles.indexOf(now.toLowerCase(Locale.ROOT));
                    put(file, "animation.gui", styles.get((at + 1) % styles.size()));
                }, here));
        menu.button(22, Material.BLAZE_POWDER, "Particles: " + yaml.getString("animation.particles", "default"),
                List.of("Click to choose"), (p, click) -> openParticles(p, id));
        menu.button(24, Material.REPEATER, "Duration: " + config.animation().duration() + " ticks",
                List.of("Left-click +10, right-click -10", "Shift-click for the default"),
                (p, click) -> editor.change(p, id, file -> put(file, "animation.duration",
                        click.isShiftClick() ? null : Math.max(20, Math.min(200,
                                file.getInt("animation.duration", config.animation().duration())
                                        + (click.isRightClick() ? -10 : 10)))), here));

        String enabled = yaml.contains("hologram.enabled") ? (yaml.getBoolean("hologram.enabled") ? "on" : "off")
                : "default";
        menu.button(29, Material.GLOWSTONE_DUST, "Floating text: " + enabled, List.of("Click: on, off, default"),
                (p, click) -> editor.change(p, id, file -> put(file, "hologram.enabled",
                        !file.contains("hologram.enabled") ? Boolean.TRUE
                                : file.getBoolean("hologram.enabled") ? Boolean.FALSE : null), here));
        menu.button(31, Material.LADDER, "Text height: " + config.hologram().height(),
                List.of("Left-click higher, right-click lower", "Shift-click for the default"),
                (p, click) -> editor.change(p, id, file -> {
                    double next = file.getDouble("hologram.height", config.hologram().height())
                            + (click.isRightClick() ? -0.1 : 0.1);
                    put(file, "hologram.height",
                            click.isShiftClick() ? null : Math.max(0, Math.min(10, Math.round(next * 10) / 10.0)));
                }, here));
        menu.button(33, Material.OAK_SIGN, "Text lines", List.of("Add, change or remove"),
                (p, click) -> openLines(p, id));

        Editor.back(menu, 36, p -> editor.hub.open(p, id));
        player.openInventory(menu.getInventory());
    }

    private void openParticles(Player player, String id) {
        List<String> choices = new ArrayList<>();
        choices.add(null);
        choices.add("none");
        choices.add("random");
        Arrays.stream(ParticlePreset.values()).forEach(preset -> choices.add(preset.id()));
        EditorMenu menu = new EditorMenu(27, "Particles: " + id);
        for (int i = 0; i < choices.size(); i++) {
            String choice = choices.get(i);
            menu.button(i, choice == null ? Material.BUCKET : Material.BLAZE_POWDER,
                    choice == null ? "default" : choice, List.of(),
                    (p, click) -> set(p, id, "animation.particles", choice, () -> open(p, id)));
        }
        Editor.back(menu, 18, p -> open(p, id));
        player.openInventory(menu.getInventory());
    }

    private void openLines(Player player, String id) {
        CrateConfig config = editor.plugin.crates().get(id);
        if (config == null) {
            editor.hub.open(player, id);
            return;
        }
        List<String> lines = config.hologram().lines();
        Runnable here = () -> openLines(player, id);
        EditorMenu menu = new EditorMenu(54, "Text lines: " + id);
        for (int slot = 0; slot < PAGE && slot < lines.size(); slot++) {
            String line = lines.get(slot);
            int number = slot;
            menu.button(slot, Material.PAPER, line, List.of("Click to type a new one", "Shift-click to remove"),
                    (p, click) -> {
                        if (click.isShiftClick()) {
                            changeLines(p, id, list -> replace(list, number, line, null), here);
                        } else {
                            editor.ask(p, "Type the new line", here,
                                    text -> changeLines(p, id, list -> replace(list, number, line, text), here));
                        }
                    });
        }
        Editor.back(menu, 45, p -> open(p, id));
        menu.button(49, Material.EMERALD, "Add a line", List.of("<crate> and <rewards> are filled in"),
                (p, click) -> editor.ask(p, "Type the new line", here, text -> changeLines(p, id, list -> {
                    list.add(text);
                    return null;
                }, here)));
        menu.button(53, Material.BUCKET, "Use the default lines", List.of("Shift-click to reset"), (p, click) -> {
            if (click.isShiftClick()) {
                set(p, id, "hologram.lines", null, here);
            }
        });
        player.openInventory(menu.getInventory());
    }

    /** Replaces or removes a line, unless another admin changed it meanwhile. */
    private static String replace(List<String> lines, int index, String old, String text) {
        if (index >= lines.size() || !lines.get(index).equals(old)) {
            return "That line was changed meanwhile.";
        }
        if (text == null) {
            lines.remove(index);
        } else {
            lines.set(index, text);
        }
        return null;
    }

    /** Edits the crate's own lines, starting from the default ones if it has none yet. */
    private void changeLines(Player player, String id, Function<List<String>, String> edit, Runnable then) {
        CrateConfig config = editor.plugin.crates().get(id);
        if (config == null) {
            then.run();
            return;
        }
        editor.tryChange(player, id, file -> {
            List<String> lines = new ArrayList<>(file.isList("hologram.lines")
                    ? file.getStringList("hologram.lines") : config.hologram().lines());
            String refused = edit.apply(lines);
            if (refused == null) {
                file.set("hologram.lines", lines);
            }
            return refused;
        }, then);
    }

    private void set(Player player, String id, String path, Object value, Runnable then) {
        editor.change(player, id, file -> put(file, path, value), then);
    }

    /** Sets a value, or removes it and any section it leaves empty. */
    private static void put(YamlConfiguration file, String path, Object value) {
        file.set(path, value);
        int dot = path.indexOf('.');
        if (value == null && dot > 0) {
            String parent = path.substring(0, dot);
            ConfigurationSection section = file.getConfigurationSection(parent);
            if (section != null && section.getKeys(false).isEmpty()) {
                file.set(parent, null);
            }
        }
    }
}
