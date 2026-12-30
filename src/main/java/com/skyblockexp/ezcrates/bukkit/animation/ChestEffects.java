package com.skyblockexp.ezcrates.bukkit.animation;

import com.skyblockexp.ezcrates.core.animation.ParticlePreset;
import com.skyblockexp.ezcrates.core.animation.Point;
import java.util.Map;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;

/** Plays a preset around a crate block, on the thread that owns that block. */
final class ChestEffects {
    /** What one tone looks like: a particle, plus its colour if it is dust. */
    record Look(Particle particle, Particle.DustOptions dust) {
    }

    private ChestEffects() {
    }

    static void play(Plugin plugin, Block block, ParticlePreset preset) {
        frame(plugin, block.getLocation().add(0.5, 0, 0.5), preset, palette(preset), 0);
    }

    private static void frame(Plugin plugin, Location origin, ParticlePreset preset, Map<Point.Tone, Look> palette,
            int tick) {
        plugin.getServer().getRegionScheduler().runDelayed(plugin, origin, task -> {
            World world = origin.getWorld();
            if (tick == 0) {
                world.playSound(origin, "minecraft:block.beacon.activate", 0.7f, 1.6f);
            }
            for (Point point : preset.frame(tick)) {
                Look look = palette.get(point.tone());
                world.spawnParticle(look.particle(), origin.getX() + point.x(), origin.getY() + point.y(),
                        origin.getZ() + point.z(), 1, 0, 0, 0, 0, look.dust());
            }
            if (tick + 1 < preset.duration()) {
                frame(plugin, origin, preset, palette, tick + 1);
            } else {
                world.playSound(origin, "minecraft:entity.firework_rocket.twinkle", 0.7f, 1.0f);
            }
        }, 1);
    }

    static Map<Point.Tone, Look> palette(ParticlePreset preset) {
        return switch (preset) {
            case HELIX -> palette(dust(0x55FFFF), dust(0xFF55FF), of(Particle.END_ROD));
            case VORTEX -> palette(dust(0xAA00FF), of(Particle.WITCH), of(Particle.END_ROD));
            case FOUNTAIN -> palette(dust(0x3399FF), dust(0xDDF4FF), of(Particle.HAPPY_VILLAGER));
            case NOVA -> palette(of(Particle.END_ROD), dust(0xFFE066), of(Particle.FIREWORK));
            case SHOCKWAVE -> palette(dust(0xFF8800), dust(0xFFDD55), of(Particle.CRIT));
            case ATOM -> palette(dust(0x00DDFF), dust(0x66FF66), of(Particle.ELECTRIC_SPARK));
            case BEACON -> palette(of(Particle.END_ROD), dust(0x55FFAA), of(Particle.FIREWORK));
            case METEOR -> palette(of(Particle.FLAME), dust(0xFF5522), of(Particle.CRIT));
            case CUBE -> palette(dust(0x8855FF), of(Particle.SOUL_FIRE_FLAME), of(Particle.END_ROD));
            case STAR -> palette(dust(0xFF2233), of(Particle.FLAME), of(Particle.SOUL_FIRE_FLAME));
            case CROWN -> palette(dust(0xFFCC00), of(Particle.WAX_ON), of(Particle.END_ROD));
        };
    }

    private static Map<Point.Tone, Look> palette(Look primary, Look accent, Look spark) {
        return Map.of(Point.Tone.PRIMARY, primary, Point.Tone.ACCENT, accent, Point.Tone.SPARK, spark);
    }

    private static Look of(Particle particle) {
        return new Look(particle, null);
    }

    private static Look dust(int rgb) {
        return new Look(Particle.DUST, new Particle.DustOptions(Color.fromRGB(rgb), 1.0f));
    }
}
