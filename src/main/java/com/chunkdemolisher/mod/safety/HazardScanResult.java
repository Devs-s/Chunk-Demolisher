package com.chunkdemolisher.mod.safety;

import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * Outcome of a {@link HazardScanner} scan around a candidate block to mine.
 *
 * @param safe            true if no blocking hazard was found
 * @param hazards         list of specific hazards detected, empty if safe
 * @param recommendRetreat true if the AI should abandon the current position entirely and
 *                         retreat to the last known-safe position rather than merely skipping
 *                         this one block
 */
public record HazardScanResult(boolean safe, List<Hazard> hazards, boolean recommendRetreat) {

    public static HazardScanResult safe() {
        return new HazardScanResult(true, List.of(), false);
    }

    public static HazardScanResult unsafe(List<Hazard> hazards, boolean recommendRetreat) {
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
