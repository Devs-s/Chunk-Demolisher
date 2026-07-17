package com.chunkdemolisher.mod.mining;

import com.chunkdemolisher.mod.utils.RegionBounds;
import net.minecraft.util.math.BlockPos;

import java.util.Iterator;

/**
 * Produces the ordered sequence of block positions a mining job should
 * visit, given the region and current progress.
 *
 * <p>Implementations must be resumable: given a {@code lastCompleted}
 * position, {@link #resumeFrom(RegionBounds, BlockPos)} must return an
 * iterator that picks up immediately after that position in the same
 * deterministic order the original iterator would have produced. This is
 * what allows a job to survive chunk unloads, server restarts, and manual
 * pause/resume without re-mining or skipping blocks.</p>
 */
public interface MiningPatternStrategy {

    /** Full ordered iterator over every target position in the region. */
    Iterator<BlockPos> iterate(RegionBounds region);

    /**
     * An iterator that resumes immediately after {@code lastCompleted}.
     * If {@code lastCompleted} is null, behaves like {@link #iterate}.
     */
    Iterator<BlockPos> resumeFrom(RegionBounds region, BlockPos lastCompleted);

    /** Rough estimate of total target blocks, used for GUI ETA/progress display. */
    long estimateTotalBlocks(RegionBounds region);
}
