package com.skyblockexp.ezcrates.core;

/**
 * One recorded opening.
 *
 * @param state one of the {@link Storage} claim states
 * @param created epoch milliseconds
 */
public record LogEntry(Claim claim, String state, long created) {
}
