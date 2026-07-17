package com.chunkdemolisher.mod.pathfinding;

import net.minecraft.util.math.BlockPos;

/** A single node in the A* open/closed sets. */
public class PathNode implements Comparable<PathNode> {

    public final BlockPos pos;
    public PathNode parent;
    public double gCost; // Cost from start to this node.
    public double hCost; // Heuristic estimate from this node to goal.

    public PathNode(BlockPos pos) {
        this.pos = pos;
    }

    public double fCost() {
        return gCost + hCost;
    }

    @Override
    public int compareTo(PathNode other) {
        return Double.compare(this.fCost(), other.fCost());
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof PathNode other && other.pos.equals(this.pos);
    }

    @Override
    public int hashCode() {
        return pos.hashCode();
    }
}
