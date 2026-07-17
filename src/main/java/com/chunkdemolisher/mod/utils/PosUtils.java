package com.chunkdemolisher.mod.utils;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

/** Static helpers for block-position math shared across subsystems. */
public final class PosUtils {

    private PosUtils() {
    }

    /** The 6 orthogonal neighbors of a position, in a stable order. */
    public static List<BlockPos> orthogonalNeighbors(BlockPos pos) {
        List<BlockPos> neighbors = new ArrayList<>(6);
        for (Direction dir : Direction.values()) {
            neighbors.add(pos.offset(dir));
        }
        return neighbors;
    }

    public static double manhattanDistance(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX())
                + Math.abs(a.getY() - b.getY())
                + Math.abs(a.getZ() - b.getZ());
    }

    public static double euclideanDistance(BlockPos a, BlockPos b) {
        return Math.sqrt(a.getSquaredDistance(b));
    }

    public static ChunkPos chunkOf(BlockPos pos) {
        return new ChunkPos(pos);
    }

    /** True if pos sits on the boundary of its chunk (used for border-safety checks). */
    public static boolean isOnChunkBorder(BlockPos pos) {
        int localX = pos.getX() & 15;
        int localZ = pos.getZ() & 15;
        return localX == 0 || localX == 15 || localZ == 0 || localZ == 15;
    }

    public static String toCompactString(BlockPos pos) {
        return pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }
}
