package com.chunkdemolisher.mod.mining;

import com.chunkdemolisher.mod.mining.strategy.LayerByLayerStrategy;
import com.chunkdemolisher.mod.mining.strategy.OrePriorityStrategy;
import com.chunkdemolisher.mod.mining.strategy.QuarryStripStrategy;
import com.chunkdemolisher.mod.mining.strategy.SpiralStrategy;

import java.util.EnumMap;
import java.util.Map;

/**
 * Resolves a {@link MiningPattern} to its {@link MiningPatternStrategy}
 * implementation. Strategies are stateless and cheap, so they're
 * instantiated once and reused (aside from the SpiralStrategy's internal
 * static cache, everything here is effectively immutable).
 */
public final class MiningPatternStrategyFactory {

    private static final Map<MiningPattern, MiningPatternStrategy> STRATEGIES = new EnumMap<>(MiningPattern.class);

    static {
        STRATEGIES.put(MiningPattern.LAYER_BY_LAYER, new LayerByLayerStrategy());
        STRATEGIES.put(MiningPattern.SPIRAL, new SpiralStrategy());
        STRATEGIES.put(MiningPattern.QUARRY_STRIP, new QuarryStripStrategy());
        STRATEGIES.put(MiningPattern.ORE_PRIORITY, new OrePriorityStrategy());
    }

    private MiningPatternStrategyFactory() {
    }

    public static MiningPatternStrategy get(MiningPattern pattern) {
        MiningPatternStrategy strategy = STRATEGIES.get(pattern);
        if (strategy == null) {
            throw new IllegalArgumentException("No strategy registered for pattern " + pattern);
        }
        return strategy;
    }
}
