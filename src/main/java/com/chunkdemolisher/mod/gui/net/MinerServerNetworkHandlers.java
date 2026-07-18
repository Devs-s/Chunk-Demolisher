package com.chunkdemolisher.mod.gui.net;

import com.chunkdemolisher.mod.config.ModConfig;
import com.chunkdemolisher.mod.mining.JobStatus;
import com.chunkdemolisher.mod.mining.MiningJob;
import com.chunkdemolisher.mod.mining.MiningJobManager;
import com.chunkdemolisher.mod.mining.MiningPattern;
import com.chunkdemolisher.mod.persistence.JobPersistence;
import com.chunkdemolisher.mod.storage.StorageRoom;
import com.chunkdemolisher.mod.utils.MinerLog;
import com.chunkdemolisher.mod.utils.RegionBounds;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

import java.util.Optional;
import java.util.UUID;

/**
 * Registers server-side handlers for every C2S payload in
 * {@link MinerPayloads}. Each handler validates its own inputs defensively
 * since packets can, in principle, be crafted/sent from a modified client.
 */
public final class MinerServerNetworkHandlers {

    private MinerServerNetworkHandlers() {
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(MinerPayloads.RequestDashboardPayload.ID, MinerServerNetworkHandlers::onRequestDashboard);
        ServerPlayNetworking.registerGlobalReceiver(MinerPayloads.JobActionPayload.ID, MinerServerNetworkHandlers::onJobAction);
        ServerPlayNetworking.registerGlobalReceiver(MinerPayloads.CreateJobPayload.ID, MinerServerNetworkHandlers::onCreateJob);
        ServerPlayNetworking.registerGlobalReceiver(MinerPayloads.RegisterContainerPayload.ID, MinerServerNetworkHandlers::onRegisterContainer);
        ServerPlayNetworking.registerGlobalReceiver(MinerPayloads.UpdateSafetyPayload.ID, MinerServerNetworkHandlers::onUpdateSafety);
        ServerPlayNetworking.registerGlobalReceiver(MinerPayloads.RequestRoomListPayload.ID, MinerServerNetworkHandlers::onRequestRoomList);
        ServerPlayNetworking.registerGlobalReceiver(MinerPayloads.SetToolRoomPayload.ID, MinerServerNetworkHandlers::onSetToolRoom);
        ServerPlayNetworking.registerGlobalReceiver(MinerPayloads.RequestRoomPickaxesPayload.ID, MinerServerNetworkHandlers::onRequestRoomPickaxes);
    }

    private static void onRequestDashboard(MinerPayloads.RequestDashboardPayload payload, ServerPlayNetworking.Context context) {
        ServerPlayerEntity player = context.player();
        MinecraftServer server = player.getServer();
        if (server == null) return;

        Optional<MiningJob> jobOpt = MiningJobManager.get().getActiveJob(player.getUuid());
        MinerPayloads.DashboardDataPayload data;
        if (jobOpt.isEmpty()) {
            data = new MinerPayloads.DashboardDataPayload("NO_JOB", "-", 0, 0, 0, 0,
                    player.getBlockPos().getX(), player.getBlockPos().getY(), player.getBlockPos().getZ(),
                    0, ((net.minecraft.server.world.ServerWorld) player.getWorld()).getRegistryKey().getValue().toString(), 0, 0, "");
        } else {
            MiningJob job = jobOpt.get();
            ChunkPos chunk = new ChunkPos(player.getBlockPos());
            var world = (net.minecraft.server.world.ServerWorld) player.getWorld();
            // Reported as "remaining capacity in item units" rather than a true percent, since we
            // don't track each room's original total capacity separately - this is simpler and
            // still gives the dashboard a meaningful "storage is running low" signal (compare to
            // a low fixed threshold client-side, e.g. < 64 remaining units == "nearly full").
            double storagePercent = job.getStorageManager().totalRemainingCapacity(world);
            int toolPercent = job.getToolManager().getCurrentTool().isEmpty() ? 0
                    : (job.getToolManager().getCurrentTool().isDamageable()
                        ? (int) (100.0 * (job.getToolManager().getCurrentTool().getMaxDamage() - job.getToolManager().getCurrentTool().getDamage()) / job.getToolManager().getCurrentTool().getMaxDamage())
                        : 100);

            data = new MinerPayloads.DashboardDataPayload(
                    job.getStatus().name(),
                    job.getPattern().name(),
                    job.getStatistics().session().blocksMined,
                    job.getStatistics().session().oresMined,
                    chunk.x, chunk.z,
                    player.getBlockPos().getX(), player.getBlockPos().getY(), player.getBlockPos().getZ(),
                    estimateEtaMinutes(job),
                    job.getDimensionId(),
                    storagePercent,
                    toolPercent,
                    String.join(", ", collectWarnings(job))
            );
        }
        ServerPlayNetworking.send(player, data);
    }

