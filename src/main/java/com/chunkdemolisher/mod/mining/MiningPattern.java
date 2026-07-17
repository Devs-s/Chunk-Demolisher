package com.chunkdemolisher.mod.mining;

/**
 * The excavation strategy a job uses. Each value corresponds to a
 * {@link MiningPatternStrategy} implementation resolved by
 * {@link MiningPatternStrategyFactory}.
 */
public enum MiningPattern {
    /** Mines the region one horizontal layer at a time, top-down. Safest default. */
    LAYER_BY_LAYER,

    /** Spirals inward/outward per layer - useful for keeping a consistent light source path. */
    SPIRAL,

    /** Classic quarry: strip-mines a full layer in boustrophedon (back-and-forth) rows. */
    QUARRY_STRIP,

    /** Prioritizes columns/areas with higher predicted ore density first. */
    ORE_PRIORITY
}
