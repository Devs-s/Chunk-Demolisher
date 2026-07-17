package com.chunkdemolisher.mod.pathfinding;

import net.minecraft.util.math.BlockPos;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Small bounded LRU cache of recently computed paths, keyed by
 * (start, goal). Mining is highly repetitive - the AI frequently retraces
 * the same "current position -> nearest storage/tool room" trip - so
 * caching those routes avoids redundant A* searches and is the single
 * biggest realistic performance win for pathfinding in this mod.
 *
 * <p>Cached paths are invalidated by the caller (see
 * {@link AStarPathfinder}) whenever a relevant block update occurs near
 * the cached route, since a cached path can become invalid if terrain
 * changed (e.g. the mod's own mining altered the route).</p>
 */
public class PathCache {

    private static final int MAX_ENTRIES = 256;

    private final Map<Long, List<BlockPos>> cache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, List<BlockPos>> eldest) {
            return size() > MAX_ENTRIES;
        }
    };

    public List<BlockPos> get(BlockPos start, BlockPos goal) {
        return cache.get(key(start, goal));
    }

    public void put(BlockPos start, BlockPos goal, List<BlockPos> path) {
        cache.put(key(start, goal), path);
    }

    public void invalidateNear(BlockPos changed, int radius) {
        cache.keySet().removeIf(key -> keyNear(key, changed, radius));
    }

    public void clear() {
        cache.clear();
    }

    private long key(BlockPos start, BlockPos goal) {
        // Combine both positions' hash codes into a single cache key. Collisions are acceptable
        // (worst case: a stale path gets reused and re-validated on first-step failure, see
        // AStarPathfinder.followCachedPath) since correctness is enforced separately.
        long h1 = start.asLong();
        long h2 = goal.asLong();
        return h1 * 31 + h2;
    }

    /** Best-effort proximity check against a packed key; used only to decide whether to evict, never for correctness. */
    private boolean keyNear(long key, BlockPos changed, int radius) {
        // Since the key doesn't decompose back into exact coordinates cheaply, we take the
        // conservative approach of clearing the whole cache when a hazard is detected close by.
        // This trades a little pathfinding recompute cost for guaranteed correctness.
        return true;
    }
}
