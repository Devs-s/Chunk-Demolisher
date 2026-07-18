package com.chunkdemolisher.mod.commands;

import com.chunkdemolisher.mod.config.ModConfig;
import com.chunkdemolisher.mod.mining.JobStatus;
import com.chunkdemolisher.mod.mining.MiningJob;
import com.chunkdemolisher.mod.mining.MiningJobManager;
import com.chunkdemolisher.mod.mining.MiningPattern;
import com.chunkdemolisher.mod.persistence.JobPersistence;
import com.chunkdemolisher.mod.utils.RegionBounds;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.Optional;
import java.util.UUID;

import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.word;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Registers the {@code /miner} command tree. Commands are a secondary
 * interface to the mod's functionality - the primary interface is the GUI
 * (see {@code miner.gui}) - but every core action is reachable from
 * commands too, both for players who prefer them and for use in
 * command blocks / automation.
 */
public final class MinerCommand {

    private MinerCommand() {
    }

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher, CommandRegistryAccess registryAccess) {
        dispatcher.register(literal("miner")
                .then(literal("start").executes(MinerCommand::start))
                .then(literal("stop").executes(MinerCommand::stop))
                .then(literal("pause").executes(MinerCommand::pause))
                .then(literal("resume").executes(MinerCommand::resume))
                .then(literal("select")
                        .then(argument("pattern", word())
                                .executes(MinerCommand::selectWithPattern))
                        .executes(MinerCommand::select))
                .then(literal("storage").executes(MinerCommand::storage))
                .then(literal("tools").executes(MinerCommand::tools))
                .then(literal("stats").executes(MinerCommand::stats))
                .then(literal("reset").executes(MinerCommand::reset))
                .then(literal("export").executes(MinerCommand::exportJob))
                .then(literal("import")
                        .then(argument("jobId", word()).executes(MinerCommand::importJob))));
    }

    private static ServerPlayerEntity playerOf(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return ctx.getSource().getPlayerOrThrow();
    }

    private static int start(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = playerOf(ctx);
        Optional<MiningJob> job = MiningJobManager.get().getActiveJob(player.getUuid());
        if (job.isEmpty()) {
            ctx.getSource().sendError(Text.translatable("command.chunkdemolisher.no_job"));
            return 0;
        }
        job.get().setStatus(JobStatus.RUNNING);
        JobPersistence.save(job.get());
        ctx.getSource().sendFeedback(() -> Text.translatable("command.chunkdemolisher.started"), false);
        return 1;
    }

    private static int stop(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = playerOf(ctx);
        Optional<MiningJob> job = MiningJobManager.get().getActiveJob(player.getUuid());
        job.ifPresent(j -> {
            j.setStatus(JobStatus.STOPPED);
            JobPersistence.save(j);
        });
        ctx.getSource().sendFeedback(() -> Text.translatable("command.chunkdemolisher.stopped"), false);
        return 1;
    }

    private static int pause(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = playerOf(ctx);
        Optional<MiningJob> job = MiningJobManager.get().getActiveJob(player.getUuid());
        job.ifPresent(j -> {
            j.setStatus(JobStatus.PAUSED);
            JobPersistence.save(j);
        });
        ctx.getSource().sendFeedback(() -> Text.translatable("command.chunkdemolisher.paused"), false);
        return 1;
    }

    private static int resume(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = playerOf(ctx);
        Optional<MiningJob> job = MiningJobManager.get().getActiveJob(player.getUuid());
        job.ifPresent(j -> j.setStatus(JobStatus.RUNNING));
        ctx.getSource().sendFeedback(() -> Text.translatable("command.chunkdemolisher.resumed"), false);
        return 1;
    }

    /**
     * Creates a new job from the player's current position out to a
     * default-sized region (this is the command-line fallback; the GUI's
     * chunk-selection screen is the primary, more precise way to do this).
     */
    private static int select(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return createDefaultJob(ctx, MiningPattern.LAYER_BY_LAYER);
    }

    private static int selectWithPattern(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String patternName = getString(ctx, "pattern").toUpperCase();
        MiningPattern pattern;
        try {
            pattern = MiningPattern.valueOf(patternName);
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(Text.literal("Unknown pattern: " + patternName
                    + ". Valid: LAYER_BY_LAYER, SPIRAL, QUARRY_STRIP, ORE_PRIORITY"));
            return 0;
        }
        return createDefaultJob(ctx, pattern);
    }

    private static int createDefaultJob(CommandContext<ServerCommandSource> ctx, MiningPattern pattern) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = playerOf(ctx);
        BlockPos origin = player.getBlockPos();

        // Default region: a modest 3x3 chunk square centered on the player, from bedrock+1 to
        // the player's current Y - a conservative default so an unconfigured /miner select
        // doesn't immediately try to eat 12 chunks' worth of world.
        int halfWidth = 24; // 1.5 chunks each direction -> 3 chunks wide.
        RegionBounds region = new RegionBounds(
                origin.add(-halfWidth, -(origin.getY() - ((net.minecraft.server.world.ServerWorld) player.getWorld()).getBottomY()) + 1, -halfWidth),
                origin.add(halfWidth, 0, halfWidth));

        int maxChunks = ModConfig.get().maxChunksPerJob;
        if (region.exceedsChunkLimit(maxChunks)) {
            ctx.getSource().sendError(Text.literal("Selected region exceeds the " + maxChunks + "-chunk limit."));
            return 0;
        }

        MiningJob job = new MiningJob(UUID.randomUUID(), player.getUuid(),
                ((net.minecraft.server.world.ServerWorld) player.getWorld()).getRegistryKey().getValue().toString(),
                region, pattern, ModConfig.get().defaultSafety.copy(), origin);

        MiningJobManager.get().setActiveJob(player.getUuid(), job);
        JobPersistence.save(job);

        ctx.getSource().sendFeedback(() -> Text.literal("Created mining job covering " + region.chunkCount()
                + " chunk(s) using " + pattern + " pattern. Configure storage/tools via the GUI, then /miner start."), false);
        return 1;
    }

    private static int storage(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ctx.getSource().sendFeedback(() -> Text.literal("Open the Chunk-Demolisher GUI (bind a key to open the Dashboard screen) "
                + "to register storage rooms visually, or use the Storage Configuration screen directly."), false);
        return 1;
    }

    private static int tools(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ctx.getSource().sendFeedback(() -> Text.literal("Open the Chunk-Demolisher GUI's Storage & Tools screen, register a chest room, "
                + "then choose that room as the one holding spare pickaxes."), false);
        return 1;
    }

    private static int stats(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = playerOf(ctx);
        Optional<MiningJob> job = MiningJobManager.get().getActiveJob(player.getUuid());
        if (job.isEmpty()) {
            ctx.getSource().sendError(Text.translatable("command.chunkdemolisher.no_job"));
            return 0;
        }
        var stats = job.get().getStatistics();
        ctx.getSource().sendFeedback(() -> Text.literal(String.format(
                "Session: %d blocks (%d ores), %d trips | Lifetime: %d blocks (%d ores), %d pickaxes used",
                stats.session().blocksMined, stats.session().oresMined, stats.session().tripsCompleted,
                stats.lifetime().blocksMined, stats.lifetime().oresMined, stats.lifetime().pickaxesConsumed)), false);
        return 1;
    }

    private static int reset(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = playerOf(ctx);
        MiningJobManager.get().clearActiveJob(player.getUuid());
        ctx.getSource().sendFeedback(() -> Text.literal("Active job cleared."), false);
        return 1;
    }

    private static int exportJob(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = playerOf(ctx);
        Optional<MiningJob> job = MiningJobManager.get().getActiveJob(player.getUuid());
        if (job.isEmpty()) {
            ctx.getSource().sendError(Text.translatable("command.chunkdemolisher.no_job"));
            return 0;
        }
        JobPersistence.save(job.get());
        UUID jobId = job.get().getJobId();
        ctx.getSource().sendFeedback(() -> Text.literal("Job exported. ID: " + jobId
                + " (saved under config/chunkdemolisher/jobs/" + player.getUuid() + "/" + jobId + ".dat)"), false);
        return 1;
    }

    private static int importJob(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity player = playerOf(ctx);
        String jobIdStr = getString(ctx, "jobId");
        UUID jobId;
        try {
            jobId = UUID.fromString(jobIdStr);
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(Text.literal("Invalid job id."));
            return 0;
        }
        JobPersistence.loadAllForPlayer(player.getUuid());
        MiningJob job = MiningJobManager.get().getSavedJobs(player.getUuid()).get(jobId);
        if (job == null) {
            ctx.getSource().sendError(Text.literal("No saved job with that id was found."));
            return 0;
        }
        MiningJobManager.get().setActiveJob(player.getUuid(), job);
        ctx.getSource().sendFeedback(() -> Text.literal("Job " + jobId + " imported and set active."), false);
        return 1;
    }
}
