package com.skyblockexp.ezcrates.bukkit.animation;

import com.skyblockexp.ezcrates.core.animation.ParticlePreset;
import java.util.List;
import java.util.Locale;
import org.bukkit.configuration.ConfigurationSection;

/**
 * How one crate animates.
 *
 * @param particles the presets to choose from at random; empty for none
 * @param duration how long the menu spins, in ticks
 */
public record AnimationSettings(GuiStyle gui, List<ParticlePreset> particles, int duration) {
    public static final AnimationSettings DEFAULTS =
            new AnimationSettings(GuiStyle.ROULETTE, List.of(ParticlePreset.HELIX), 100);

    /**
     * Reads an {@code animation} section. Anything left out comes from {@code fallback}.
     *
     * @throws IllegalArgumentException naming the bad value
     */
    public static AnimationSettings read(ConfigurationSection section, AnimationSettings fallback) {
        if (section == null) {
            return fallback;
        }
        GuiStyle gui = fallback.gui();
        String style = section.getString("gui");
        if (style != null) {
            try {
                gui = GuiStyle.valueOf(style.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("animation.gui: unknown style '" + style + "'");
            }
        }
        List<ParticlePreset> particles = fallback.particles();
        String preset = section.getString("particles");
        if (preset != null) {
            particles = switch (preset.toLowerCase(Locale.ROOT)) {
                case "none" -> List.of();
                case "random" -> List.of(ParticlePreset.values());
                default -> List.of(ParticlePreset.byId(preset).orElseThrow(
                        () -> new IllegalArgumentException("animation.particles: unknown preset '" + preset + "'")));
            };
        }
        int duration = section.getInt("duration", fallback.duration());
        if (duration < 20 || duration > 200) {
            throw new IllegalArgumentException("animation.duration must be 20-200 ticks");
        }
        return new AnimationSettings(gui, particles, duration);
    }
}
