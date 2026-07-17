package com.chunkdemolisher.mod.gui;

import com.chunkdemolisher.mod.gui.net.MinerClientNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.text.Text;

/**
 * Safety Configuration screen: every toggle from the spec, each one a
 * simple on/off {@link CyclingButtonWidget} that sends its new value to
 * the server immediately on change (see
 * {@code MinerServerNetworkHandlers#onUpdateSafety}). There is
 * deliberately no separate "Save" button - safety settings are the one
 * category of configuration where "the player thinks a toggle is active
 * but it silently wasn't saved" is a real safety risk, so every change is
 * applied and persisted the instant it's made.
 */
public class SafetyConfigScreen extends Screen {

    private static final String[][] TOGGLES = {
            {"avoidLava", "Lava avoidance"},
            {"avoidWater", "Water avoidance"},
            {"avoidFire", "Fire avoidance"},
            {"avoidMobs", "Mob avoidance"},
            {"voidProtection", "Void protection"},
            {"fallDamagePrevention", "Fall-damage prevention"},
            {"hungerProtection", "Hunger protection"},
            {"lowHealthProtection", "Low-health protection"},
            {"automaticFoodConsumption", "Automatic food consumption"},
            {"emergencyTeleportEnabled", "Emergency teleport behavior"},
    };

    public SafetyConfigScreen() {
        super(Text.translatable("screen.chunkdemolisher.safety_config"));
    }

    @Override
    protected void init() {
        int columns = 2;
        int colWidth = 260;
        int rowHeight = 24;
        int startY = 40;
        int startX = width / 2 - colWidth;

        for (int i = 0; i < TOGGLES.length; i++) {
            String key = TOGGLES[i][0];
            String label = TOGGLES[i][1];
            int col = i % columns;
            int row = i / columns;
            int x = startX + col * (colWidth + 20);
            int y = startY + row * rowHeight;

            addDrawableChild(CyclingButtonWidget.onOffBuilder(true)
                    .build(x, y, colWidth, 20, Text.literal(label),
                            (btn, value) -> MinerClientNetworking.updateSafety(key, String.valueOf(value))));
        }

        int bottomY = startY + ((TOGGLES.length + 1) / columns) * rowHeight + 20;
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> {
                    if (client != null) client.setScreen(new DashboardScreen());
                }).dimensions(10, 10, 60, 20).build());

        addDrawableChild(new net.minecraft.client.gui.widget.SliderWidget(startX, bottomY, colWidth, 20,
                Text.literal("Tool durability threshold: 15%"), 0.15) {
            @Override
            protected void updateMessage() {
                setMessage(Text.literal("Tool durability threshold: " + Math.round(this.value * 100) + "%"));
            }

            @Override
            protected void applyValue() {
                int percent = (int) Math.round(this.value * 100);
                MinerClientNetworking.updateSafety("toolDurabilityThresholdPercent", String.valueOf(percent));
            }
        });
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 15, 0xFFFFFFFF);
    }
}
