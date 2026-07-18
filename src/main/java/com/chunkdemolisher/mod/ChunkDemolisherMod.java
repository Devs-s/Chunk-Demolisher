package com.chunkdemolisher.mod;

import com.chunkdemolisher.mod.commands.MinerCommand;
import com.chunkdemolisher.mod.config.ModConfig;
import com.chunkdemolisher.mod.events.PlayerConnectionHandler;
import com.chunkdemolisher.mod.events.ServerTickHandler;
import com.chunkdemolisher.mod.gui.net.MinerNetworking;
import com.chunkdemolisher.mod.gui.net.MinerServerNetworkHandlers;
import com.chunkdemolisher.mod.utils.MinerLog;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/**
 * Main mod entrypoint. Registers everything that needs to exist on both
 * the logical server and logical client: config loading, networking
 * payload registration, commands, and the server tick loop that drives
 * mining jobs forward.
 *
 * <p>Client-only concerns (screens, keybindings, in-world rendering) live
 * in {@link ChunkDemolisherModClient} instead, per Fabric's client/server
 * entrypoint separation - this file must never reference client-only
 * classes directly, since it also runs on dedicated servers with no
 * client classes on the classpath at all.</p>
 */
public class ChunkDemolisherMod implements ModInitializer {

    public static final String MOD_ID = "chunkdemolisher";

    @Override
    public void onInitialize() {
        MinerLog.info("Chunk-Demolisher initializing...");

        // Force config load early so defaults are written to disk on first run.
        ModConfig.get();

        MinerNetworking.registerCommon();
        MinerServerNetworkHandlers.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> MinerCommand.register(dispatcher, registryAccess));

        ServerTickHandler.register();
        PlayerConnectionHandler.register();

        MinerLog.info("Chunk-Demolisher initialized.");
    }
}
