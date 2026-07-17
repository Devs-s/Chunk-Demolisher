package com.chunkdemolisher.mod.pathfinding;

import com.chunkdemolisher.mod.config.SafetySettings;
import com.chunkdemolisher.mod.safety.HazardScanner;
import com.chunkdemolisher.mod.utils.MinerLog;
import com.chunkdemolisher.mod.utils.PosUtils;
import net.minecraft.fluid.Fluids;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * A* pathfinder used for AI navigation between the current mining front,
 * storage rooms, and tool rooms.
 *
 * <p>This is deliberately not a full replacement for Minecraft's own
 * entity navigation - it operates purely on solid/air/hazard block data to
 * plan a walkable-or-diggable route, and the AI executes the resulting
 * waypoint list using normal entity movement each tick. Node exploration
 * is capped by {@code maxNodes} (see {@link com.chunkdemolisher.mod.config.ModConfig#maxPathfindingNodes})
 * so a pathologically large or maze-like region can't stall the server
 * tick loop searching forever - if the cap is hit, the search fails
 * gracefully and the caller (the AI) falls back to safe local recovery
 * behavior instead of hanging.</p>
 */
public class AStarPathfinder {

    private final PathCache cache;
    private final HazardScanner hazardScanner;
    private final int maxNodes;

    public AStarPathfinder(PathCache cache, SafetySettings safetySettings, int maxNodes) {
        this.cache = cache;
        this.hazardScanner = new HazardScanner(safetySettings);
        this.maxNodes = maxNodes;
    }

    /**
     * Finds a path from {@code start} to {@code goal}. Returns an empty
     * list if start==goal, or {@code null} if no safe path could be found
     * within the node budget (caller should treat this as "pathfinding
     * failure" per the Recovery Systems requirement, not as a crash).
     */
    public List<BlockPos> findPath(ServerWorld world, BlockPos start, BlockPos goal) {
        List<BlockPos> cached = cache.get(start, goal);
        if (cached != null && isPathStillValid(world, cached)) {
            return cached;
        }

        Map<BlockPos, PathNode> allNodes = new HashMap<>();
        PriorityQueue<PathNode> open = new PriorityQueue<>();
        Set<BlockPos> closed = new HashSet<>();

        PathNode startNode = new PathNode(start);
        startNode.gCost = 0;
        startNode.hCost = PosUtils.euclideanDistance(start, goal);
        open.add(startNode);
        allNodes.put(start, startNode);

        int explored = 0;
        while (!open.isEmpty()) {
            if (explored++ > maxNodes) {
                MinerLog.warn("AStarPathfinder: node budget ({}) exceeded searching {} -> {}, giving up", maxNodes, start, goal);
                return null;
            }

            PathNode current = open.poll();
            if (current.pos.equals(goal)) {
                List<BlockPos> path = reconstruct(current);
                cache.put(start, goal, path);
                return path;
            }
            closed.add(current.pos);

            for (BlockPos neighborPos : PosUtils.orthogonalNeighbors(current.pos)) {
                if (closed.contains(neighborPos)) {
                    continue;
                }
                if (!isTraversable(world, neighborPos)) {
                    continue;
                }

                double moveCost = movementCost(world, current.pos, neighborPos);
                double tentativeG = current.gCost + moveCost;

                PathNode neighborNode = allNodes.computeIfAbsent(neighborPos, PathNode::new);
                if (tentativeG < neighborNode.gCost || neighborNode.parent == null) {
                    neighborNode.parent = current;
                    neighborNode.gCost = tentativeG;
                    neighborNode.hCost = PosUtils.euclideanDistance(neighborPos, goal);
                    open.remove(neighborNode); // Re-insert to refresh priority queue ordering.
                    open.add(neighborNode);
                }
            }
        }

        MinerLog.warn("AStarPathfinder: exhausted search space, no path found {} -> {}", start, goal);
        return null;
    }

    private boolean isTraversable(ServerWorld world, BlockPos pos) {
        var state = world.getBlockState(pos);
        var fluidState = state.getFluidState();
        if (fluidState.getFluid() == Fluids.LAVA || fluidState.getFluid() == Fluids.FLOWING_LAVA) {
            return false;
        }
        // Air, or anything the AI is willing to break through, counts as traversable for planning
        // purposes; the mining engine itself decides whether to actually break non-air blocks
        // encountered along the route (see MiningEngine).
        return true;
    }

    private double movementCost(ServerWorld world, BlockPos from, BlockPos to) {
        double base = 1.0;
        if (!world.getBlockState(to).isAir()) {
            base += 2.0; // Digging through solid blocks costs more than walking through air.
        }
        if (to.getY() > from.getY()) {
            base += 0.5; // Slight preference against climbing when a level route exists.
        }
        return base;
    }

    private List<BlockPos> reconstruct(PathNode goalNode) {
        List<BlockPos> path = new ArrayList<>();
        PathNode current = goalNode;
        while (current != null) {
            path.add(current.pos);
            current = current.parent;
        }
        Collections.reverse(path);
        return path;
    }

    /** Cheap re-validation: make sure the first couple of steps of a cached path haven't turned into lava since it was computed. */
    private boolean isPathStillValid(ServerWorld world, List<BlockPos> path) {
        int checkCount = Math.min(3, path.size());
        for (int i = 0; i < checkCount; i++) {
            if (!isTraversable(world, path.get(i))) {
                return false;
            }
        }
        return true;
    }

    public void onHazardDetectedNear(BlockPos pos) {
        cache.invalidateNear(pos, 4);
    }
}
