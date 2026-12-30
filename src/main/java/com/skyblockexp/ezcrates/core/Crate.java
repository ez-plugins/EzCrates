package com.skyblockexp.ezcrates.core;

import java.util.List;
import java.util.random.RandomGenerator;

/** A crate definition. Odds shown to players and odds used to pick both come from {@link #rewards()}. */
public record Crate(String id, List<Reward> rewards) {
    public Crate {
        if (rewards.isEmpty()) {
            throw new IllegalArgumentException("crate '" + id + "' has no rewards");
        }
        rewards = List.copyOf(rewards);
    }

    public long totalWeight() {
        return rewards.stream().mapToLong(Reward::weight).sum();
    }

    public double chance(Reward reward) {
        return (double) reward.weight() / totalWeight();
    }

    public Reward pick(RandomGenerator random) {
        long roll = random.nextLong(totalWeight());
        for (Reward reward : rewards) {
            roll -= reward.weight();
            if (roll < 0) {
                return reward;
            }
        }
        throw new IllegalStateException("unreachable");
    }
}
