package com.chunkdemolisher.mod.gui;

import com.chunkdemolisher.mod.gui.net.MinerClientNetworking;
import com.chunkdemolisher.mod.gui.net.MinerPayloads;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * The main dashboard: mining status, current task, counters, coordinates,
 * ETA, dimension, inventory/tool/storage status, and active warnings.
 *
 * <p>Data is pulled from the server via {@link MinerClientNetworking}
 * rather than computed client-side, since almost everything shown here
 * (job status, block counts, hazard warnings) only truly exists
 * server-side where the world and the job state live.</p>
 */
public class DashboardScreen extends Screen {

    private int refreshTicks;

    public DashboardScreen() {
        super(Text.translatable("screen.chunkdemolisher.dashboard"));
    }

    @Override
    protected void init() {
        MinerClientNetworking.requestDashboard();

        int centerX = width / 2;
        int buttonY = height - 40;
        int buttonWidth = 90;

        addDrawableChild(ButtonWidget.builder(Text.literal("Start"), b -> MinerClientNetworking.sendJobAction("START"))
                .dimensions(centerX - buttonWidth * 2 - 12, buttonY, buttonWidth, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Pause"), b -> MinerClientNetworking.sendJobAction("PAUSE"))
                .dimensions(centerX - buttonWidth - 4, buttonY, buttonWidth, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Resume"), b -> MinerClientNetworking.sendJobAction("RESUME"))
                .dimensions(centerX + 4, buttonY, buttonWidth, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Stop"), b -> MinerClientNetworking.sendJobAction("STOP"))
                .dimensions(centerX + buttonWidth + 12, buttonY, buttonWidth, 20).build());

        int navY = buttonY - 26;
        addDrawableChild(ButtonWidget.builder(Text.literal("Select Region"), b -> close(() -> new ChunkSelectionScreen()))
                .dimensions(centerX - 250, navY, 130, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Storage & Tools"), b -> close(() -> new StorageConfigScreen()))
                .dimensions(centerX - 110, navY, 130, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Safety"), b -> close(() -> new SafetyConfigScreen()))
                .dimensions(centerX + 30, navY, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Statistics"), b -> close(() -> new StatisticsScreen()))
                .dimensions(centerX + 140, navY, 110, 20).build());
    }

    private void close(java.util.function.Supplier<Screen> next) {
        if (this.client != null) {
            this.client.setScreen(next.get());
        }
    }

    @Override
    public void tick() {
        super.tick();
        refreshTicks++;
        if (refreshTicks % 20 == 0) { // Refresh roughly once per second.
            MinerClientNetworking.requestDashboard();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        renderTitle(context);

        MinerPayloads.DashboardDataPayload data = MinerClientNetworking.getLastDashboardData();
        int left = width / 2 - 260;
        int top = 60;
        int lineHeight = 14;
        int line = 0;

        if (data == null || "NO_JOB".equals(data.status())) {
            context.drawText(textRenderer, Text.literal("No active mining job. Click 'Select Region' to begin."),
                    left, top, 0xFFAAAAAA, false);
            return;
        }

        drawLine(context, left, top, line++, lineHeight, "Status: " + prettyStatus(data.status()));
        drawLine(context, left, top, line++, lineHeight, "Current pattern: " + data.currentTask());
        drawLine(context, left, top, line++, lineHeight, "Dimension: " + data.dimension());
        drawLine(context, left, top, line++, lineHeight, String.format("Coordinates: %d, %d, %d", data.posX(), data.posY(), data.posZ()));
        drawLine(context, left, top, line++, lineHeight, String.format("Chunk: %d, %d", data.chunkX(), data.chunkZ()));
        line++;
        drawLine(context, left, top, line++, lineHeight, "Blocks mined (session): " + data.blocksMined());
        drawLine(context, left, top, line++, lineHeight, "Ores collected (session): " + data.oresMined());
        drawLine(context, left, top, line++, lineHeight, data.etaMinutes() < 0 ? "ETA: calculating..." : String.format("ETA: %.1f min", data.etaMinutes()));
        line++;
        drawLine(context, left, top, line++, lineHeight, String.format("Storage remaining capacity: %.0f item-slots", data.storageUsedPercent()));
        drawLine(context, left, top, line++, lineHeight, "Pickaxe durability: " + data.toolDurabilityPercent() + "%");
        line++;
        if (!data.activeWarnings().isEmpty()) {
            context.drawText(textRenderer, Text.literal("Warnings: " + data.activeWarnings()), left, top + line * lineHeight, 0xFFFF5555, false);
        } else {
            context.drawText(textRenderer, Text.literal("No active safety warnings."), left, top + line * lineHeight, 0xFF55FF55, false);
        }
    }

    private void drawLine(DrawContext context, int left, int top, int line, int lineHeight, String text) {
        context.drawText(textRenderer, Text.literal(text), left, top + line * lineHeight, 0xFFFFFFFF, false);
    }

    private String prettyStatus(String raw) {
        return switch (raw) {
            case "RUNNING" -> "Mining in progress";
            case "PAUSED" -> "Paused";
            case "SAFETY_HOLD" -> "Halted - safety hold";
            case "COMPLETED" -> "Region fully mined";
            case "STOPPED" -> "Stopped";
            default -> raw;
        };
    }

    private void renderTitle(DrawContext context) {
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 20, 0xFFFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
