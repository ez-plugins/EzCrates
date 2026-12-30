package com.skyblockexp.ezcrates.core;

import java.util.List;

/**
 * One weighted reward. {@code data} depends on the type: base64 items, command lines, or one money amount.
 */
public record Reward(String id, int weight, Type type, List<String> data) {
    public enum Type { ITEM, COMMAND, MONEY }

    public Reward {
        if (weight <= 0) {
            throw new IllegalArgumentException("reward '" + id + "': weight must be above 0");
        }
        if (data.isEmpty()) {
            throw new IllegalArgumentException("reward '" + id + "': nothing to give");
        }
        data = List.copyOf(data);
    }
}
