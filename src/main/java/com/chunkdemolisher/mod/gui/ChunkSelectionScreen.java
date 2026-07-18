package com.chunkdemolisher.mod.gui;

import com.chunkdemolisher.mod.gui.net.MinerClientNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

/**
 * Lets the player visually select a rectangular mining region by
 * click-and-dragging across a top-down grid of chunks centered on their
 * current position, then confirms with a live preview of chunk count,
 * estimated block volume, and a rough ore-density/time estimate.
 *
 * <p>The grid is a simplified top-down abstraction rather than a literal
 * 3D world view (an actual in-world 3D selection box renderer is provided
 * separately by {@code miner.rendering.ChunkOutlineRenderer} once a
 * region is confirmed and a job is active) - this keeps the selection
 * screen simple, fast, and readable at a glance, which matters more for
 * precise chunk-boundary selection than an in-world camera would.</p>
 */
public class ChunkSelectionScreen extends Screen {

    private static final int GRID_RADIUS_CHUNKS = 10; // Shows a 21x21 chunk window centered on the player.
    private static final int CELL_SIZE = 18;

    private final ChunkPos centerChunk;
    private ChunkPos dragStart;
    private ChunkPos dragEnd;
    private boolean dragging;

    private int minY = -64;
    private int maxY = 100;
    private String pattern = "LAYER_BY_LAYER";

    private int gridLeft;
    private int gridTop;

    public ChunkSelectionScreen() {
        super(Text.translatable("screen.chunkdemolisher.chunk_selection"));
        MinecraftClient client = MinecraftClient.getInstance();
        BlockPos playerPos = client.player != null ? client.player.getBlockPos() : BlockPos.ORIGIN;
        this.centerChunk = new ChunkPos(playerPos);
        this.dragStart = centerChunk;
        this.dragEnd = centerChunk;
    }

    @Override
    protected void init() {
        gridLeft = width / 2 - (GRID_RADIUS_CHUNKS * 2 + 1) * CELL_SIZE / 2;
        gridTop = 40;

        int controlsY = gridTop + (GRID_RADIUS_CHUNKS * 2 + 1) * CELL_SIZE + 10;

        addDrawableChild(CyclingButtonWidget.<String>builder(Text::literal)
                .values("LAYER_BY_LAYER", "SPIRAL", "QUARRY_STRIP", "ORE_PRIORITY")
                .initially(pattern)
                .build(width / 2 - 260, controlsY, 150, 20, Text.literal("Pattern"), (btn, value) -> pattern = value));

        addDrawableChild(ButtonWidget.builder(Text.literal("Min Y: " + minY), b -> {
                    minY = cycleY(minY);
                    b.setMessage(Text.literal("Min Y: " + minY));
                }).dimensions(width / 2 - 100, controlsY, 100, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Max Y: " + maxY), b -> {
                    maxY = cycleY(maxY);
                    b.setMessage(Text.literal("Max Y: " + maxY));
                }).dimensions(width / 2 + 10, controlsY, 100, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Confirm Selection"), b -> confirmSelection())
                .dimensions(width / 2 + 120, controlsY, 140, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> {
                    if (client != null) client.setScreen(new DashboardScreen());
                }).dimensions(10, 10, 60, 20).build());
    }

    private int cycleY(int current) {
        int next = current + 16;
        return next > 320 ? -64 : next;
    }