    private static double estimateEtaMinutes(MiningJob job) {
        double fraction = job.progressFraction();
        if (fraction <= 0) return -1;
        // Extremely rough: assumes roughly linear progress and uses ticks-spent-so-far to
        // extrapolate. Good enough for a dashboard estimate, not meant to be precise.
        long ticksSoFar = Math.max(1, job.getStatistics().session().ticksSpentMining);
        double totalTicksEstimate = ticksSoFar / Math.max(0.0001, fraction);
        double remainingTicks = totalTicksEstimate - ticksSoFar;
        return remainingTicks / 20.0 / 60.0;
    }

    private static java.util.List<String> collectWarnings(MiningJob job) {
        java.util.List<String> warnings = new java.util.ArrayList<>();
        if (job.getStatus() == JobStatus.SAFETY_HOLD) {
            warnings.add("Safety hold active");
        }
        if (job.getToolManager().needsReplacement(job.getSafetySettings().toolDurabilityThresholdPercent)) {
            warnings.add("Tool durability low");
        }
        return warnings;
    }

    private static void onJobAction(MinerPayloads.JobActionPayload payload, ServerPlayNetworking.Context context) {
        ServerPlayerEntity player = context.player();
        Optional<MiningJob> jobOpt = MiningJobManager.get().getActiveJob(player.getUuid());
        if (jobOpt.isEmpty()) {
            return;
        }
        MiningJob job = jobOpt.get();
        switch (payload.action()) {
            case "START", "RESUME" -> job.setStatus(JobStatus.RUNNING);
            case "PAUSE" -> job.setStatus(JobStatus.PAUSED);
            case "STOP" -> job.setStatus(JobStatus.STOPPED);
            default -> MinerLog.warn("Unknown job action received: {}", payload.action());
        }
        JobPersistence.save(job);
    }

    private static void onCreateJob(MinerPayloads.CreateJobPayload payload, ServerPlayNetworking.Context context) {
        ServerPlayerEntity player = context.player();

        int minChunkX = Math.min(payload.minChunkX(), payload.maxChunkX());
        int maxChunkX = Math.max(payload.minChunkX(), payload.maxChunkX());
        int minChunkZ = Math.min(payload.minChunkZ(), payload.maxChunkZ());
        int maxChunkZ = Math.max(payload.minChunkZ(), payload.maxChunkZ());

        BlockPos min = new BlockPos(minChunkX * 16, payload.minY(), minChunkZ * 16);
        BlockPos max = new BlockPos(maxChunkX * 16 + 15, payload.maxY(), maxChunkZ * 16 + 15);
        RegionBounds region = new RegionBounds(min, max);

        int maxChunks = ModConfig.get().maxChunksPerJob;
        if (region.exceedsChunkLimit(maxChunks)) {
            player.sendMessage(net.minecraft.text.Text.literal(
                    "Selected region (" + region.chunkCount() + " chunks) exceeds the " + maxChunks + "-chunk limit."), false);
            return;
        }

        MiningPattern pattern;
        try {
            pattern = MiningPattern.valueOf(payload.pattern());
        } catch (IllegalArgumentException e) {
            pattern = MiningPattern.LAYER_BY_LAYER;
        }

        MiningJob job = new MiningJob(UUID.randomUUID(), player.getUuid(),
                ((net.minecraft.server.world.ServerWorld) player.getWorld()).getRegistryKey().getValue().toString(), region, pattern,
                ModConfig.get().defaultSafety.copy(), player.getBlockPos());
        MiningJobManager.get().setActiveJob(player.getUuid(), job);
        JobPersistence.save(job);
        player.sendMessage(net.minecraft.text.Text.literal("Mining region selected: " + region.chunkCount() + " chunk(s)."), false);
    }

    private static void onRegisterContainer(MinerPayloads.RegisterContainerPayload payload, ServerPlayNetworking.Context context) {
        ServerPlayerEntity player = context.player();
        Optional<MiningJob> jobOpt = MiningJobManager.get().getActiveJob(player.getUuid());
        if (jobOpt.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.translatable("command.chunkdemolisher.no_job"), false);
            return;
        }
        MiningJob job = jobOpt.get();
        BlockPos pos = payload.pos();

        // Defensive server-side check: only register real inventory block entities, and only
        // positions within a reasonable distance of the player (basic anti-cheat/sanity check
        // against a modified client claiming an arbitrary faraway position).
        if (player.getBlockPos().getSquaredDistance(pos) > 64 * 64) {
            return;
        }
        var world = (net.minecraft.server.world.ServerWorld) player.getWorld();
        if (!(world.getBlockEntity(pos) instanceof net.minecraft.inventory.Inventory)) {
            player.sendMessage(net.minecraft.text.Text.literal("That block isn't a valid container."), false);
            return;
        }

