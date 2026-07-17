package com.chunkdemolisher.mod.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.chunkdemolisher.mod.utils.MinerLog;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Global, server-independent mod configuration (defaults, feature flags).
 *
 * <p>Per-player mining jobs live in {@link com.chunkdemolisher.mod.persistence.JobPersistence}
 * instead - this class is only for mod-wide tunables that aren't tied to any
 * one job (default safety template, pathfinding limits, tick budget, etc.)</p>
 */
public final class ModConfig {

    private static final String FILE_NAME = "chunkdemolisher.json";
    private static ModConfig instance;

    /** Default safety template applied to newly created jobs. */
    public SafetySettings defaultSafety = new SafetySettings();

    /** Maximum number of block-break/place operations the mod will perform per server tick,
     *  across all active jobs, to keep TPS impact bounded. */
    public int maxOperationsPerTick = 2;

    /** Maximum pathfinding nodes explored per A* search before giving up (perf guard). */
    public int maxPathfindingNodes = 4096;

    /** Hard chunk cap enforced regardless of what a job's region asks for. */
    public int maxChunksPerJob = 12;

    public static ModConfig get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    private static ModConfig load() {
        Path path = configPath();
        ModConfig config = new ModConfig();
        if (Files.exists(path)) {
            try {
                String text = Files.readString(path, StandardCharsets.UTF_8);
                JsonObject root = JsonParser.parseString(text).getAsJsonObject();
                config.maxOperationsPerTick = root.has("maxOperationsPerTick")
                        ? root.get("maxOperationsPerTick").getAsInt() : config.maxOperationsPerTick;
                config.maxPathfindingNodes = root.has("maxPathfindingNodes")
                        ? root.get("maxPathfindingNodes").getAsInt() : config.maxPathfindingNodes;
                config.maxChunksPerJob = root.has("maxChunksPerJob")
                        ? root.get("maxChunksPerJob").getAsInt() : config.maxChunksPerJob;
                if (root.has("defaultSafety")) {
                    config.defaultSafety = SafetySettings.fromJson(root.getAsJsonObject("defaultSafety"));
                }
            } catch (IOException | RuntimeException e) {
                MinerLog.error("Failed to load chunkdemolisher.json, using defaults: {}", e.getMessage());
            }
        } else {
            config.save();
        }
        return config;
    }

    public void save() {
        JsonObject root = new JsonObject();
        root.addProperty("maxOperationsPerTick", maxOperationsPerTick);
        root.addProperty("maxPathfindingNodes", maxPathfindingNodes);
        root.addProperty("maxChunksPerJob", maxChunksPerJob);
        root.add("defaultSafety", defaultSafety.toJson());

        try {
            Files.createDirectories(configPath().getParent());
            Files.writeString(configPath(),
                    new GsonBuilder().setPrettyPrinting().create().toJson(root),
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            MinerLog.error("Failed to save chunkdemolisher.json: {}", e.getMessage());
        }
    }
}
