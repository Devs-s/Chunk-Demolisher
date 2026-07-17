package com.chunkdemolisher.mod.safety;

/**
 * Point-in-time snapshot of everything {@link SurvivalMonitor} checks,
 * plus the overall verdict. Exposed to the GUI dashboard as "active safety
 * warnings".
 */
public record SurvivalStatus(
        float health,
        int hunger,
        boolean onFire,
        boolean lowOxygen,
        int armorDurabilityPercent,
        boolean nearExplosionRisk,
        boolean shouldRetreat,
        java.util.List<String> warnings
) {
}
