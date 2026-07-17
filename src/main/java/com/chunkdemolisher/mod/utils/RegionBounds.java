package com.chunkdemolisher.mod.utils;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

/**
 * An axis-aligned block region used to describe a mining job's target
 * volume. Always normalized so {@code min} is component-wise less than or
 * equal to {@code max}.
 *
 * @param min minimum corner (inclusive)
 * @param max maximum corner (inclusive)
 */
public record RegionBounds(BlockPos min, BlockPos max) {

    /** Hard ceiling requested by the design spec: 12 chunks per job by default. */
    public static final int DEFAULT_MAX_CHUNKS = 12;

    /**
     * Internal safety ceiling. The mining AI itself is capped at
     * {@link #DEFAULT_MAX_CHUNKS} by default, but the data model supports
     * larger regions so a future "pro" mode or admin override can raise the
     * limit without touching the persistence format.
     */
    public static final int HARD_MAX_CHUNKS = 64;

    public RegionBounds {
        // Normalize on construction so every consumer can assume min <= max.
        BlockPos normMin = new BlockPos(
                Math.min(min.getX(), max.getX()),
                Math.min(min.getY(), max.getY()),
                Math.min(min.getZ(), max.getZ()));
        BlockPos normMax = new BlockPos(
                Math.max(min.getX(), max.getX()),
                Math.max(min.getY(), max.getY()),
                Math.max(min.getZ(), max.getZ()));
        min = normMin;
        max = normMax;
    }

    public long blockVolume() {
        long dx = (long) (max.getX() - min.getX() + 1);
        long dy = (long) (max.getY() - min.getY() + 1);
        long dz = (long) (max.getZ() - min.getZ() + 1);
        return dx * dy * dz;
    }

    /** Number of 16x16 chunk columns this region touches. */
    public int chunkCount() {
        int minChunkX = min.getX() >> 4;
        int maxChunkX = max.getX() >> 4;
        int minChunkZ = min.getZ() >> 4;
        int maxChunkZ = max.getZ() >> 4;
        return (maxChunkX - minChunkX + 1) * (maxChunkZ - minChunkZ + 1);
    }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    public boolean touchesChunk(ChunkPos chunkPos) {
        int minChunkX = min.getX() >> 4;
        int maxChunkX = max.getX() >> 4;
        int minChunkZ = min.getZ() >> 4;
        int maxChunkZ = max.getZ() >> 4;
        return chunkPos.x >= minChunkX && chunkPos.x <= maxChunkX
                && chunkPos.z >= minChunkZ && chunkPos.z <= maxChunkZ;
    }

    public boolean exceedsChunkLimit(int limit) {
        return chunkCount() > limit;
    }
}
