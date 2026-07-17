package com.chunkdemolisher.mod.storage;

import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;

/**
 * Deposits items into an {@link Inventory} as efficiently as possible:
 * first topping up existing partial stacks of the same item, then filling
 * empty slots. This minimizes fragmentation so storage rooms fill to their
 * true capacity instead of wasting slots on half-stacks.
 */
public final class ItemSorter {

    private ItemSorter() {
    }

    /**
     * Attempts to deposit as much of {@code stack} as possible into
     * {@code inventory}. Mutates {@code stack} to reflect what's left over
     * (empty if everything was deposited).
     *
     * @return true if the entire stack was deposited.
     */
    public static boolean deposit(Inventory inventory, ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }

        // Pass 1: top up existing matching, non-full stacks.
        for (int slot = 0; slot < inventory.size() && !stack.isEmpty(); slot++) {
            ItemStack existing = inventory.getStack(slot);
            if (!existing.isEmpty() && ItemStack.areItemsAndComponentsEqual(existing, stack)
                    && existing.getCount() < existing.getMaxCount()) {
                int space = existing.getMaxCount() - existing.getCount();
                int move = Math.min(space, stack.getCount());
                existing.increment(move);
                stack.decrement(move);
                inventory.setStack(slot, existing);
            }
        }

        // Pass 2: fill empty slots.
        for (int slot = 0; slot < inventory.size() && !stack.isEmpty(); slot++) {
            if (inventory.getStack(slot).isEmpty()) {
                int move = Math.min(stack.getMaxCount(), stack.getCount());
                ItemStack toPlace = stack.copyWithCount(move);
                inventory.setStack(slot, toPlace);
                stack.decrement(move);
            }
        }

        inventory.markDirty();
        return stack.isEmpty();
    }

    /** Remaining free capacity in this inventory, counted in "item units" (empty slot = one full stack's worth). */
    public static long remainingCapacity(Inventory inventory) {
        long capacity = 0;
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack existing = inventory.getStack(slot);
            if (existing.isEmpty()) {
                capacity += 64;
            } else {
                capacity += Math.max(0, existing.getMaxCount() - existing.getCount());
            }
        }
        return capacity;
    }
}
