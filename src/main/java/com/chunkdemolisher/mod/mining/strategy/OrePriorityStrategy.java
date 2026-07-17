package com.chunkdemolisher.mod.mining.strategy;

import com.chunkdemolisher.mod.mining.MiningPatternStrategy;
import com.chunkdemolisher.mod.utils.RegionBounds;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Reorders whole Y-layers so the layers statistically richest in valuable
 * ore (per vanilla 1.21 overworld generation bands) are mined first, while
 * still sweeping each individual layer in simple row order.
 *
 * <p>This is a heuristic, not a guarantee - actual ore placement is only
 * known once chunks are scanned. It exists so players who care more about
 * "diamonds sooner" than "tidy top-down room" can opt in. Y-band weights
 * are intentionally simple and easy to retune as generation data changes.</p>
 */
public class OrePriorityStrategy implements MiningPatternStrategy {

    @Override
    public Iterator<BlockPos> iterate(RegionBounds region) {
        return new PriorityIterator(region, 0);
    }

    @Override
    public Iterator<BlockPos> resumeFrom(RegionBounds region, BlockPos lastCompleted) {
        if (lastCompleted == null) {
            return iterate(region);
        }
        List<Integer> layerOrder = buildLayerOrder(region);
        int width = region.max().getX() - region.min().getX() + 1;
        int depth = region.max().getZ() - region.min().getZ() + 1;
        long perLayer = (long) width * depth;

        int layerPosition = layerOrder.indexOf(lastCompleted.getY());
        long withinLayerIndex = (long) (lastCompleted.getZ() - region.min().getZ()) * width
                + (lastCompleted.getX() - region.min().getX());
        long startIndex = (long) Math.max(layerPosition, 0) * perLayer + withinLayerIndex + 1;
        return new PriorityIterator(region, startIndex);
    }

    @Override
    public long estimateTotalBlocks(RegionBounds region) {
        return region.blockVolume();
    }

    /** Higher score = mined earlier. Approximates 1.21 ore distribution peaks. */
    private static double scoreForY(int y) {
        // Deepslate diamond/ancient-debris-adjacent band.
        if (y <= -48 && y >= -64) return 100;
        // Diamond/redstone rich band.
        if (y <= -16 && y > -48) return 90;
        // Gold + general deepslate ore band.
        if (y <= 16 && y > -16) return 60;
        // Iron-heavy band.
        if (y <= 64 && y > 16) return 40;
        // Surface / coal-dominant band.
        return 10;
    }

    private static List<Integer> buildLayerOrder(RegionBounds region) {
        List<Integer> ys = new ArrayList<>();
        for (int y = region.max().getY(); y >= region.min().getY(); y--) {
            ys.add(y);
        }
        ys.sort(Comparator.comparingDouble(OrePriorityStrategy::scoreForY).reversed());
        return ys;
    }

    private static final class PriorityIterator implements Iterator<BlockPos> {
        private final RegionBounds region;
        private final List<Integer> layerOrder;
        private final int width;
        private final int depth;
        private final long perLayer;
        private final long total;
        private long index;

        PriorityIterator(RegionBounds region, long startIndex) {
            this.region = region;
            this.layerOrder = buildLayerOrder(region);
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
            int layerPosition = (int) (index / perLayer);
            long remainder = index % perLayer;
            long zIndex = remainder / width;
            long xIndex = remainder % width;

            int y = layerOrder.get(layerPosition);
            int z = region.min().getZ() + (int) zIndex;
            int x = region.min().getX() + (int) xIndex;
            index++;
            return new BlockPos(x, y, z);
        }
    }
}
