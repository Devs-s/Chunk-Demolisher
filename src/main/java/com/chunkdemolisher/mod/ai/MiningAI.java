package com.chunkdemolisher.mod.ai;

import com.chunkdemolisher.mod.config.ModConfig;
import com.chunkdemolisher.mod.mining.JobStatus;
import com.chunkdemolisher.mod.mining.MiningJob;
import com.chunkdemolisher.mod.pathfinding.AStarPathfinder;
import com.chunkdemolisher.mod.pathfinding.PathCache;
import com.chunkdemolisher.mod.safety.HazardScanResult;
import com.chunkdemolisher.mod.safety.HazardScanner;
import com.chunkdemolisher.mod.safety.SurvivalMonitor;
import com.chunkdemolisher.mod.safety.SurvivalStatus;
import com.chunkdemolisher.mod.utils.MinerLog;
import com.chunkdemolisher.mod.utils.PosUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Drives a single {@link MiningJob} forward one tick at a time.
 *
 * <p>Design note on autonomy model: rather than physically walking the
 * player's entity around (which would be jarring and could itself cause
 * accidental deaths from client-server desync), this implementation
 * teleports the AI-controlled "mining front" logically - it operates on
 * the world directly at the target position, breaking blocks and
 * collecting drops as if a silent, tireless worker were standing there,
 * while the player's own avatar is left free to do anything else. This is
 * the same trust model as vanilla hopper/dispenser automation, just
 * orchestrated at a higher level. If you want the player's actual entity
 * to walk the route instead (e.g. for a "watch it mine" experience),
 * swap the block-break/travel calls in this class for entity movement
 * calls - the rest of the state machine (safety checks, storage, tools)
 * is unaffected either way.</p>
 */
public class MiningAI {

    private static final Map<java.util.UUID, AStarPathfinder> PATHFINDERS = new ConcurrentHashMap<>();

    /**
     * Advances the given job by up to {@code operationBudget} block
     * operations this tick. Called from the server tick event for every
     * active job.
     */
    public void tick(MiningJob job, ServerPlayerEntity player, ServerWorld world, int operationBudget) {
        if (job.getStatus() != JobStatus.RUNNING) {
            return;
        }

        job.getStatistics().recordTick();

        SurvivalMonitor survivalMonitor = new SurvivalMonitor(job.getSafetySettings());
        SurvivalStatus survival = survivalMonitor.check(player);
        if (survival.shouldRetreat()) {
            handleSurvivalRetreat(job, player, survival);
            return;
        }

        int operationsThisTick = 0;
        while (operationsThisTick < operationBudget) {
            if (job.getToolManager().needsReplacement(job.getSafetySettings().toolDurabilityThresholdPercent)) {
                if (!handleToolReplacement(job, world)) {
                    return; // Halted: no replacement tool available.
                }
            }

            if (!job.getStorageManager().hasAnyCapacity(world)) {
                job.setStatus(JobStatus.SAFETY_HOLD);
                MinerLog.warn("Job {}: all storage full, holding", job.getJobId());
                job.getStatistics().recordSafetyEvent();
                return;
            }

            Iterator<BlockPos> iterator = job.getOrCreateIterator();
            if (!iterator.hasNext()) {
                job.setStatus(JobStatus.COMPLETED);
                MinerLog.info("Job {}: mining complete", job.getJobId());
                return;
            }

            BlockPos target = iterator.next();

            if (!world.isChunkLoaded(target.getX() >> 4, target.getZ() >> 4)) {
                // Chunk-unload recovery: defer this section and move on rather than stalling.
                job.getDeferredSections().add(target);
                job.markCompleted(target);
                continue;
            }

            HazardScanner hazardScanner = new HazardScanner(job.getSafetySettings());
            HazardScanResult scan = hazardScanner.scan(world, target);
            if (!scan.safe) {
                handleHazard(job, player, world, target, scan);
                if (scan.recommendRetreat) {
                    return;
                }
                // Not retreat-worthy: skip this single block, defer it for a later safe pass.
                job.getDeferredSections().add(target);
                job.markCompleted(target);
                operationsThisTick++;
                continue;
            }

            mineBlock(job, world, target);
            job.markCompleted(target);
            operationsThisTick++;
        }
    }

    private boolean handleToolReplacement(MiningJob job, ServerWorld world) {
        boolean replaced = job.getToolManager().findAndEquipReplacement(world, job.getStorageManager());
        if (!replaced) {
            job.setStatus(JobStatus.SAFETY_HOLD);
            job.getStatistics().recordSafetyEvent();
            MinerLog.warn("Job {}: no replacement pickaxe found, holding", job.getJobId());
            return false;
        }
        job.getStatistics().recordPickaxeConsumed();
        return true;
    }

