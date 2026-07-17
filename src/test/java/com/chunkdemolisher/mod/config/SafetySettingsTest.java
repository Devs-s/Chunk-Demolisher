package com.chunkdemolisher.mod.config;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SafetySettingsTest {

    @Test
    void roundTripsThroughJsonWithoutLoss() {
        SafetySettings original = new SafetySettings();
        original.avoidWater = true;
        original.lowHealthThresholdHalfHearts = 10;
        original.toolDurabilityThresholdPercent = 25;
        original.emergencyTeleportEnabled = false;

        JsonObject json = original.toJson();
        SafetySettings restored = SafetySettings.fromJson(json);

        assertEquals(original.avoidWater, restored.avoidWater);
        assertEquals(original.lowHealthThresholdHalfHearts, restored.lowHealthThresholdHalfHearts);
        assertEquals(original.toolDurabilityThresholdPercent, restored.toolDurabilityThresholdPercent);
        assertEquals(original.emergencyTeleportEnabled, restored.emergencyTeleportEnabled);
    }

    @Test
    void fromNullJsonReturnsDefaults() {
        SafetySettings defaults = new SafetySettings();
        SafetySettings restored = SafetySettings.fromJson(null);
        assertEquals(defaults.avoidLava, restored.avoidLava);
        assertEquals(defaults.hazardScanRadius, restored.hazardScanRadius);
    }

    @Test
    void copyProducesIndependentInstance() {
        SafetySettings original = new SafetySettings();
        SafetySettings copy = original.copy();
        copy.avoidLava = false;
        assertTrue(original.avoidLava);
        assertFalse(copy.avoidLava);
    }

    @Test
    void missingKeysFallBackToDefaults() {
        JsonObject partial = new JsonObject();
        partial.addProperty("avoidLava", false);
        SafetySettings restored = SafetySettings.fromJson(partial);
        assertFalse(restored.avoidLava);
        assertEquals(new SafetySettings().hazardScanRadius, restored.hazardScanRadius);
    }
}
