package com.skyblockexp.ezcrates.core.animation;

/**
 * One particle of a frame, relative to the middle of the bottom face of the crate block.
 * The tone says what role it plays, so each preset can be coloured separately from its shape.
 */
public record Point(double x, double y, double z, Tone tone) {
    public enum Tone { PRIMARY, ACCENT, SPARK }
}
