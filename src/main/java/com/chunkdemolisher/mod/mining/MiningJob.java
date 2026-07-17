package com.chunkdemolisher.mod.mining;

import com.chunkdemolisher.mod.config.SafetySettings;
import com.chunkdemolisher.mod.statistics.StatisticsTracker;
import com.chunkdemolisher.mod.storage.StorageManager;
import com.chunkdemolisher.mod.tools.ToolManager;
import com.chunkdemolisher.mod.utils.RegionBounds;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.UUID;

/**
 * A single autonomous mining job: the region to excavate, the pattern to
 * use, the storage/tool rooms to use, safety configuration, and current
 * progress. This is the unit that gets saved/loaded by
 * {@link com.chunkdemolisher.mod.persistence.JobPersistence} and driven forward
 * one target block at a time by
 * {@link com.chunkdemolisher.mod.ai.MiningAI}.
 *
 * <p>Progress is tracked as "last completed target position" rather than
 * an in-memory list of remaining positions, because
 * {@link MiningPatternStrategy} implementations can regenerate an iterator
 * that resumes from any given position in O(1)-ish time - this keeps a
 * job's persisted state tiny (a handful of ints) even for a 12-chunk
 * region with millions of blocks.</p>
 */
public class MiningJob {

    private final UUID jobId;
    private final UUID ownerId;
    private String dimensionId;
    private RegionBounds region;
    private MiningPattern pattern;
    private JobStatus status;
    private BlockPos lastCompletedTarget;
    private BlockPos originPosition; // The player's position when the job was created - "home" for retreats.

    private final SafetySettings safetySettings;
    private final StorageManager storageManager = new StorageManager();
    private final ToolManager toolManager = new ToolManager();
    private final StatisticsTracker statistics = new StatisticsTracker();

    /** Sections the AI had to skip (disconnected caves, unreachable pockets) and should revisit later. */
    private final Deque<BlockPos> deferredSections = new ArrayDeque<>();

    private transient Iterator<BlockPos> activeIterator;

    public MiningJob(UUID jobId, UUID ownerId, String dimensionId, RegionBounds region,
                      MiningPattern pattern, SafetySettings safetySettings, BlockPos originPosition) {
        this.jobId = jobId;
        this.ownerId = ownerId;
        this.dimensionId = dimensionId;
        this.region = region;
        this.pattern = pattern;
        this.status = JobStatus.CONFIGURED;
        this.safetySettings = safetySettings;
        this.originPosition = originPosition;
    }

    public UUID getJobId() {
        return jobId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getDimensionId() {
        return dimensionId;
    }

    public RegionBounds getRegion() {
        return region;
    }

    public MiningPattern getPattern() {
        return pattern;
    }

    public void setPattern(MiningPattern pattern) {
        this.pattern = pattern;
        this.activeIterator = null; // Force regeneration under the new pattern next time we advance.
    }

    public JobStatus getStatus() {
        return status;
    }

    public void setStatus(JobStatus status) {
        this.status = status;
    }

    public BlockPos getLastCompletedTarget() {
        return lastCompletedTarget;
    }

    public BlockPos getOriginPosition() {
        return originPosition;
    }

    public SafetySettings getSafetySettings() {
        return safetySettings;
    }

    public StorageManager getStorageManager() {
        return storageManager;
    }

    public ToolManager getToolManager() {
        return toolManager;
    }

    public StatisticsTracker getStatistics() {
        return statistics;
    }

    public Deque<BlockPos> getDeferredSections() {
        return deferredSections;
    }

    /** Returns (and lazily creates) the resumable target iterator for this job's current pattern/progress. */
    public Iterator<BlockPos> getOrCreateIterator() {
        if (activeIterator == null) {
            activeIterator = MiningPatternStrategyFactory.get(pattern).resumeFrom(region, lastCompletedTarget);
        }
        return activeIterator;
    }

    /** Call once a target position has actually been mined (or confirmed already air) to advance progress. */
    public void markCompleted(BlockPos pos) {
        this.lastCompletedTarget = pos;
    }

    public double progressFraction() {
        long total = MiningPatternStrategyFactory.get(pattern).estimateTotalBlocks(region);
        if (total <= 0) {
            return 1.0;
        }
        if (lastCompletedTarget == null) {
            return 0.0;
        }
        // Cheap approximation: fraction of the Y range covered, refined by row/column position.
        // A perfectly exact count would require re-deriving the linear index, which each strategy
        // already knows how to do internally; for GUI/ETA purposes this approximation is sufficient.
        int totalLayers = region.max().getY() - region.min().getY() + 1;
        int layersDone = region.max().getY() - lastCompletedTarget.getY();
        return Math.min(1.0, Math.max(0.0, (double) layersDone / totalLayers));
    }
}
