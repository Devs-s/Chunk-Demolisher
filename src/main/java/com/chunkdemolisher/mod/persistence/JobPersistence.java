package com.chunkdemolisher.mod.persistence;

import com.chunkdemolisher.mod.config.SafetySettings;
import com.chunkdemolisher.mod.mining.JobStatus;
import com.chunkdemolisher.mod.mining.MiningJob;
import com.chunkdemolisher.mod.mining.MiningJobManager;
import com.chunkdemolisher.mod.mining.MiningPattern;
import com.chunkdemolisher.mod.statistics.StatisticsTracker;
import com.chunkdemolisher.mod.storage.StorageRoom;
import com.chunkdemolisher.mod.utils.MinerLog;
import com.chunkdemolisher.mod.utils.RegionBounds;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.math.BlockPos;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

/**
 * Saves/loads {@link MiningJob}s as NBT files under
 * {@code config/chunkdemolisher/jobs/<playerUUID>/<jobUUID>.dat}, satisfying the
 * "save mining jobs" / "reload mining jobs after restarting Minecraft"
 * requirements. NBT is used (rather than JSON) because it's Minecraft's
 * native binary format and handles {@link BlockPos} and dimension keys
 * without extra glue code, and because the rest of the mod already talks
 * to NBT-backed structures (block entities, item stacks).
 */
public final class JobPersistence {

    private JobPersistence() {
    }

