package com.chunkdemolisher.mod.rendering;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;

/**
 * Draws a colored wireframe box around the currently selected/active
 * mining region, satisfying the "colored chunk outlines" and
 * "mining-volume preview" requirements as an in-world visual (in addition
 * to the 2D grid preview in {@link com.chunkdemolisher.mod.gui.ChunkSelectionScreen}).
 *
 * <p>Registered against Fabric's {@code WorldRenderEvents.AFTER_TRANSLUCENT}
 * so it composites correctly with other translucent effects. Holds only
 * the region to draw - it does not own any mining state itself, so it's
 * safe to update from any screen or the dashboard without threading
 * concerns (it's read once per frame on the render thread).</p>
 */
public final class ChunkOutlineRenderer {

    private static volatile BlockPos regionMin;
    private static volatile BlockPos regionMax;
    private static volatile int color = 0x5533AA55;

    private ChunkOutlineRenderer() {
    }

    public static void setActiveRegion(BlockPos min, BlockPos max) {
        regionMin = min;
        regionMax = max;
    }

    public static void clearActiveRegion() {
        regionMin = null;
        regionMax = null;
    }

    public static void render(WorldRenderContext context) {
        BlockPos min = regionMin;
        BlockPos max = regionMax;
        if (min == null || max == null) {
            return;
        }

        MatrixStack matrices = context.matrixStack();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) {
            return;
        }

        var camera = context.camera().getPos();
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);

        Box box = new Box(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1);
        var buffer = consumers.getBuffer(RenderLayer.getLines());
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;
        float a = ((color >> 24) & 0xFF) / 255f;
        WorldRenderer.drawBox(matrices, buffer, box, r, g, b, a);

        matrices.pop();
    }
}
