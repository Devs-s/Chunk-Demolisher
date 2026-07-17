package com.chunkdemolisher.mod.storage;

import com.chunkdemolisher.mod.utils.MinerLog;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Owns the set of {@link StorageRoom}s registered for a mining job and
 * handles depositing mined items into them.
 *
 * <p>Supports single/double chests, barrels, and shulker boxes because all
 * of them implement vanilla {@link Inventory} - we don't need
 * container-type-specific logic, just a valid {@link BlockEntity} that is
 * also an {@link Inventory} at the registered position.</p>
 */
public class StorageManager {

    private final List<StorageRoom> rooms = new ArrayList<>();

    public List<StorageRoom> getRooms() {
        return rooms;
    }

    public void registerRoom(StorageRoom room) {
        rooms.add(room);
    }

    public Optional<StorageRoom> getRoomByName(String name) {
        return rooms.stream().filter(r -> r.getName().equalsIgnoreCase(name)).findFirst();
    }

    /**
     * Attempts to deposit the given items across all registered rooms.
     * Returns any items that could not be placed anywhere (all storage
     * full or inaccessible) so callers can decide what to do (hold the
     * items, trigger a safety pause, notify the player, etc.)
     */
    public List<ItemStack> depositAll(ServerWorld world, List<ItemStack> items) {
        List<ItemStack> leftover = new ArrayList<>();
        for (ItemStack stack : items) {
            ItemStack remaining = stack.copy();
            for (StorageRoom room : rooms) {
                if (remaining.isEmpty()) {
                    break;
                }
                for (BlockPos pos : room.getContainerPositions()) {
                    if (remaining.isEmpty()) {
                        break;
                    }
                    Optional<Inventory> inventory = resolveInventory(world, pos);
                    if (inventory.isPresent()) {
                        ItemSorter.deposit(inventory.get(), remaining);
                    }
                }
            }
            if (!remaining.isEmpty()) {
                leftover.add(remaining);
            }
        }
        return leftover;
    }

    /** Total remaining capacity across every container in every registered room, for GUI display. */
    public long totalRemainingCapacity(ServerWorld world) {
        long total = 0;
        for (StorageRoom room : rooms) {
            for (BlockPos pos : room.getContainerPositions()) {
                Optional<Inventory> inv = resolveInventory(world, pos);
                if (inv.isPresent()) {
                    total += ItemSorter.remainingCapacity(inv.get());
                }
            }
        }
        return total;
    }

    /** Verifies every registered container position still resolves to a valid inventory (a "test storage path" check). */
    public List<BlockPos> validateAll(ServerWorld world) {
        List<BlockPos> broken = new ArrayList<>();
        for (StorageRoom room : rooms) {
            for (BlockPos pos : room.getContainerPositions()) {
                if (resolveInventory(world, pos).isEmpty()) {
                    broken.add(pos);
                }
            }
        }
        if (!broken.isEmpty()) {
            MinerLog.warn("StorageManager: {} registered container(s) no longer resolve to a valid inventory", broken.size());
        }
        return broken;
    }

    public boolean hasAnyCapacity(ServerWorld world) {
        return totalRemainingCapacity(world) > 0;
    }

    private Optional<Inventory> resolveInventory(ServerWorld world, BlockPos pos) {
        if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
            return Optional.empty();
        }
        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof Inventory inventory) {
            return Optional.of(inventory);
        }
        return Optional.empty();
    }
}
