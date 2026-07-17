package com.chunkdemolisher.mod.events;

import com.chunkdemolisher.mod.ai.MiningAI;
import com.chunkdemolisher.mod.config.ModConfig;
import com.chunkdemolisher.mod.mining.MiningJob;
import com.chunkdemolisher.mod.mining.MiningJobManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/**
 * Central tick hook. Registered once in {@code ChunkDemolisherMod.onInitialize}.
 *
 * <p>Every server tick, every player's active job (if any) gets a bounded
 * slice of work via {@link MiningAI#tick}, budgeted by
 * {@link ModConfig#maxOperationsPerTick} so a large batch of simultaneous
 * miners can't tank server TPS - this is the mechanism behind the "Server
 * TPS impact" dashboard readout.</p>
 */
public final class ServerTickHandler {

    private static final MiningAI AI = new MiningAI();
    private static int deferredRetryCounter = 0;

    private ServerTickHandler() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ServerTickHandler::onEndTick);
    }

    private static void onEndTick(MinecraftServer server) {
        int budget = ModConfig.get().maxOperationsPerTick;

        for (MiningJob job : MiningJobManager.get().allActiveJobs()) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(job.getOwnerId());
            if (player == null) {
                continue; // Player offline - job stays paused-in-place, safe to skip this tick.
            }
            RegistryKey<World> dimensionKey = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(job.getDimensionId()));
            ServerWorld world = server.getWorld(dimensionKey);
            if (world == null) {
                continue;
            }
            AI.tick(job, player, world, budget);
        }

        // Deferred-section retries are comparatively expensive (re-scans hazards), so only run
        // them every couple of seconds rather than every tick.
        deferredRetryCounter++;
        if (deferredRetryCounter >= 40) {
            deferredRetryCounter = 0;
            for (MiningJob job : MiningJobManager.get().allActiveJobs()) {
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(job.getOwnerId());
                if (player == null) continue;
                RegistryKey<World> dimensionKey = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(job.getDimensionId()));
                ServerWorld world = server.getWorld(dimensionKey);
                if (world != null) {
                    AI.retryDeferredSections(job, world);
                }
            }
        }
    }
}
