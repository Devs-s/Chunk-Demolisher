package com.chunkdemolisher.mod.safety;

import com.chunkdemolisher.mod.config.SafetySettings;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.fluid.Fluids;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * Dedicated hazard-detection subsystem, run before every block break.
 *
 * <p>The design intentionally scans in three passes with increasing cost:
 * <ol>
 *   <li>Immediate neighbors (cheap, always run)</li>
 *   <li>"Behind wall" simulation - peeks one block past solid neighbors to
 *       catch lava/fire that isn't exposed yet but would become exposed by
 *       this exact break (this is the "detect lava hidden behind blocks"
 *       requirement)</li>
 *   <li>Vertical column scan above/below out to {@code hazardScanRadius},
 *       since falling into lava/void or having lava fall on you are the two
 *       most lethal outcomes and deserve a longer look distance than
 *       horizontal neighbors.</li>
 * </ol>
 * Each pass can short-circuit the rest once an unsafe verdict is reached,
 * keeping the common (safe) case cheap.</p>
 */
public class HazardScanner {

    private final SafetySettings settings;

    public HazardScanner(SafetySettings settings) {
        this.settings = settings;
    }

    public HazardScanResult scan(ServerWorld world, BlockPos target) {
        List<HazardScanResult.Hazard> hazards = new ArrayList<>();
        boolean retreat = false;

        if (settings.avoidLava) {
            scanForLavaImmediate(world, target, hazards);
            scanForHiddenLava(world, target, hazards);
            if (scanForVerticalLava(world, target, hazards)) {
                retreat = true;
            }
        }

        if (settings.avoidFire) {
            scanForFire(world, target, hazards);
        }

        if (settings.voidProtection && target.getY() <= world.getBottomY() + 1) {
            hazards.add(new HazardScanResult.Hazard(HazardScanResult.HazardType.VOID_FALL, target));
            retreat = true;
        }

        if (settings.avoidMobs) {
            scanForHostileMobs(world, target, hazards);
        }

        scanForSuffocationRisk(world, target, hazards);

        if (hazards.isEmpty()) {
            return HazardScanResult.safeResult();
        }
        return HazardScanResult.unsafe(hazards, retreat);
    }

    private void scanForLavaImmediate(ServerWorld world, BlockPos target, List<HazardScanResult.Hazard> hazards) {
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = target.offset(dir);
            if (isLava(world, neighbor)) {
                hazards.add(new HazardScanResult.Hazard(HazardScanResult.HazardType.LAVA_EXPOSED, neighbor));
            }
        }
    }

    /**
     * Simulates the effect of breaking {@code target}: for each solid
     * neighbor that would remain after the break, peek one more block past
     * it. If that second-layer block is lava, breaking {@code target} could
     * expose it next (or a subsequent break could), so we flag it now
     * rather than waiting to discover it the hard way.
     */
    private void scanForHiddenLava(ServerWorld world, BlockPos target, List<HazardScanResult.Hazard> hazards) {
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = target.offset(dir);
            BlockPos behindNeighbor = neighbor.offset(dir);
            if (!isLava(world, neighbor) && isLava(world, behindNeighbor)) {
                hazards.add(new HazardScanResult.Hazard(HazardScanResult.HazardType.LAVA_HIDDEN, behindNeighbor));
            }
        }
    }

    /**
     * Looks straight up and straight down from the target out to the
     * configured scan radius. Lava above target is dangerous the moment
     * the block being mined is removed (it can pour down onto the AI);
     * lava below is dangerous if the AI is about to descend into the
     * column (e.g. layer-by-layer pattern moving down a level).
     *
     * @return true if a retreat (not just a skip) is warranted.
     */
    private boolean scanForVerticalLava(ServerWorld world, BlockPos target, List<HazardScanResult.Hazard> hazards) {
        boolean retreat = false;
        for (int i = 1; i <= settings.hazardScanRadius; i++) {
            BlockPos above = target.up(i);
            if (isLava(world, above)) {
                hazards.add(new HazardScanResult.Hazard(HazardScanResult.HazardType.LAVA_ABOVE, above));
                retreat = true;
                break;
            }
        }
        for (int i = 1; i <= settings.hazardScanRadius; i++) {
            BlockPos below = target.down(i);
            if (isLava(world, below)) {
                hazards.add(new HazardScanResult.Hazard(HazardScanResult.HazardType.LAVA_BELOW, below));
                break;
            }
        }
        return retreat;
    }

    private void scanForFire(ServerWorld world, BlockPos target, List<HazardScanResult.Hazard> hazards) {
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = target.offset(dir);
            if (world.getBlockState(neighbor).isOf(Blocks.FIRE)
                    || world.getBlockState(neighbor).isOf(Blocks.SOUL_FIRE)) {
                hazards.add(new HazardScanResult.Hazard(HazardScanResult.HazardType.FIRE, neighbor));
            }
        }
    }

    private void scanForHostileMobs(ServerWorld world, BlockPos target, List<HazardScanResult.Hazard> hazards) {
        Box searchBox = new Box(target).expand(settings.hazardScanRadius);
        List<HostileEntity> mobs = world.getEntitiesByClass(HostileEntity.class, searchBox, e -> true);
        for (HostileEntity mob : mobs) {
            hazards.add(new HazardScanResult.Hazard(HazardScanResult.HazardType.HOSTILE_MOB, mob.getBlockPos()));
        }
    }

    private void scanForSuffocationRisk(ServerWorld world, BlockPos target, List<HazardScanResult.Hazard> hazards) {
        // Gravel/sand/concrete-powder directly above an about-to-be-mined block can collapse
        // and suffocate the AI if it doesn't retreat in time; flag it so the AI backs off first.
        var above = world.getBlockState(target.up());
        if (above.getBlock().getDefaultState().isIn(net.minecraft.registry.tag.BlockTags.SAND)) {
            hazards.add(new HazardScanResult.Hazard(HazardScanResult.HazardType.SUFFOCATION_RISK, target.up()));
        }
    }

    private boolean isLava(ServerWorld world, BlockPos pos) {
        var state = world.getBlockState(pos);
        return state.getFluidState().getFluid() == Fluids.LAVA || state.getFluidState().getFluid() == Fluids.FLOWING_LAVA;
    }
}
