package com.chunkdemolisher.mod.safety;

import com.chunkdemolisher.mod.config.SafetySettings;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Monitors the player's vitals every tick (cheaply - this is all simple
 * field reads, no world scanning) and decides whether the mining job
 * should be halted to protect the player.
 *
 * <p>This is intentionally separate from {@link HazardScanner}: hazard
 * scanning is about the *environment* ahead of a specific block break,
 * survival monitoring is about the *player's own state* regardless of
 * what's being mined right now.</p>
 */
public class SurvivalMonitor {

    private final SafetySettings settings;

    public SurvivalMonitor(SafetySettings settings) {
        this.settings = settings;
    }

    public SurvivalStatus check(PlayerEntity player) {
        List<String> warnings = new ArrayList<>();
        boolean retreat = false;

        float health = player.getHealth();
        if (settings.lowHealthProtection && health <= settings.lowHealthThresholdHalfHearts) {
            warnings.add("Low health: " + health);
            retreat = true;
        }

        int hunger = player.getHungerManager().getFoodLevel();
        if (settings.hungerProtection && hunger <= settings.lowHungerThreshold) {
            warnings.add("Low hunger: " + hunger);
            if (!settings.automaticFoodConsumption) {
                retreat = true;
            }
        }

        boolean onFire = player.isOnFire();
        if (onFire) {
            warnings.add("On fire");
            retreat = true;
        }

        boolean lowOxygen = player.getAir() <= 40; // 2 seconds of air remaining or less.
        if (lowOxygen) {
            warnings.add("Low oxygen");
            retreat = true;
        }

        int armorPercent = computeArmorDurabilityPercent(player);
        if (armorPercent < 10) {
            warnings.add("Armor nearly broken (" + armorPercent + "%)");
        }

        boolean explosionRisk = false; // Populated reactively by the events package when a nearby
                                       // primed TNT/creeper is detected; kept here so the record
                                       // shape stays stable if that detection is added later.

        return new SurvivalStatus(health, hunger, onFire, lowOxygen, armorPercent, explosionRisk, retreat, warnings);
    }

    private int computeArmorDurabilityPercent(PlayerEntity player) {
        int totalMax = 0;
        int totalRemaining = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = player.getEquippedStack(slot);
            if (!stack.isEmpty() && stack.isDamageable()) {
                totalMax += stack.getMaxDamage();
                totalRemaining += stack.getMaxDamage() - stack.getDamage();
            }
        }
        if (totalMax == 0) {
            return 100; // No armor equipped isn't a durability problem per se.
        }
        return (int) ((totalRemaining * 100.0) / totalMax);
    }
}
