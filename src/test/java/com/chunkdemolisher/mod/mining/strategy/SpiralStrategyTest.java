package com.chunkdemolisher.mod.mining.strategy;

import com.chunkdemolisher.mod.utils.RegionBounds;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpiralStrategyTest {

    private final SpiralStrategy strategy = new SpiralStrategy();

    @Test
    void visitsEveryBlockExactlyOnceInASingleLayer() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 5, 0), new BlockPos(4, 5, 4));
        List<BlockPos> visited = drain(strategy.iterate(region));
        assertEquals(25, visited.size());
        assertEquals(25, new HashSet<>(visited).size());
        visited.forEach(pos -> assertEquals(5, pos.getY()));
    }

    @Test
    void visitsEveryBlockAcrossMultipleLayers() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(3, 2, 3));
        List<BlockPos> visited = drain(strategy.iterate(region));
        assertEquals(48, visited.size());
        assertEquals(48, new HashSet<>(visited).size());
    }

    @Test
    void resumeFromMidpointMatchesFullIterationTail() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(5, 3, 5));
        List<BlockPos> full = drain(strategy.iterate(region));
        int midpoint = full.size() / 2;
        BlockPos lastCompleted = full.get(midpoint);

        List<BlockPos> resumed = drain(strategy.resumeFrom(region, lastCompleted));
        assertEquals(full.subList(midpoint + 1, full.size()), resumed);
    }

    private static List<BlockPos> drain(Iterator<BlockPos> it) {
        List<BlockPos> result = new ArrayList<>();
        it.forEachRemaining(result::add);
        return result;
    }
}