        StorageRoom room = job.getStorageManager().getRoomByName(payload.roomName())
                .orElseGet(() -> {
                    StorageRoom r = new StorageRoom(payload.roomName(), job.getDimensionId());
                    job.getStorageManager().registerRoom(r);
                    return r;
                });
        room.addContainer(pos);
        JobPersistence.save(job);
        player.sendMessage(net.minecraft.text.Text.literal("Registered container at " + pos.toShortString()
                + " to room '" + payload.roomName() + "'."), false);
    }

    private static void onRequestRoomList(MinerPayloads.RequestRoomListPayload payload, ServerPlayNetworking.Context context) {
        ServerPlayerEntity player = context.player();
        Optional<MiningJob> jobOpt = MiningJobManager.get().getActiveJob(player.getUuid());
        if (jobOpt.isEmpty()) {
            ServerPlayNetworking.send(player, new MinerPayloads.RoomListDataPayload("", ""));
            return;
        }
        MiningJob job = jobOpt.get();
        String csv = job.getStorageManager().getRooms().stream()
                .map(StorageRoom::getName)
                .reduce((a, b) -> a + "," + b)
                .orElse("");
        String currentToolRoom = job.getToolManager().hasToolRoomConfigured() ? job.getToolManager().getToolRoomName() : "";
        ServerPlayNetworking.send(player, new MinerPayloads.RoomListDataPayload(csv, currentToolRoom));
    }

    private static void onSetToolRoom(MinerPayloads.SetToolRoomPayload payload, ServerPlayNetworking.Context context) {
        ServerPlayerEntity player = context.player();
        Optional<MiningJob> jobOpt = MiningJobManager.get().getActiveJob(player.getUuid());
        if (jobOpt.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.translatable("command.chunkdemolisher.no_job"), false);
            return;
        }
        MiningJob job = jobOpt.get();
        Optional<StorageRoom> room = job.getStorageManager().getRoomByName(payload.roomName());
        if (room.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                    "No storage room named '" + payload.roomName() + "' is registered yet. Register a chest into it first."), false);
            return;
        }
        job.getToolManager().setToolRoomName(payload.roomName());
        JobPersistence.save(job);
        player.sendMessage(net.minecraft.text.Text.literal(
                "'" + payload.roomName() + "' is now the tool room - Chunk-Demolisher will look there for spare pickaxes."), false);
    }

    private static void onRequestRoomPickaxes(MinerPayloads.RequestRoomPickaxesPayload payload, ServerPlayNetworking.Context context) {
        ServerPlayerEntity player = context.player();
        Optional<MiningJob> jobOpt = MiningJobManager.get().getActiveJob(player.getUuid());
        if (jobOpt.isEmpty()) {
            ServerPlayNetworking.send(player, new MinerPayloads.RoomPickaxesDataPayload("", ""));
            return;
        }
        MiningJob job = jobOpt.get();
        var world = (net.minecraft.server.world.ServerWorld) player.getWorld();
        String summary = job.getToolManager().previewPickaxesInToolRoom(world, job.getStorageManager());
        String roomName = job.getToolManager().hasToolRoomConfigured() ? job.getToolManager().getToolRoomName() : "";
        ServerPlayNetworking.send(player, new MinerPayloads.RoomPickaxesDataPayload(roomName, summary));
    }

    private static void onUpdateSafety(MinerPayloads.UpdateSafetyPayload payload, ServerPlayNetworking.Context context) {
        ServerPlayerEntity player = context.player();
        Optional<MiningJob> jobOpt = MiningJobManager.get().getActiveJob(player.getUuid());
        if (jobOpt.isEmpty()) {
            return;
        }
        var safety = jobOpt.get().getSafetySettings();
        String key = payload.key();
        String value = payload.value();
        try {
            switch (key) {
                case "avoidLava" -> safety.avoidLava = Boolean.parseBoolean(value);
                case "avoidWater" -> safety.avoidWater = Boolean.parseBoolean(value);
                case "avoidFire" -> safety.avoidFire = Boolean.parseBoolean(value);
                case "avoidMobs" -> safety.avoidMobs = Boolean.parseBoolean(value);
                case "voidProtection" -> safety.voidProtection = Boolean.parseBoolean(value);
                case "fallDamagePrevention" -> safety.fallDamagePrevention = Boolean.parseBoolean(value);
                case "hungerProtection" -> safety.hungerProtection = Boolean.parseBoolean(value);
                case "lowHealthProtection" -> safety.lowHealthProtection = Boolean.parseBoolean(value);
                case "automaticFoodConsumption" -> safety.automaticFoodConsumption = Boolean.parseBoolean(value);
                case "emergencyTeleportEnabled" -> safety.emergencyTeleportEnabled = Boolean.parseBoolean(value);
                case "toolDurabilityThresholdPercent" -> safety.toolDurabilityThresholdPercent = Integer.parseInt(value);
                case "lowHealthThresholdHalfHearts" -> safety.lowHealthThresholdHalfHearts = Integer.parseInt(value);
                case "lowHungerThreshold" -> safety.lowHungerThreshold = Integer.parseInt(value);
                case "hazardScanRadius" -> safety.hazardScanRadius = Integer.parseInt(value);
                default -> MinerLog.warn("Unknown safety key from client: {}", key);
            }
        } catch (NumberFormatException e) {
            MinerLog.warn("Invalid safety value '{}' for key '{}'", value, key);
        }
        JobPersistence.save(jobOpt.get());
    }
}
