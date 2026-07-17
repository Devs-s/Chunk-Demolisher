package com.chunkdemolisher.mod.statistics;

import net.minecraft.nbt.NbtCompound;

/**
 * A mutable bag of counters. Used both as the "current session" stats
 * (reset when a job starts fresh) and, separately, as the "lifetime"
 * accumulator that only ever grows. Kept as one class so
 * {@link StatisticsTracker} can treat both the same way.
 */
public class SessionStats {

    public long blocksMined;
    public long oresMined;
    public long ticksSpentMining;
    public long tripsCompleted;
    public long pickaxesConsumed;
    public double distanceTraveledBlocks;
    public long safetyEventsTriggered;
    public long deathsPrevented;

    public void reset() {
        blocksMined = 0;
        oresMined = 0;
        ticksSpentMining = 0;
        tripsCompleted = 0;
        pickaxesConsumed = 0;
        distanceTraveledBlocks = 0;
        safetyEventsTriggered = 0;
        deathsPrevented = 0;
    }

    public NbtCompound toNbt() {
        NbtCompound tag = new NbtCompound();
        tag.putLong("blocksMined", blocksMined);
        tag.putLong("oresMined", oresMined);
        tag.putLong("ticksSpentMining", ticksSpentMining);
        tag.putLong("tripsCompleted", tripsCompleted);
        tag.putLong("pickaxesConsumed", pickaxesConsumed);
        tag.putDouble("distanceTraveledBlocks", distanceTraveledBlocks);
        tag.putLong("safetyEventsTriggered", safetyEventsTriggered);
        tag.putLong("deathsPrevented", deathsPrevented);
        return tag;
    }

    public static SessionStats fromNbt(NbtCompound tag) {
        SessionStats s = new SessionStats();
        s.blocksMined = tag.getLong("blocksMined").orElse(0L);
        s.oresMined = tag.getLong("oresMined").orElse(0L);
        s.ticksSpentMining = tag.getLong("ticksSpentMining").orElse(0L);
        s.tripsCompleted = tag.getLong("tripsCompleted").orElse(0L);
        s.pickaxesConsumed = tag.getLong("pickaxesConsumed").orElse(0L);
        s.distanceTraveledBlocks = tag.getDouble("distanceTraveledBlocks").orElse(0.0);
        s.safetyEventsTriggered = tag.getLong("safetyEventsTriggered").orElse(0L);
        s.deathsPrevented = tag.getLong("deathsPrevented").orElse(0L);
        return s;
    }
}
