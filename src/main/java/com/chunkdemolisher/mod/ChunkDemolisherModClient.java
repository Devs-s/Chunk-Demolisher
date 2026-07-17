package com.chunkdemolisher.mod;

import com.chunkdemolisher.mod.gui.DashboardScreen;
import com.chunkdemolisher.mod.gui.net.MinerClientNetworking;
import com.chunkdemolisher.mod.rendering.ChunkOutlineRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Client-side entrypoint. Registers the "Open Chunk-Demolisher Dashboard"
 * keybinding (default: {@code B}, chosen to avoid vanilla's default
 * bindings; remappable in normal Minecraft Controls settings since it's
 * registered as a standard {@link KeyBinding}), client network receivers,
 * and the in-world chunk outline renderer.
 */
public class ChunkDemolisherModClient implements ClientModInitializer {

    private static KeyBinding openDashboardKey;

    @Override
    public void onInitializeClient() {
        MinerClientNetworking.registerClientReceivers();

        openDashboardKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.chunkdemolisher.open_dashboard",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_B,
                "category.chunkdemolisher"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openDashboardKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new DashboardScreen());
                }
            }
        });

        WorldRenderEvents.AFTER_TRANSLUCENT.register(ChunkOutlineRenderer::render);
    }
}
