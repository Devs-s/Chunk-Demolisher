package com.chunkdemolisher.mod.tools;

import com.chunkdemolisher.mod.storage.StorageManager;
import com.chunkdemolisher.mod.storage.StorageRoom;
import com.chunkdemolisher.mod.utils.MinerLog;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Optional;

/**
 * Tracks the mining job's currently equipped pickaxe and swaps it out
 * automatically once it breaks or crosses the configured durability
 * threshold.
 *
 * <p>Unlike the mod's earlier design, there is no separate "tool room"
 * concept with its own registered containers. Instead, the player simply
 * designates one of their already-registered {@link StorageRoom}s (the
 * same chest/barrel/shulker rooms used for deposited items) as the room
 * the AI should also look in for spare pickaxes - see
 * {@link #setToolRoomName(String)}. This means a player can keep pickaxes
 * sitting in the same chest room their ores get dropped off in, or point
 * the AI at a dedicated chest elsewhere, without the mod needing a second
 * parallel container-registration system.</p>
 */
public class ToolManager {

    private ItemStack currentTool = ItemStack.EMPTY;

    /** Name of the storage room (see {@link StorageManager}) the AI should search for pickaxes. Null until the player picks one. */
    private String toolRoomName;

    public ItemStack getCurrentTool() {
        return currentTool;
    }

    public void setCurrentTool(ItemStack tool) {
        this.currentTool = tool;
    }

    public String getToolRoomName() {
        return toolRoomName;
    }

    public void setToolRoomName(String toolRoomName) {
        this.toolRoomName = toolRoomName;
    }

    public boolean hasToolRoomConfigured() {
        return toolRoomName != null && !toolRoomName.isBlank();
    }

    /** True if the equipped tool is missing, broken, or below the configured durability threshold. */
    public boolean needsReplacement(int durabilityThresholdPercent) {
        if (currentTool.isEmpty()) {
            return true;
        }
        if (!currentTool.isDamageable()) {
            return false; // Unbreakable tool (e.g. via enchant/creative-given) never needs replacing.
        }
        int max = currentTool.getMaxDamage();
        int remaining = max - currentTool.getDamage();
        double percentRemaining = (remaining * 100.0) / max;
        return percentRemaining <= durabilityThresholdPercent;
    }

    /**
     * Searches the configured tool room (resolved from {@code storageManager}
     * by name) for the best available pickaxe (highest priority tier, then
     * most enchanted, then highest durability) and equips it, removing it
     * from the source container.
     *
     * @return true if a replacement was found and equipped.
     */
    public boolean findAndEquipReplacement(ServerWorld world, StorageManager storageManager) {
        if (!hasToolRoomConfigured()) {
            MinerLog.warn("ToolManager: no tool room selected - pick a chest room to store pickaxes in via the Storage screen");
            return false;
        }
        Optional<StorageRoom> roomOpt = storageManager.getRoomByName(toolRoomName);
        if (roomOpt.isEmpty()) {
            MinerLog.warn("ToolManager: configured tool room '{}' no longer exists", toolRoomName);
            return false;
        }

        ItemStack best = ItemStack.EMPTY;
        Inventory bestInventory = null;
        int bestSlot = -1;
        int bestScore = Integer.MIN_VALUE;

        for (BlockPos pos : roomOpt.get().getContainerPositions()) {
            if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            BlockEntity be = world.getBlockEntity(pos);
            if (!(be instanceof Inventory inventory)) {
                continue;
            }
            for (int slot = 0; slot < inventory.size(); slot++) {
                ItemStack candidate = inventory.getStack(slot);
                ToolTier tier = candidate.isEmpty() ? null : ToolTier.fromItem(candidate.getItem());
                if (tier == null) {
                    continue;
                }
                int score = scoreCandidate(candidate, tier);
                if (score > bestScore) {
                    bestScore = score;
                    best = candidate;
                    bestInventory = inventory;
                    bestSlot = slot;
                }
            }
        }

        if (best.isEmpty() || bestInventory == null) {
            MinerLog.warn("ToolManager: no replacement pickaxe found in tool room '{}'", toolRoomName);
            return false;
        }

        bestInventory.setStack(bestSlot, ItemStack.EMPTY);
        bestInventory.markDirty();
        this.currentTool = best;
        MinerLog.info("ToolManager: equipped replacement tool {} from room '{}'", best.getItem(), toolRoomName);
        return true;
    }

    /** Higher = more desirable. Tier priority dominates; enchantments and durability break ties. */
    private int scoreCandidate(ItemStack stack, ToolTier tier) {
        int tierScore = (10 - tier.priority) * 100000;
        int enchantScore = getEnchantmentLevel(stack, Enchantments.EFFICIENCY) * 1000
                + getEnchantmentLevel(stack, Enchantments.UNBREAKING) * 500
                + getEnchantmentLevel(stack, Enchantments.FORTUNE) * 800;
        int durabilityScore = stack.isDamageable() ? (stack.getMaxDamage() - stack.getDamage()) : 10000;
        return tierScore + enchantScore + durabilityScore;
    }

    private int getEnchantmentLevel(ItemStack stack, RegistryEntry.Reference<net.minecraft.enchantment.Enchantment> enchantment) {
        return net.minecraft.enchantment.EnchantmentHelper.getLevel(enchantment, stack);
    }

    /**
     * Rough estimate, in blocks, of how much more mining the current tool
     * can do before breaking - used for the "predict remaining mining
     * capacity" GUI feature. Purely a linear estimate from raw durability;
     * does not attempt to model Unbreaking's probabilistic damage-skip
     * (which would make this an expected-value calculation instead).
     */
    public int estimateRemainingBlocks() {
        if (currentTool.isEmpty() || !currentTool.isDamageable()) {
            return currentTool.isEmpty() ? 0 : Integer.MAX_VALUE;
        }
        return currentTool.getMaxDamage() - currentTool.getDamage();
    }

    /**
     * Scans the configured tool room and returns a human-readable tally of
     * every pickaxe found in it (e.g. "Diamond Pickaxe x3, Iron Pickaxe
     * x1"), for the Storage screen's "show my pickaxes in this room"
     * preview. Returns an empty string if no room is configured or no
     * pickaxes are found.
     */
    public String previewPickaxesInToolRoom(ServerWorld world, StorageManager storageManager) {
        if (!hasToolRoomConfigured()) {
            return "";
        }
        Optional<StorageRoom> roomOpt = storageManager.getRoomByName(toolRoomName);
        if (roomOpt.isEmpty()) {
            return "";
        }

        java.util.Map<String, Integer> counts = new java.util.LinkedHashMap<>();
        for (BlockPos pos : roomOpt.get().getContainerPositions()) {
            if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            BlockEntity be = world.getBlockEntity(pos);
            if (!(be instanceof Inventory inventory)) {
                continue;
            }
            for (int slot = 0; slot < inventory.size(); slot++) {
                ItemStack stack = inventory.getStack(slot);
                if (stack.isEmpty() || ToolTier.fromItem(stack.getItem()) == null) {
                    continue;
                }
                String name = stack.getItem().getName().getString();
                counts.merge(name, stack.getCount(), Integer::sum);
            }
        }

        if (counts.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (var entry : counts.entrySet()) {
            if (!sb.isEmpty()) {
                sb.append(", ");
            }
            sb.append(entry.getKey()).append(" x").append(entry.getValue());
        }
        return sb.toString();
    }
}
