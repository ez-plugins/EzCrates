package com.skyblockexp.ezcrates.core;

public enum Outcome {
    /** The player has the reward. */
    DELIVERED,
    /** Nothing was given; the claim goes back in the queue. */
    NOT_DELIVERED,
    /** Something may have been given. An admin has to look, so it is never handed out twice. */
    UNCERTAIN
}
