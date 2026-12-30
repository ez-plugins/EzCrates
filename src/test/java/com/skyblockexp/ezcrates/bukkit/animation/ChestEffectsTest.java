package com.skyblockexp.ezcrates.bukkit.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.skyblockexp.ezcrates.core.animation.ParticlePreset;
import org.bukkit.Particle;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class ChestEffectsTest {
    @BeforeEach
    void start() {
        MockBukkit.mock();
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    /** A real server throws when a particle is spawned with the wrong kind of data. */
    @Test
    void everyParticleGetsTheDataItNeeds() {
        for (ParticlePreset preset : ParticlePreset.values()) {
            ChestEffects.palette(preset).values().forEach(look -> assertEquals(
                    look.dust() == null ? Void.class : Particle.DustOptions.class, look.particle().getDataType(),
                    preset + " " + look.particle()));
        }
    }
}
