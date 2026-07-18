package com.chunkdemolisher.mod.safety;

import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * Outcome of a {@link HazardScanner} scan around a candidate block to mine.
 */
public final class HazardScanResult {
    public final boolean safe;
    public final java.util.List<Hazard> hazards;
    public final boolean recommendRetreat;

    public HazardScanResult(boolean safe, java.util.List<Hazard> hazards, boolean recommendRetreat) {
        this.safe = safe;
        this.hazards = hazards;
        this.recommendRetreat = recommendRetreat;
    }

    public static HazardScanResult safeResult() {
        return new HazardScanResult(true, java.util.List.of(), false);
    }

    public static HazardScanResult unsafe(java.util.List<Hazard> hazards, boolean recommendRetreat) {
        return new HazardScanResult(false, hazards, recommendRetreat);
    }

    /** A single detected hazard: what it is, and where. */
    public record Hazard(HazardType type, BlockPos location) {
    }

    public enum HazardType {
        LAVA_EXPOSED,
        LAVA_HIDDEN,
        LAVA_ABOVE,
        LAVA_BELOW,
        FIRE,
        WATER_FLOOD_RISK,
        VOID_FALL,
        UNSTABLE_FALL,
        HOSTILE_MOB,
        SUFFOCATION_RISK
    }
}
