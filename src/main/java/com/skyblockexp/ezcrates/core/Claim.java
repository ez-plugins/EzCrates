package com.skyblockexp.ezcrates.core;

import java.util.List;
import java.util.UUID;

/** A chosen reward, snapshotted so later config edits cannot change what the player won. */
public record Claim(UUID id, UUID player, String crate, String rewardId, Reward.Type type, List<String> data) {
}
