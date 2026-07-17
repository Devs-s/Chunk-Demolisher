package com.chunkdemolisher.mod.mining.strategy;

import com.chunkdemolisher.mod.utils.RegionBounds;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QuarryStripStrategyTest {

    private final QuarryStripStrategy strategy = new QuarryStripStrategy();

    @Test
    void visitsEveryBlockExactlyOnce() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(3, 1, 3));
        List<BlockPos> visited = drain(strategy.iterate(region));
        assertEquals(32, visited.size());
        assertEquals(32, new HashSet<>(visited).size());
    }

    @Test
    void alternatesDirectionBetweenRows() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(3, 0, 1));
        List<BlockPos> visited = drain(strategy.iterate(region));
        // Row z=0 (indices 0-3) should go +X; row z=1 (indices 4-7) should go -X.
        assertEquals(0, visited.get(0).getX());
        assertEquals(3, visited.get(3).getX());
        assertEquals(3, visited.get(4).getX());
        assertEquals(0, visited.get(7).getX());
    }

    @Test
    void resumeFromMidpointMatchesFullIterationTail() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(4, 2, 4));
        List<BlockPos> full = drain(strategy.iterate(region));
        int midpoint = full.size() / 3;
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
