package com.chunkdemolisher.mod.statistics;

import net.minecraft.nbt.NbtCompound;

/**
 * Combines a per-session {@link SessionStats} (reset each time a fresh job
 * starts) with a lifetime {@link SessionStats} that accumulates forever,
 * as required by the Statistics GUI screen.
 */
public class StatisticsTracker {

    private final SessionStats session = new SessionStats();
    private final SessionStats lifetime = new SessionStats();

    public SessionStats session() {
        return session;
    }

    public SessionStats lifetime() {
        return lifetime;
    }

    public void recordBlockMined(boolean wasOre) {
        session.blocksMined++;
        lifetime.blocksMined++;
        if (wasOre) {
            session.oresMined++;
            lifetime.oresMined++;
        }
    }

    public void recordTick() {
        session.ticksSpentMining++;
        lifetime.ticksSpentMining++;
    }

    public void recordTrip() {
        session.tripsCompleted++;
        lifetime.tripsCompleted++;
    }

    public void recordPickaxeConsumed() {
        session.pickaxesConsumed++;
        lifetime.pickaxesConsumed++;
    }

    public void recordDistance(double blocks) {
        session.distanceTraveledBlocks += blocks;
        lifetime.distanceTraveledBlocks += blocks;
    }

    public void recordSafetyEvent() {
        session.safetyEventsTriggered++;
        lifetime.safetyEventsTriggered++;
    }

    public void recordDeathPrevented() {
        session.deathsPrevented++;
        lifetime.deathsPrevented++;
    }

    public void startNewSession() {
        session.reset();
    }

    public NbtCompound toNbt() {
        NbtCompound tag = new NbtCompound();
        tag.put("session", session.toNbt());
        tag.put("lifetime", lifetime.toNbt());
        return tag;
    }

    public static StatisticsTracker fromNbt(NbtCompound tag) {
        StatisticsTracker tracker = new StatisticsTracker();
        if (tag.contains("session")) {
            SessionStats s = SessionStats.fromNbt(tag.getCompoundOrEmpty("session"));
            copyInto(tracker.session, s);
        }
        if (tag.contains("lifetime")) {
            SessionStats l = SessionStats.fromNbt(tag.getCompoundOrEmpty("lifetime"));
            copyInto(tracker.lifetime, l);
        }
        return tracker;
    }

    private static void copyInto(SessionStats target, SessionStats source) {
        target.blocksMined = source.blocksMined;
        target.oresMined = source.oresMined;
        target.ticksSpentMining = source.ticksSpentMining;
        target.tripsCompleted = source.tripsCompleted;
        target.pickaxesConsumed = source.pickaxesConsumed;
        target.distanceTraveledBlocks = source.distanceTraveledBlocks;
        target.safetyEventsTriggered = source.safetyEventsTriggered;
        target.deathsPrevented = source.deathsPrevented;
    }
}
