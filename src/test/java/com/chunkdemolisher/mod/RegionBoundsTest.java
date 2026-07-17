package com.chunkdemolisher.mod;

import com.chunkdemolisher.mod.utils.RegionBounds;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegionBoundsTest {

    @Test
    void normalizesMinMaxRegardlessOfInputOrder() {
        RegionBounds region = new RegionBounds(new BlockPos(10, 60, 10), new BlockPos(-5, 0, -5));
        assertEquals(new BlockPos(-5, 0, -5), region.min());
        assertEquals(new BlockPos(10, 60, 10), region.max());
    }

    @Test
    void computesBlockVolumeCorrectly() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(1, 1, 1));
        // 2x2x2 cube = 8 blocks.
        assertEquals(8, region.blockVolume());
    }

    @Test
    void computesChunkCountAcrossBoundaries() {
        // Spans from chunk (0,0) to chunk (1,0): x=0..17 crosses the 16-block chunk boundary.
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(17, 0, 5));
        assertEquals(2, region.chunkCount());
    }

    @Test
    void singleChunkRegionReportsOneChunk() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(15, 0, 15));
        assertEquals(1, region.chunkCount());
    }

    @Test
    void exceedsChunkLimitRespectsLimit() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(16 * 4 - 1, 0, 16 * 4 - 1));
        assertEquals(16, region.chunkCount());
        assertTrue(region.exceedsChunkLimit(12));
        assertFalse(region.exceedsChunkLimit(16));
    }

    @Test
    void containsRespectsAllThreeAxes() {
        RegionBounds region = new RegionBounds(new BlockPos(0, 0, 0), new BlockPos(10, 10, 10));
        assertTrue(region.contains(new BlockPos(5, 5, 5)));
        assertFalse(region.contains(new BlockPos(11, 5, 5)));
        assertFalse(region.contains(new BlockPos(5, -1, 5)));
    }
}
