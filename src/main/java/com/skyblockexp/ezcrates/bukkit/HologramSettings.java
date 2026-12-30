package com.skyblockexp.ezcrates.bukkit;

import java.util.List;
import org.bukkit.configuration.ConfigurationSection;

/**
 * The floating text above a crate block.
 *
 * @param height blocks above the bottom of the crate block
 * @param lines MiniMessage lines; {@code <crate>} is the crate's name and {@code <rewards>} its reward count
 */
record HologramSettings(boolean enabled, double height, List<String> lines) {
    static final HologramSettings DEFAULTS = new HologramSettings(true, 1.3, List.of(
            "<bold><crate></bold>",
            "<white><rewards></white> <gray>rewards to win",
            "<yellow>Right-click</yellow> <gray>to open"));

    /**
     * Reads a {@code hologram} section. Anything left out comes from {@code fallback}.
     *
     * @throws IllegalArgumentException naming the bad value
     */
    static HologramSettings read(ConfigurationSection section, HologramSettings fallback) {
        if (section == null) {
            return fallback;
        }
        double height = section.getDouble("height", fallback.height());
        if (!(height >= 0 && height <= 10)) {
            throw new IllegalArgumentException("hologram.height must be 0-10");
        }
        return new HologramSettings(section.getBoolean("enabled", fallback.enabled()), height,
                section.isList("lines") ? List.copyOf(section.getStringList("lines")) : fallback.lines());
    }
}
