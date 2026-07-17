package com.chunkdemolisher.mod.nether;

import net.minecraft.block.Blocks;
import net.minecraft.fluid.Fluids;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * Additional hazard checks specific to the Nether dimension, layered on
 * top of (not replacing) {@link com.chunkdemolisher.mod.safety.HazardScanner}.
 *
 * <p>The Nether needs extra logic because:
 * <ul>
 *   <li>Lava is far more common and often forms large "oceans" rather than
 *       small pools, so a single-block hidden-lava check isn't always
 *       enough - we also check for large contiguous lava surfaces.</li>
 *   <li>There is no sky/void below Y=0 the way the Overworld has a void
 *       floor; instead the danger is bedrock ceilings, narrow obsidian/
 *       basalt tunnels, and Nether fortresses full of blazes.</li>
 *   <li>Soul sand and magma blocks affect movement and damage in ways the
 *       Overworld hazard scanner doesn't need to know about.</li>
 * </ul></p>
 */
public class NetherHazardDetector {

    /** How far to look when checking whether a lava surface is "ocean-sized" rather than a small pool. */
    private static final int OCEAN_CHECK_RADIUS = 4;

    public boolean isNether(ServerWorld world) {
        return world.getRegistryKey() == World.NETHER;
    }

    /** True if the given position sits at the edge of what looks like a large lava sea rather than an isolated pocket. */
    public boolean isNearLavaOcean(ServerWorld world, BlockPos pos) {
        int lavaNeighborCount = 0;
        for (int dx = -OCEAN_CHECK_RADIUS; dx <= OCEAN_CHECK_RADIUS; dx++) {
            for (int dz = -OCEAN_CHECK_RADIUS; dz <= OCEAN_CHECK_RADIUS; dz++) {
                BlockPos check = pos.add(dx, 0, dz);
                if (world.getFluidState(check).getFluid() == Fluids.LAVA) {
                    lavaNeighborCount++;
                }
                if (lavaNeighborCount > 12) {
                    return true; // Enough contiguous lava blocks nearby to treat as an "ocean", not a pocket.
                }
            }
        }
        return false;
    }

    public boolean isMagmaBlock(ServerWorld world, BlockPos pos) {
        return world.getBlockState(pos).isOf(Blocks.MAGMA_BLOCK);
    }

    public boolean isSoulSand(ServerWorld world, BlockPos pos) {
        return world.getBlockState(pos).isOf(Blocks.SOUL_SAND) || world.getBlockState(pos).isOf(Blocks.SOUL_SOIL);
    }

    /** Basalt deltas are recognizable by a dense mix of basalt/blackstone and (usually) surrounding lava - flag for extra caution rather than trying to fully model the biome. */
    public boolean looksLikeBasaltDelta(ServerWorld world, BlockPos pos) {
        int basaltLike = 0;
        for (Direction dir : Direction.values()) {
            var state = world.getBlockState(pos.offset(dir));
            if (state.isOf(Blocks.BASALT) || state.isOf(Blocks.BLACKSTONE) || state.isOf(Blocks.SMOOTH_BASALT)) {
                basaltLike++;
            }
        }
        return basaltLike >= 3;
    }

    /** Nether fortress bricks/structural blocks - used to trigger "narrow tunnel, watch for blazes" caution mode. */
    public boolean looksLikeFortress(ServerWorld world, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            var state = world.getBlockState(pos.offset(dir));
            if (state.isOf(Blocks.NETHER_BRICKS) || state.isOf(Blocks.NETHER_BRICK_FENCE)
                    || state.isOf(Blocks.NETHER_BRICK_STAIRS) || state.isOf(Blocks.CHISELED_NETHER_BRICKS)) {
                return true;
            }
        }
        return false;
    }

    /**
     * A tunnel is "narrow" if fewer than 2 of the 4 horizontal neighbors at
     * head height are open air - narrow tunnels get a reduced hazard scan
     * radius requirement relaxed on the sides but a stricter check ahead,
     * since there's less room to dodge a lava breach sideways.
     */
    public boolean isNarrowTunnel(ServerWorld world, BlockPos pos) {
        int openSides = 0;
        for (Direction dir : Direction.Type.HORIZONTAL) {
            if (world.getBlockState(pos.offset(dir)).isAir()) {
                openSides++;
            }
        }
        return openSides < 2;
    }
}
