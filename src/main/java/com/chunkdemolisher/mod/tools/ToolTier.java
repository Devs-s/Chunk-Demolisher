package com.chunkdemolisher.mod.tools;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

/**
 * Pickaxe material priority order, highest-quality first, as required by
 * the spec: Netherite &gt; Diamond &gt; Iron &gt; Stone &gt; Wooden.
 * Lower {@link #priority} = preferred first.
 */
public enum ToolTier {
    NETHERITE(0, Items.NETHERITE_PICKAXE),
    DIAMOND(1, Items.DIAMOND_PICKAXE),
    IRON(2, Items.IRON_PICKAXE),
    STONE(3, Items.STONE_PICKAXE),
    WOODEN(4, Items.WOODEN_PICKAXE),
    GOLDEN(5, Items.GOLDEN_PICKAXE); // Not in the priority list but supported so it isn't ignored entirely.

    public final int priority;
    public final Item item;

    ToolTier(int priority, Item item) {
        this.priority = priority;
        this.item = item;
    }

    public static ToolTier fromItem(Item item) {
        for (ToolTier tier : values()) {
            if (tier.item == item) {
                return tier;
            }
        }
        return null;
    }
}
