package com.skyblockexp.ezcrates.core.animation;

/** A reel that starts fast and slows down until it rests exactly {@code steps} positions further. */
public record Reel(int steps, int duration) {
    public Reel {
        if (steps < 0 || duration <= 0) {
            throw new IllegalArgumentException("steps must be 0 or more and duration above 0");
        }
    }

    public int position(int tick) {
        double left = 1 - Math.clamp((double) tick / duration, 0, 1);
        return (int) Math.round(steps * (1 - left * left * left));
    }
}
