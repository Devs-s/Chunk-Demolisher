package com.chunkdemolisher.mod.mining;

import com.chunkdemolisher.mod.utils.MinerLog;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-wide registry of active {@link MiningJob}s, keyed by owning
 * player. One job per player is active at a time in this implementation
 * (multiple *saved* jobs per player are supported via
 * {@link com.chunkdemolisher.mod.persistence.JobPersistence}; only one can be
 * RUNNING/PAUSED at once, matching the "select a region, start/stop" UX
 * the spec describes).
 */
public class MiningJobManager {

    private static final MiningJobManager INSTANCE = new MiningJobManager();

    private final Map<UUID, MiningJob> activeJobsByPlayer = new ConcurrentHashMap<>();
    /** All saved jobs (running or not) per player, keyed by job id, for the save/reload workflow. */
    private final Map<UUID, Map<UUID, MiningJob>> savedJobsByPlayer = new ConcurrentHashMap<>();

    public static MiningJobManager get() {
        return INSTANCE;
    }

    public Optional<MiningJob> getActiveJob(UUID playerId) {
        return Optional.ofNullable(activeJobsByPlayer.get(playerId));
    }

    public void setActiveJob(UUID playerId, MiningJob job) {
        activeJobsByPlayer.put(playerId, job);
        savedJobsByPlayer.computeIfAbsent(playerId, k -> new HashMap<>()).put(job.getJobId(), job);
        MinerLog.info("MiningJobManager: job {} is now active for player {}", job.getJobId(), playerId);
    }

    public void clearActiveJob(UUID playerId) {
        activeJobsByPlayer.remove(playerId);
    }

    public Map<UUID, MiningJob> getSavedJobs(UUID playerId) {
        return savedJobsByPlayer.computeIfAbsent(playerId, k -> new HashMap<>());
    }

    public void registerSavedJob(UUID playerId, MiningJob job) {
        savedJobsByPlayer.computeIfAbsent(playerId, k -> new HashMap<>()).put(job.getJobId(), job);
    }

    public void removeSavedJob(UUID playerId, UUID jobId) {
        Map<UUID, MiningJob> jobs = savedJobsByPlayer.get(playerId);
        if (jobs != null) {
            jobs.remove(jobId);
        }
        MiningJob active = activeJobsByPlayer.get(playerId);
        if (active != null && active.getJobId().equals(jobId)) {
            activeJobsByPlayer.remove(playerId);
        }
    }

    public Iterable<MiningJob> allActiveJobs() {
        return activeJobsByPlayer.values();
    }
}
