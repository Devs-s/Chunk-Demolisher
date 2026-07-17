package com.chunkdemolisher.mod.mining.strategy;

import com.chunkdemolisher.mod.utils.RegionBounds;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrePriorityStrategyTest {

    private final OrePriorityStrategy strategy = new OrePriorityStrategy();

    @Test
    void visitsEveryBlockExactlyOnce() {
        RegionBounds region = new RegionBounds(new BlockPos(0, -20, 0), new BlockPos(2, 20, 2));
        List<BlockPos> visited = drain(strategy.iterate(region));
        int expected = 3 * 3 * 41;
        assertEquals(expected, visited.size());
        assertEquals(expected, new HashSet<>(visited).size());
    }

    @Test
    void deepslateDiamondBandIsMinedBeforeSurfaceBand() {
        RegionBounds region = new RegionBounds(new BlockPos(0, -60, 0), new BlockPos(1, 60, 1));
        List<BlockPos> visited = drain(strategy.iterate(region));

        int firstDiamondBandIndex = indexOfFirstY(visited, y -> y <= -48 && y >= -64);
        int firstSurfaceBandIndex = indexOfFirstY(visited, y -> y > 64 - 1 && y <= 60);

        assertTrue(firstDiamondBandIndex < firstSurfaceBandIndex,
                "diamond-rich deepslate band should be prioritized ahead of the surface band");
    }

    @Test
    void resumeFromMidpointMatchesFullIterationTail() {
        RegionBounds region = new RegionBounds(new BlockPos(0, -30, 0), new BlockPos(2, 30, 2));
        List<BlockPos> full = drain(strategy.iterate(region));
        int midpoint = full.size() / 2;
        BlockPos lastCompleted = full.get(midpoint);

        List<BlockPos> resumed = drain(strategy.resumeFrom(region, lastCompleted));
        assertEquals(full.subList(midpoint + 1, full.size()), resumed);
    }

    private int indexOfFirstY(List<BlockPos> visited, java.util.function.IntPredicate predicate) {
        for (int i = 0; i < visited.size(); i++) {
            if (predicate.test(visited.get(i).getY())) {
                return i;
            }
        }
        fail("No matching Y level found in visited list");
        return -1;
    }

    private static List<BlockPos> drain(Iterator<BlockPos> it) {
        List<BlockPos> result = new ArrayList<>();
        it.forEachRemaining(result::add);
        return result;
    }
}