    private void confirmSelection() {
        int minChunkX = Math.min(dragStart.x, dragEnd.x);
        int maxChunkX = Math.max(dragStart.x, dragEnd.x);
        int minChunkZ = Math.min(dragStart.z, dragEnd.z);
        int maxChunkZ = Math.max(dragStart.z, dragEnd.z);
        MinerClientNetworking.createJob(minChunkX, minChunkZ, maxChunkX, maxChunkZ, Math.min(minY, maxY), Math.max(minY, maxY), pattern);
        if (client != null) {
            client.setScreen(new DashboardScreen());
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        ChunkPos cell = cellAt(mouseX, mouseY);
        if (cell != null && button == 0) {
            dragging = true;
            dragStart = cell;
            dragEnd = cell;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging) {
            ChunkPos cell = cellAt(mouseX, mouseY);
            if (cell != null) {
                dragEnd = cell;
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private ChunkPos cellAt(double mouseX, double mouseY) {
        int gridWidth = (GRID_RADIUS_CHUNKS * 2 + 1) * CELL_SIZE;
        if (mouseX < gridLeft || mouseX > gridLeft + gridWidth || mouseY < gridTop || mouseY > gridTop + gridWidth) {
            return null;
        }
        int cellX = (int) ((mouseX - gridLeft) / CELL_SIZE) - GRID_RADIUS_CHUNKS;
        int cellZ = (int) ((mouseY - gridTop) / CELL_SIZE) - GRID_RADIUS_CHUNKS;
        return new ChunkPos(centerChunk.x + cellX, centerChunk.z + cellZ);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 15, 0xFFFFFFFF);

        int minChunkX = Math.min(dragStart.x, dragEnd.x);
        int maxChunkX = Math.max(dragStart.x, dragEnd.x);
        int minChunkZ = Math.min(dragStart.z, dragEnd.z);
        int maxChunkZ = Math.max(dragStart.z, dragEnd.z);

        for (int gx = -GRID_RADIUS_CHUNKS; gx <= GRID_RADIUS_CHUNKS; gx++) {
            for (int gz = -GRID_RADIUS_CHUNKS; gz <= GRID_RADIUS_CHUNKS; gz++) {
                int chunkX = centerChunk.x + gx;
                int chunkZ = centerChunk.z + gz;
                int cellLeft = gridLeft + (gx + GRID_RADIUS_CHUNKS) * CELL_SIZE;
                int cellTop = gridTop + (gz + GRID_RADIUS_CHUNKS) * CELL_SIZE;

                boolean selected = chunkX >= minChunkX && chunkX <= maxChunkX && chunkZ >= minChunkZ && chunkZ <= maxChunkZ;
                boolean isCenter = gx == 0 && gz == 0;
                int color = selected ? 0xAA33AA55 : 0x33FFFFFF;
                context.fill(cellLeft, cellTop, cellLeft + CELL_SIZE - 1, cellTop + CELL_SIZE - 1, color);
                if (isCenter) {
                    // Draw border manually using horizontal and vertical lines
                    context.drawHorizontalLine(cellLeft, cellLeft + CELL_SIZE - 1, cellTop, 0xFFFFAA00);
                    context.drawHorizontalLine(cellLeft, cellLeft + CELL_SIZE - 1, cellTop + CELL_SIZE - 1, 0xFFFFAA00);
                    context.drawVerticalLine(cellLeft, cellTop, cellTop + CELL_SIZE - 1, 0xFFFFAA00);
                    context.drawVerticalLine(cellLeft + CELL_SIZE - 1, cellTop, cellTop + CELL_SIZE - 1, 0xFFFFAA00);
                }
            }
        }

        int chunkCount = (maxChunkX - minChunkX + 1) * (maxChunkZ - minChunkZ + 1);
        long volume = (long) chunkCount * 256L * (Math.abs(maxY - minY) + 1);
        int infoY = gridTop + (GRID_RADIUS_CHUNKS * 2 + 1) * CELL_SIZE + 40;
        context.drawText(textRenderer, Text.literal("Selected: " + chunkCount + " chunk(s), ~" + volume + " blocks (limit: 12 chunks)"),
                width / 2 - 260, infoY, chunkCount > 12 ? 0xFFFF5555 : 0xFFFFFFFF, false);
        context.drawText(textRenderer, Text.literal("Estimated mining time: ~" + estimateMinutes(volume) + " min (very rough estimate)"),
                width / 2 - 260, infoY + 12, 0xFFAAAAAA, false);
    }

    private long estimateMinutes(long volume) {
        // Assumes ~2 block operations/tick (default budget) as a baseline throughput estimate.
        double ticksNeeded = volume / 2.0;
        return Math.round(ticksNeeded / 20.0 / 60.0);
    }
}
