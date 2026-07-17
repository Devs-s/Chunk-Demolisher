package com.chunkdemolisher.mod.config;

import com.google.gson.JsonObject;

/**
 * All player-configurable safety toggles from the "Safety Configuration"
 * GUI screen. Kept as a plain mutable data object (not a record) because the
 * GUI binds checkboxes/sliders directly to these fields and needs to mutate
 * them live as the player clicks.
 */
public class SafetySettings {

    public boolean avoidLava = true;
    public boolean avoidWater = false;
    public boolean avoidFire = true;
    public boolean avoidMobs = true;
    public boolean voidProtection = true;
    public boolean fallDamagePrevention = true;
    public boolean hungerProtection = true;
    public boolean lowHealthProtection = true;
    public boolean automaticFoodConsumption = true;
    public boolean emergencyTeleportEnabled = true;

    /** Percentage (0-100) of remaining durability at which a tool is considered "low". */
    public int toolDurabilityThresholdPercent = 15;

    /** Health, in half-hearts, below which the AI aborts mining and retreats. */
    public int lowHealthThresholdHalfHearts = 6;

    /** Hunger, in food points (0-20), below which the AI eats or retreats. */
    public int lowHungerThreshold = 6;

    /** Number of blocks to scan ahead/around before breaking a block. */
    public int hazardScanRadius = 3;

    public SafetySettings copy() {
        SafetySettings s = new SafetySettings();
        s.avoidLava = this.avoidLava;
        s.avoidWater = this.avoidWater;
        s.avoidFire = this.avoidFire;
        s.avoidMobs = this.avoidMobs;
        s.voidProtection = this.voidProtection;
        s.fallDamagePrevention = this.fallDamagePrevention;
        s.hungerProtection = this.hungerProtection;
        s.lowHealthProtection = this.lowHealthProtection;
        s.automaticFoodConsumption = this.automaticFoodConsumption;
        s.emergencyTeleportEnabled = this.emergencyTeleportEnabled;
        s.toolDurabilityThresholdPercent = this.toolDurabilityThresholdPercent;
        s.lowHealthThresholdHalfHearts = this.lowHealthThresholdHalfHearts;
        s.lowHungerThreshold = this.lowHungerThreshold;
        s.hazardScanRadius = this.hazardScanRadius;
        return s;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("avoidLava", avoidLava);
        o.addProperty("avoidWater", avoidWater);
        o.addProperty("avoidFire", avoidFire);
        o.addProperty("avoidMobs", avoidMobs);
        o.addProperty("voidProtection", voidProtection);
        o.addProperty("fallDamagePrevention", fallDamagePrevention);
        o.addProperty("hungerProtection", hungerProtection);
        o.addProperty("lowHealthProtection", lowHealthProtection);
        o.addProperty("automaticFoodConsumption", automaticFoodConsumption);
        o.addProperty("emergencyTeleportEnabled", emergencyTeleportEnabled);
        o.addProperty("toolDurabilityThresholdPercent", toolDurabilityThresholdPercent);
        o.addProperty("lowHealthThresholdHalfHearts", lowHealthThresholdHalfHearts);
        o.addProperty("lowHungerThreshold", lowHungerThreshold);
        o.addProperty("hazardScanRadius", hazardScanRadius);
        return o;
    }

    public static SafetySettings fromJson(JsonObject o) {
        SafetySettings s = new SafetySettings();
        if (o == null) {
            return s;
        }
        s.avoidLava = getBool(o, "avoidLava", s.avoidLava);
        s.avoidWater = getBool(o, "avoidWater", s.avoidWater);
        s.avoidFire = getBool(o, "avoidFire", s.avoidFire);
        s.avoidMobs = getBool(o, "avoidMobs", s.avoidMobs);
        s.voidProtection = getBool(o, "voidProtection", s.voidProtection);
        s.fallDamagePrevention = getBool(o, "fallDamagePrevention", s.fallDamagePrevention);
        s.hungerProtection = getBool(o, "hungerProtection", s.hungerProtection);
        s.lowHealthProtection = getBool(o, "lowHealthProtection", s.lowHealthProtection);
        s.automaticFoodConsumption = getBool(o, "automaticFoodConsumption", s.automaticFoodConsumption);
        s.emergencyTeleportEnabled = getBool(o, "emergencyTeleportEnabled", s.emergencyTeleportEnabled);
        s.toolDurabilityThresholdPercent = getInt(o, "toolDurabilityThresholdPercent", s.toolDurabilityThresholdPercent);
        s.lowHealthThresholdHalfHearts = getInt(o, "lowHealthThresholdHalfHearts", s.lowHealthThresholdHalfHearts);
        s.lowHungerThreshold = getInt(o, "lowHungerThreshold", s.lowHungerThreshold);
        s.hazardScanRadius = getInt(o, "hazardScanRadius", s.hazardScanRadius);
        return s;
    }

    private static boolean getBool(JsonObject o, String key, boolean def) {
        return o.has(key) ? o.get(key).getAsBoolean() : def;
    }

    private static int getInt(JsonObject o, String key, int def) {
        return o.has(key) ? o.get(key).getAsInt() : def;
    }
}