    private static Path jobsDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("chunkdemolisher").resolve("jobs");
    }

    private static Path jobFile(UUID playerId, UUID jobId) {
        return jobsDir().resolve(playerId.toString()).resolve(jobId + ".dat");
    }

    public static void save(MiningJob job) {
        try {
            Path file = jobFile(job.getOwnerId(), job.getJobId());
            Files.createDirectories(file.getParent());
            NbtCompound root = toNbt(job);
            NbtIo.write(root, file);
            MinerLog.info("JobPersistence: saved job {} for player {}", job.getJobId(), job.getOwnerId());
        } catch (IOException e) {
            MinerLog.error("JobPersistence: failed to save job {}: {}", job.getJobId(), e.getMessage());
        }
    }

    /** Loads every saved job for a player back into the {@link MiningJobManager}. Call on player join / server start. */
    public static void loadAllForPlayer(UUID playerId) {
        Path dir = jobsDir().resolve(playerId.toString());
        File dirFile = dir.toFile();
        File[] files = dirFile.listFiles((d, name) -> name.endsWith(".dat"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            try {
                NbtCompound root = NbtIo.read(file.toPath());
                if (root == null) {
                    continue;
                }
                MiningJob job = fromNbt(root);
                MiningJobManager.get().registerSavedJob(playerId, job);
                MinerLog.info("JobPersistence: loaded job {} for player {}", job.getJobId(), playerId);
            } catch (IOException e) {
                MinerLog.error("JobPersistence: failed to load {}: {}", file.getName(), e.getMessage());
            }
        }
    }

    public static void delete(UUID playerId, UUID jobId) {
        try {
            Files.deleteIfExists(jobFile(playerId, jobId));
        } catch (IOException e) {
            MinerLog.error("JobPersistence: failed to delete job file: {}", e.getMessage());
        }
    }

    private static NbtCompound toNbt(MiningJob job) {
        NbtCompound root = new NbtCompound();
        root.putUuid("jobId", job.getJobId());
        root.putUuid("ownerId", job.getOwnerId());
        root.putString("dimension", job.getDimensionId());
        root.putString("pattern", job.getPattern().name());
        root.putString("status", job.getStatus().name());

        NbtCompound regionTag = new NbtCompound();
        regionTag.putInt("minX", job.getRegion().min().getX());
        regionTag.putInt("minY", job.getRegion().min().getY());
        regionTag.putInt("minZ", job.getRegion().min().getZ());
        regionTag.putInt("maxX", job.getRegion().max().getX());
        regionTag.putInt("maxY", job.getRegion().max().getY());
        regionTag.putInt("maxZ", job.getRegion().max().getZ());
        root.put("region", regionTag);

        if (job.getLastCompletedTarget() != null) {
            NbtCompound lastTag = new NbtCompound();
            lastTag.putInt("x", job.getLastCompletedTarget().getX());
            lastTag.putInt("y", job.getLastCompletedTarget().getY());
            lastTag.putInt("z", job.getLastCompletedTarget().getZ());
            root.put("lastCompleted", lastTag);
        }

        NbtCompound originTag = new NbtCompound();
        originTag.putInt("x", job.getOriginPosition().getX());
        originTag.putInt("y", job.getOriginPosition().getY());
        originTag.putInt("z", job.getOriginPosition().getZ());
        root.put("origin", originTag);

        root.put("safety", job.getSafetySettings().toJson().toString().isEmpty()
                ? new NbtCompound() : safetyToNbt(job));

        NbtList storageRoomsTag = new NbtList();
        for (StorageRoom room : job.getStorageManager().getRooms()) {
            storageRoomsTag.add(room.toNbt());
        }
        root.put("storageRooms", storageRoomsTag);

        if (job.getToolManager().hasToolRoomConfigured()) {
            root.putString("toolRoomName", job.getToolManager().getToolRoomName());
        }

        root.put("statistics", job.getStatistics().toNbt());

        return root;
    }

    private static NbtCompound safetyToNbt(MiningJob job) {
        // Round-trip through the existing JSON model rather than duplicating field mapping logic.
        com.google.gson.JsonObject json = job.getSafetySettings().toJson();
        NbtCompound tag = new NbtCompound();
        for (String key : json.keySet()) {
            var el = json.get(key);
            if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean()) {
                tag.putBoolean(key, el.getAsBoolean());
            } else if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                tag.putInt(key, el.getAsInt());
            }
        }
        return tag;
    }

    private static MiningJob fromNbt(NbtCompound root) {
        UUID jobId = root.getUuid("jobId");
        UUID ownerId = root.getUuid("ownerId");
        String dimension = root.getString("dimension");
        MiningPattern pattern = MiningPattern.valueOf(root.getString("pattern"));

        NbtCompound regionTag = root.getCompound("region");
        RegionBounds region = new RegionBounds(
                new BlockPos(regionTag.getInt("minX"), regionTag.getInt("minY"), regionTag.getInt("minZ")),
                new BlockPos(regionTag.getInt("maxX"), regionTag.getInt("maxY"), regionTag.getInt("maxZ")));

        NbtCompound originTag = root.getCompound("origin");
        BlockPos origin = new BlockPos(originTag.getInt("x"), originTag.getInt("y"), originTag.getInt("z"));

        SafetySettings safety = new SafetySettings();
        if (root.contains("safety")) {
            NbtCompound safetyTag = root.getCompound("safety");
            com.google.gson.JsonObject json = new com.google.gson.JsonObject();
            for (String key : safetyTag.getKeys()) {
                if (safetyTag.contains(key, 1)) {
                    json.addProperty(key, safetyTag.getBoolean(key));
                } else if (safetyTag.contains(key, 3)) {
                    json.addProperty(key, safetyTag.getInt(key));
                }
            }
            safety = SafetySettings.fromJson(json);
        }

        MiningJob job = new MiningJob(jobId, ownerId, dimension, region, pattern, safety, origin);

        if (root.contains("lastCompleted")) {
            NbtCompound lastTag = root.getCompound("lastCompleted");
            job.markCompleted(new BlockPos(lastTag.getInt("x"), lastTag.getInt("y"), lastTag.getInt("z")));
        }

        job.setStatus(JobStatus.valueOf(root.getString("status")));

        NbtList storageRoomsTag = root.getList("storageRooms", 10);
        if (storageRoomsTag != null) {
            for (int i = 0; i < storageRoomsTag.size(); i++) {
                job.getStorageManager().registerRoom(StorageRoom.fromNbt(storageRoomsTag.getCompound(i)));
            }
        }

        if (root.contains("toolRoomName")) {
            String toolRoomName = root.getString("toolRoomName");
            if (toolRoomName != null && !toolRoomName.isEmpty()) {
                job.getToolManager().setToolRoomName(toolRoomName);
            }
        }

        if (root.contains("statistics")) {
            StatisticsTracker loadedStats = StatisticsTracker.fromNbt(root.getCompound("statistics"));
            copyStats(loadedStats, job.getStatistics());
        }

        return job;
    }

    private static void copyStats(StatisticsTracker from, StatisticsTracker to) {
        to.lifetime().blocksMined = from.lifetime().blocksMined;
        to.lifetime().oresMined = from.lifetime().oresMined;
        to.lifetime().ticksSpentMining = from.lifetime().ticksSpentMining;
        to.lifetime().tripsCompleted = from.lifetime().tripsCompleted;
        to.lifetime().pickaxesConsumed = from.lifetime().pickaxesConsumed;
        to.lifetime().distanceTraveledBlocks = from.lifetime().distanceTraveledBlocks;
        to.lifetime().safetyEventsTriggered = from.lifetime().safetyEventsTriggered;
        to.lifetime().deathsPrevented = from.lifetime().deathsPrevented;

        to.session().blocksMined = from.session().blocksMined;
        to.session().oresMined = from.session().oresMined;
        to.session().ticksSpentMining = from.session().ticksSpentMining;
        to.session().tripsCompleted = from.session().tripsCompleted;
        to.session().pickaxesConsumed = from.session().pickaxesConsumed;
        to.session().distanceTraveledBlocks = from.session().distanceTraveledBlocks;
        to.session().safetyEventsTriggered = from.session().safetyEventsTriggered;
        to.session().deathsPrevented = from.session().deathsPrevented;
    }
}
