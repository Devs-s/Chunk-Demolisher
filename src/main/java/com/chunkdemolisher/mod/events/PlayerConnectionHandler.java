package com.chunkdemolisher.mod.events;

import com.chunkdemolisher.mod.mining.MiningJob;
import com.chunkdemolisher.mod.mining.MiningJobManager;
import com.chunkdemolisher.mod.persistence.JobPersistence;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/**
 * Wires job persistence into the player connection lifecycle:
 * <ul>
 *   <li>On join: reload any jobs the player had saved from a previous session
 *       ("reload mining jobs after restarting Minecraft").</li>
 *   <li>On disconnect: persist the current state of their active job immediately,
 *       so a crash or unexpected disconnect can't lose progress
 *       ("Recovery Systems: Player disconnects").</li>
 *   <li>On server stop: persist every currently active job across all players, covering
 *       the "world reloads" recovery case.</li>
 * </ul>
 */
public final class PlayerConnectionHandler {

    private PlayerConnectionHandler() {
    }

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                JobPersistence.loadAllForPlayer(handler.getPlayer().getUuid()));

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            MiningJobManager.get().getActiveJob(handler.getPlayer().getUuid())
                    .ifPresent(JobPersistence::save);
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (MiningJob job : MiningJobManager.get().allActiveJobs()) {
                JobPersistence.save(job);
            }
        });
    }
}
