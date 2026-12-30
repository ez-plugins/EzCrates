package com.skyblockexp.ezcrates.core.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class AnimationMathTest {
    @Test
    void aReelSlowsDownAndStopsExactlyOnItsLastStep() {
        Reel reel = new Reel(36, 100);
        assertEquals(0, reel.position(0));
        for (int tick = 1; tick <= 100; tick++) {
            assertTrue(reel.position(tick) >= reel.position(tick - 1));
        }
        assertTrue(reel.position(25) > 36 / 2);
        assertEquals(36, reel.position(100));
        assertEquals(36, reel.position(500));
    }

    @Test
    void presetsAreDistinctAndStayNearTheChest() {
        assertTrue(ParticlePreset.values().length >= 9);
        var shapes = new HashSet<List<Point>>();
        for (ParticlePreset preset : ParticlePreset.values()) {
            List<Point> all = new ArrayList<>();
            for (int tick = 0; tick < preset.duration(); tick++) {
                List<Point> frame = preset.frame(tick);
                assertTrue(frame.size() <= 200, preset + " sends " + frame.size() + " particles at " + tick);
                all.addAll(frame);
            }
            assertTrue(all.size() > 100, preset + " is nearly empty");
            for (Point point : all) {
                assertTrue(Math.hypot(point.x(), point.z()) <= 3 && point.y() > -0.5 && point.y() <= 6,
                        preset + " strays to " + point);
            }
            assertTrue(shapes.add(all), preset + " repeats another shape");
            assertTrue(preset.frame(preset.duration()).isEmpty());
        }
    }
}
