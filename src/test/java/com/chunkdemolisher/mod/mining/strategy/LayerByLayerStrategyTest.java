package com.chunkdemolisher.mod.mining.strategy;

import com.chunkdemolisher.mod.utils.RegionBounds;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LayerByLayerStrategyTest {

    private final LayerByLayerStrategy strategy = new LayerByLayerStrategy();

    @Test
    void visitsEveryBlockExactlyOnce() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(2, 2, 2));
        List<BlockPos> visited = drain(strategy.iterate(region));
        assertEquals(27, visited.size());
        assertEquals(27, new java.util.HashSet<>(visited).size(), "no duplicate visits");
    }

    @Test
    void topLayerIsVisitedBeforeBottomLayer() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(1, 2, 1));
        List<BlockPos> visited = drain(strategy.iterate(region));
        // First 4 positions should all be at the max Y (top layer), matching top-down mining order.
        for (int i = 0; i < 4; i++) {
            assertEquals(region.max().getY(), visited.get(i).getY());
        }
    }

    @Test
    void resumeFromMidpointContinuesExactlyWhereLeftOff() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(3, 3, 3));
        List<BlockPos> full = drain(strategy.iterate(region));

        int midpoint = full.size() / 2;
        BlockPos lastCompleted = full.get(midpoint);

        List<BlockPos> resumed = drain(strategy.resumeFrom(region, lastCompleted));
        List<BlockPos> expectedRemainder = full.subList(midpoint + 1, full.size());

        assertEquals(expectedRemainder, resumed);
    }

    @Test
    void resumeFromNullBehavesLikeFreshIterate() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(1, 1, 1));
        List<BlockPos> full = drain(strategy.iterate(region));
        List<BlockPos> resumed = drain(strategy.resumeFrom(region, null));
        assertEquals(full, resumed);
    }

    @Test
    void resumeFromLastPositionYieldsEmptyIterator() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(1, 1, 1));
        List<BlockPos> full = drain(strategy.iterate(region));
        BlockPos last = full.get(full.size() - 1);
        assertFalse(strategy.resumeFrom(region, last).hasNext());
    }

    private static List<BlockPos> drain(Iterator<BlockPos> it) {
        List<BlockPos> result = new ArrayList<>();
        it.forEachRemaining(result::add);
        return result;
    }
}
