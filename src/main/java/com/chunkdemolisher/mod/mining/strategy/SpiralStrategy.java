package com.chunkdemolisher.mod.mining.strategy;

import com.chunkdemolisher.mod.mining.MiningPatternStrategy;
import com.chunkdemolisher.mod.utils.RegionBounds;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Mines each layer in an inward spiral starting from the layer's center.
 * Useful when the player wants the excavation to visually read as a spiral
 * shaft/room, and it also tends to keep the AI's active dig front compact
 * (good for torch/light placement and hazard scanning radius reuse).
 *
 * <p>The spiral offset sequence for a given width/depth is computed once
 * and cached, since it's independent of which layer we're on - only the Y
 * coordinate changes between layers.</p>
 */
public class SpiralStrategy implements MiningPatternStrategy {

    /** Cache keyed by "width,depth" so repeated jobs with the same footprint reuse the sequence. */
    private static final Map<Long, List<int[]>> SPIRAL_CACHE = new HashMap<>();

    @Override
    public Iterator<BlockPos> iterate(RegionBounds region) {
        return new SpiralIterator(region, 0);
    }

    @Override
    public Iterator<BlockPos> resumeFrom(RegionBounds region, BlockPos lastCompleted) {
        if (lastCompleted == null) {
            return iterate(region);
        }
        int width = region.max().getX() - region.min().getX() + 1;
        int depth = region.max().getZ() - region.min().getZ() + 1;
        List<int[]> spiral = spiralFor(width, depth);
        long layerIndex = region.max().getY() - lastCompleted.getY();
        int xIndex = lastCompleted.getX() - region.min().getX();
        int zIndex = lastCompleted.getZ() - region.min().getZ();

        long withinLayerIndex = -1;
        for (int i = 0; i < spiral.size(); i++) {
            int[] cell = spiral.get(i);
            if (cell[0] == xIndex && cell[1] == zIndex) {
                withinLayerIndex = i;
                break;
            }
        }
        if (withinLayerIndex < 0) {
            // Shouldn't happen, but fail safe by restarting the current layer.
            withinLayerIndex = -1;
        }
        long startIndex = layerIndex * spiral.size() + withinLayerIndex + 1;
        return new SpiralIterator(region, startIndex);
    }

    @Override
    public long estimateTotalBlocks(RegionBounds region) {
        return region.blockVolume();
    }

    private static List<int[]> spiralFor(int width, int depth) {
        long key = ((long) width << 32) | (depth & 0xFFFFFFFFL);
        return SPIRAL_CACHE.computeIfAbsent(key, k -> buildSpiral(width, depth));
    }

    /** Standard rectangular inward spiral, starting near the center and winding outward-in via ring peeling from the outside. */
    private static List<int[]> buildSpiral(int width, int depth) {
        List<int[]> result = new ArrayList<>(width * depth);
        boolean[][] visited = new boolean[width][depth];
        int left = 0, right = width - 1, top = 0, bottom = depth - 1;
        int total = width * depth;

        while (result.size() < total) {
            for (int x = left; x <= right && result.size() < total; x++) {
                if (!visited[x][top]) {
                    visited[x][top] = true;
                    result.add(new int[]{x, top});
                }
            }
            top++;
            for (int z = top; z <= bottom && result.size() < total; z++) {
                if (!visited[right][z]) {
                    visited[right][z] = true;
                    result.add(new int[]{right, z});
                }
            }
            right--;
            for (int x = right; x >= left && result.size() < total; x--) {
                if (!visited[x][bottom]) {
                    visited[x][bottom] = true;
                    result.add(new int[]{x, bottom});
                }
            }
            bottom--;
            for (int z = bottom; z >= top && result.size() < total; z--) {
                if (!visited[left][z]) {
                    visited[left][z] = true;
                    result.add(new int[]{left, z});
                }
            }
            left++;
            if (left > right || top > bottom) {
                break;
            }
        }
        return result;
    }

    private static final class SpiralIterator implements Iterator<BlockPos> {
        private final RegionBounds region;
        private final List<int[]> spiral;
        private final long total;
        private long index;

        SpiralIterator(RegionBounds region, long startIndex) {
            this.region = region;
            int width = region.max().getX() - region.min().getX() + 1;
            int depth = region.max().getZ() - region.min().getZ() + 1;
            this.spiral = spiralFor(width, depth);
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
            long layerIndex = index / spiral.size();
            int withinLayer = (int) (index % spiral.size());
            int[] cell = spiral.get(withinLayer);
            int y = region.max().getY() - (int) layerIndex;
            int x = region.min().getX() + cell[0];
            int z = region.min().getZ() + cell[1];
            index++;
            return new BlockPos(x, y, z);
        }
    }
}
