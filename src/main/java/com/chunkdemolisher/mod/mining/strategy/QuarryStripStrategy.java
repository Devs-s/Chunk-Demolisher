package com.chunkdemolisher.mod.mining.strategy;

import com.chunkdemolisher.mod.mining.MiningPatternStrategy;
import com.chunkdemolisher.mod.utils.RegionBounds;
import net.minecraft.util.math.BlockPos;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Classic "quarry" boustrophedon pattern: within each layer, sweeps rows
 * back and forth (row 0 goes +X, row 1 goes -X, etc.) instead of always
 * resetting to the west wall. This roughly halves horizontal travel
 * distance per layer compared to {@link LayerByLayerStrategy}, at the cost
 * of a very slightly more complex resume calculation.
 */
public class QuarryStripStrategy implements MiningPatternStrategy {

    @Override
    public Iterator<BlockPos> iterate(RegionBounds region) {
        return new StripIterator(region, 0);
    }

    @Override
    public Iterator<BlockPos> resumeFrom(RegionBounds region, BlockPos lastCompleted) {
        if (lastCompleted == null) {
            return iterate(region);
        }
        long index = indexOf(region, lastCompleted);
        return new StripIterator(region, index + 1);
    }

    @Override
    public long estimateTotalBlocks(RegionBounds region) {
        return region.blockVolume();
    }

    private static long indexOf(RegionBounds region, BlockPos pos) {
        int width = region.max().getX() - region.min().getX() + 1;
        int depth = region.max().getZ() - region.min().getZ() + 1;
        long layerIndex = (long) (region.max().getY() - pos.getY());
        long zIndex = pos.getZ() - region.min().getZ();
        boolean reversed = (zIndex % 2) == 1;
        long xIndex = pos.getX() - region.min().getX();
        long xOrdinal = reversed ? (width - 1 - xIndex) : xIndex;
        long perLayer = (long) width * depth;
        return layerIndex * perLayer + zIndex * width + xOrdinal;
    }

    private static final class StripIterator implements Iterator<BlockPos> {
        private final RegionBounds region;
        private final int width;
        private final int depth;
        private final long perLayer;
        private final long total;
        private long index;

        StripIterator(RegionBounds region, long startIndex) {
            this.region = region;
            this.width = region.max().getX() - region.min().getX() + 1;
            this.depth = region.max().getZ() - region.min().getZ() + 1;
            this.perLayer = (long) width * depth;
            this.total = region.blockVolume();
            this.index = startIndex;
        }

        @Override
        public boolean hasNext() {
            return index < total;
        }

        @Override
        public BlockPos next() {
            if (!hasNext()) {
                throw new NoSuchElementException("Mining pattern exhausted");
            }
            long layerIndex = index / perLayer;
            long remainder = index % perLayer;
            long zIndex = remainder / width;
            long xOrdinal = remainder % width;
            boolean reversed = (zIndex % 2) == 1;
            long xIndex = reversed ? (width - 1 - xOrdinal) : xOrdinal;

            int y = region.max().getY() - (int) layerIndex;
            int z = region.min().getZ() + (int) zIndex;
            int x = region.min().getX() + (int) xIndex;
            index++;
            return new BlockPos(x, y, z);
        }
    }
}
