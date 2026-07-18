package com.chunkdemolisher.mod.storage;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * A player-registered "storage room": a named collection of container
 * positions (chests, barrels, shulker boxes) that the AI is allowed to
 * deposit mined items into. Registered via the Storage Configuration GUI
 * screen or {@code /miner storage}.
 */
public class StorageRoom {

    private String name;
    private final List<BlockPos> containerPositions = new ArrayList<>();
    private String dimensionId;

    public StorageRoom(String name, String dimensionId) {
        this.name = name;
        this.dimensionId = dimensionId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDimensionId() {
        return dimensionId;
    }

    public List<BlockPos> getContainerPositions() {
        return containerPositions;
    }

    public void addContainer(BlockPos pos) {
        if (!containerPositions.contains(pos)) {
            containerPositions.add(pos);
        }
    }

    public void removeContainer(BlockPos pos) {
        containerPositions.remove(pos);
    }

    public NbtCompound toNbt() {
        NbtCompound tag = new NbtCompound();
        tag.putString("name", name);
        tag.putString("dimension", dimensionId);
        NbtList list = new NbtList();
        for (BlockPos pos : containerPositions) {
            NbtCompound posTag = new NbtCompound();
            posTag.putInt("x", pos.getX());
            posTag.putInt("y", pos.getY());
            posTag.putInt("z", pos.getZ());
            list.add(posTag);
        }
        tag.put("containers", list);
        return tag;
    }

    public static StorageRoom fromNbt(NbtCompound tag) {
        StorageRoom room = new StorageRoom(
                tag.getString("name"),
                tag.getString("dimension"));
        NbtList list = tag.getList("containers", 10);
        if (list != null) {
            for (int i = 0; i < list.size(); i++) {
                NbtCompound posTag = list.getCompound(i);
                room.addContainer(new BlockPos(
                        posTag.getInt("x"),
                        posTag.getInt("y"),
                        posTag.getInt("z")));
            }
        }
        return room;
    }
}