    private void mineBlock(MiningJob job, ServerWorld world, BlockPos target) {
        BlockState state = world.getBlockState(target);
        if (state.isAir()) {
            return; // Already clear, nothing to do (common right after a chunk reload/defer replay).
        }

        Block block = state.getBlock();
        boolean isOre = state.isIn(BlockTags.COAL_ORES) || state.isIn(BlockTags.IRON_ORES)
                || state.isIn(BlockTags.GOLD_ORES) || state.isIn(BlockTags.DIAMOND_ORES)
                || state.isIn(BlockTags.EMERALD_ORES) || state.isIn(BlockTags.LAPIS_ORES)
                || state.isIn(BlockTags.REDSTONE_ORES) || state.isIn(BlockTags.COPPER_ORES);

        List<ItemStack> drops = Block.getDroppedStacks(state, world, target, world.getBlockEntity(target),
                null, job.getToolManager().getCurrentTool());

        world.breakBlock(target, false);
        job.getToolManager().getCurrentTool().damage(1, null, null);

        job.getStatistics().recordBlockMined(isOre);

        List<ItemStack> leftover = job.getStorageManager().depositAll(world, drops);
        if (!leftover.isEmpty()) {
            // Storage couldn't take everything this pass; drop it in the world at the mining
            // front rather than silently discarding, so nothing is ever truly lost.
            for (ItemStack stack : leftover) {
                world.spawnEntity(new ItemEntity(world, target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, stack));
            }
        }
    }

    private void handleHazard(MiningJob job, ServerPlayerEntity player, ServerWorld world, BlockPos target, HazardScanResult scan) {
        job.getStatistics().recordSafetyEvent();
        MinerLog.warn("Job {}: hazard(s) detected at {}: {}", job.getJobId(), target, scan.hazards);
        pathfinderFor(job).onHazardDetectedNear(target);

        if (scan.recommendRetreat) {
            job.setStatus(JobStatus.SAFETY_HOLD);
            if (job.getSafetySettings().emergencyTeleportEnabled) {
                teleportToSafety(job, player, world);
            }
        }
    }

    private void handleSurvivalRetreat(MiningJob job, ServerPlayerEntity player, SurvivalStatus survival) {
        job.setStatus(JobStatus.SAFETY_HOLD);
        job.getStatistics().recordSafetyEvent();
        job.getStatistics().recordDeathPrevented();
        MinerLog.warn("Job {}: survival retreat triggered: {}", job.getJobId(), survival.warnings());
        if (job.getSafetySettings().emergencyTeleportEnabled) {
            player.teleport((net.minecraft.server.world.ServerWorld) player.getWorld(),
                    job.getOriginPosition().getX() + 0.5,
                    job.getOriginPosition().getY(),
                    job.getOriginPosition().getZ() + 0.5,
                    java.util.Set.of(), player.getYaw(), player.getPitch(), false);
        }
    }

    private void teleportToSafety(MiningJob job, ServerPlayerEntity player, ServerWorld world) {
        BlockPos origin = job.getOriginPosition();
        player.teleport(world, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5,
                java.util.Set.of(), player.getYaw(), player.getPitch(), false);
    }

    private AStarPathfinder pathfinderFor(MiningJob job) {
        return PATHFINDERS.computeIfAbsent(job.getJobId(),
                id -> new AStarPathfinder(new PathCache(), job.getSafetySettings(), ModConfig.get().maxPathfindingNodes));
    }

    /** Attempts to reprocess previously deferred sections once conditions may have changed (called periodically, not every tick). */
    public void retryDeferredSections(MiningJob job, ServerWorld world) {
        if (job.getDeferredSections().isEmpty()) {
            return;
        }
        List<BlockPos> stillDeferred = new ArrayList<>();
        HazardScanner hazardScanner = new HazardScanner(job.getSafetySettings());
        int checked = 0;
        while (!job.getDeferredSections().isEmpty() && checked < 32) {
            BlockPos pos = job.getDeferredSections().poll();
            checked++;
            if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
                stillDeferred.add(pos);
                continue;
            }
            HazardScanResult scan = hazardScanner.scan(world, pos);
            if (scan.safe && !world.getBlockState(pos).isAir()) {
                mineBlock(job, world, pos);
            } else if (!scan.safe) {
                stillDeferred.add(pos);
            }
        }
        job.getDeferredSections().addAll(stillDeferred);
    }
}
