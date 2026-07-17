package com.chunkdemolisher.mod.gui;

import com.chunkdemolisher.mod.gui.net.MinerClientNetworking;
import com.chunkdemolisher.mod.gui.net.MinerPayloads;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * Statistics screen. Session counters are already included in the
 * dashboard snapshot payload; lifetime counters would ideally get their
 * own payload for a fully-populated screen (see the note in
 * {@code MinerServerNetworkHandlers}) - wired here to reuse the dashboard
 * data for the fields that are available, with the rest clearly labeled
 * as requiring the lifetime-stats payload extension described in the
 * project README's "Areas that may require adjustment" section.
 */
public class StatisticsScreen extends Screen {

    public StatisticsScreen() {
        super(Text.translatable("screen.chunkdemolisher.statistics"));
    }

    @Override
    protected void init() {
        MinerClientNetworking.requestDashboard();
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> {
                    if (client != null) client.setScreen(new DashboardScreen());
                }).dimensions(10, 10, 60, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Refresh"), b -> MinerClientNetworking.requestDashboard())
                .dimensions(width - 90, 10, 80, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 15, 0xFFFFFFFF);

        MinerPayloads.DashboardDataPayload data = MinerClientNetworking.getLastDashboardData();
        int left = width / 2 - 150;
        int top = 50;
        int lineHeight = 14;

        context.drawText(textRenderer, Text.literal("== Session ==").formatted(net.minecraft.util.Formatting.BOLD), left, top, 0xFFFFFFFF, false);
        if (data != null && !"NO_JOB".equals(data.status())) {
            context.drawText(textRenderer, Text.literal("Blocks mined: " + data.blocksMined()), left, top + lineHeight, 0xFFFFFFFF, false);
            context.drawText(textRenderer, Text.literal("Ores mined: " + data.oresMined()), left, top + lineHeight * 2, 0xFFFFFFFF, false);
        } else {
            context.drawText(textRenderer, Text.literal("No active job."), left, top + lineHeight, 0xFFAAAAAA, false);
        }

        context.drawText(textRenderer, Text.literal("== Lifetime ==").formatted(net.minecraft.util.Formatting.BOLD), left, top + lineHeight * 4, 0xFFFFFFFF, false);
        context.drawText(textRenderer, Text.literal("Use /miner stats in chat for full lifetime totals"), left, top + lineHeight * 5, 0xFFAAAAAA, false);
        context.drawText(textRenderer, Text.literal("(a dedicated lifetime-stats payload can be added"), left, top + lineHeight * 6, 0xFFAAAAAA, false);
        context.drawText(textRenderer, Text.literal(" here following the same pattern as DashboardDataPayload)"), left, top + lineHeight * 7, 0xFFAAAAAA, false);
    }
}
