package com.chunkdemolisher.mod.mining.strategy;

import com.chunkdemolisher.mod.mining.MiningPatternStrategy;
import com.chunkdemolisher.mod.utils.RegionBounds;
import net.minecraft.util.math.BlockPos;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Mines the region one horizontal layer (Y level) at a time, from the
 * highest Y down to the lowest, sweeping X within Z within each layer.
 *
 * <p>Top-down order is the safest default pattern: it means the AI is
 * always standing on solid, already-scanned ground rather than digging
 * into an unknown column below itself, which is the single biggest
 * contributor to fall/lava/void accidents in naive quarry bots.</p>
 *
 * <p>Because the visiting order is a strict nested loop, every position
 * maps to a unique linear index and vice-versa. That lets {@link #resumeFrom}
 * jump straight to the right index in O(1) instead of replaying the whole
 * iteration - essential for regions with millions of blocks.</p>
 */
public class LayerByLayerStrategy implements MiningPatternStrategy {

    @Override
    public Iterator<BlockPos> iterate(RegionBounds region) {
        return new LayerIterator(region, 0);
    }

    @Override
    public Iterator<BlockPos> resumeFrom(RegionBounds region, BlockPos lastCompleted) {
        if (lastCompleted == null) {
            return iterate(region);
        }
        long index = indexOf(region, lastCompleted);
        return new LayerIterator(region, index + 1);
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
        long xIndex = pos.getX() - region.min().getX();
        long perLayer = (long) width * depth;
        return layerIndex * perLayer + zIndex * width + xIndex;
    }

    /** Lazily converts a linear index back into world coordinates for this region. */
    private static final class LayerIterator implements Iterator<BlockPos> {
        private final RegionBounds region;
        private final int width;
        private final int depth;
        private final long perLayer;
        private final long total;
        private long index;

        LayerIterator(RegionBounds region, long startIndex) {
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
            long xIndex = remainder % width;

            int y = region.max().getY() - (int) layerIndex;
            int z = region.min().getZ() + (int) zIndex;
            int x = region.min().getX() + (int) xIndex;
            index++;
            return new BlockPos(x, y, z);
        }
    }
}
