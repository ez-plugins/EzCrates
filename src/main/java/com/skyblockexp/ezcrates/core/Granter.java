package com.skyblockexp.ezcrates.core;

import java.util.concurrent.CompletionStage;
import java.util.function.BooleanSupplier;

/** Hands a reward to a player. */
public interface Granter {
    /**
     * @param begin must be called on the granting thread right before anything is given;
     *              if it returns false, give nothing.
     */
    CompletionStage<Outcome> grant(Claim claim, BooleanSupplier begin);
}
