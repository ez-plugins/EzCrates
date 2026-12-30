package com.skyblockexp.ezcrates.core;

import java.util.UUID;

/**
 * The record of one physical key.
 *
 * @param usedBy who spent it, or null if it is still good
 * @param usedAt epoch milliseconds, 0 if unused
 */
public record IssuedKey(UUID serial, String crate, UUID issuedTo, UUID usedBy, long usedAt) {
}
