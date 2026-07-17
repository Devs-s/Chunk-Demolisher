package com.chunkdemolisher.mod.mining;

/** Lifecycle states for a {@link MiningJob}. */
public enum JobStatus {
    /** Region/storage/tools configured but mining has not started yet. */
    CONFIGURED,
    /** Actively mining. */
    RUNNING,
    /** Explicitly paused by the player; resumes exactly where it left off. */
    PAUSED,
    /** Temporarily halted by a safety system (low health, no tools, storage full, hazard). Distinct
     *  from PAUSED so the GUI/statistics can tell the difference between "player chose to pause"
     *  and "the AI protected itself". Resumes automatically once the condition clears, unless the
     *  player also explicitly paused. */
    SAFETY_HOLD,
    /** Every target position in the region has been visited. */
    COMPLETED,
    /** Stopped permanently by the player; will not resume without being reconfigured. */
    STOPPED
}
