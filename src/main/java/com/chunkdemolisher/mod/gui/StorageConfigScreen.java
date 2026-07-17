package com.chunkdemolisher.mod.gui;

import com.chunkdemolisher.mod.gui.net.MinerClientNetworking;
import com.chunkdemolisher.mod.gui.net.MinerPayloads;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * Combined Storage &amp; Tools screen.
 *
 * <p>There is no separate "tool room" registration flow. Pickaxes and mined
 * items share the exact same room concept: the player registers chests /
 * barrels / shulker boxes into a named room (top half of this screen,
 * "Register Container Under Crosshair"), and then simply tells the AI
 * <em>which one of those already-registered rooms</em> also holds spare
 * pickaxes (bottom half, "Use This Room For Pickaxes"). Once a room is
 * chosen, the screen fetches and displays exactly what pickaxes the AI can
 * currently see sitting in that room's chests, so there's never any doubt
 * about whether the right chest was picked.</p>
 */
public class StorageConfigScreen extends Screen {

    private TextFieldWidget roomNameField;
    private TextFieldWidget toolRoomField;
    private final StringBuilder log = new StringBuilder();

    private int refreshTicks;
    private boolean toolRoomFieldPrefilled;

    public StorageConfigScreen() {
        super(Text.translatable("screen.chunkdemolisher.storage_config"));
    }

    @Override
    protected void init() {
        MinerClientNetworking.requestRoomList();
        MinerClientNetworking.requestRoomPickaxes();

        int centerX = width / 2;

        // --- Storage room registration ---
        roomNameField = new TextFieldWidget(textRenderer, centerX - 140, 45, 280, 20, Text.literal("Room name"));
        roomNameField.setText("Main Storage");
        addDrawableChild(roomNameField);

        addDrawableChild(ButtonWidget.builder(Text.literal("Register Container Under Crosshair"), b -> registerLookedAtContainer())
                .dimensions(centerX - 140, 70, 280, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Test Storage Paths"), b -> testStoragePaths())
                .dimensions(centerX - 140, 95, 280, 20).build());

        // --- Tool room selection ---
        toolRoomField = new TextFieldWidget(textRenderer, centerX - 140, 165, 200, 20, Text.literal("Tool room name"));
        addDrawableChild(toolRoomField);

        addDrawableChild(ButtonWidget.builder(Text.literal("Use This Room For Pickaxes"), b -> useAsToolRoom())
                .dimensions(centerX + 65, 165, 175, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Refresh"), b -> {
                    MinerClientNetworking.requestRoomList();
                    MinerClientNetworking.requestRoomPickaxes();
                }).dimensions(centerX - 140, 190, 100, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> {
                    if (client != null) client.setScreen(new DashboardScreen());
                }).dimensions(10, 10, 60, 20).build());
    }

    @Override
    public void tick() {
        super.tick();
        refreshTicks++;
        if (refreshTicks % 20 == 0) {
            MinerClientNetworking.requestRoomList();
            MinerClientNetworking.requestRoomPickaxes();
        }

        // Prefill the tool-room field with the server's current choice exactly once, so we don't
        // fight the player if they're actively typing a new room name into it.
        if (!toolRoomFieldPrefilled) {
            MinerPayloads.RoomListDataPayload data = MinerClientNetworking.getLastRoomListData();
            if (data != null && !data.currentToolRoomName().isEmpty()) {
                toolRoomField.setText(data.currentToolRoomName());
                toolRoomFieldPrefilled = true;
            }
        }
    }

    private void registerLookedAtContainer() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.crosshairTarget == null || client.crosshairTarget.getType() != HitResult.Type.BLOCK) {
            log.append("No block under crosshair.\n");
            return;
        }
        BlockHitResult hit = (BlockHitResult) client.crosshairTarget;
        String roomName = roomNameField.getText().isBlank() ? "Main Storage" : roomNameField.getText();
        MinerClientNetworking.registerContainer(roomName, hit.getBlockPos());
        log.append("Requested registration of ").append(hit.getBlockPos().toShortString())
                .append(" into '").append(roomName).append("'.\n");
        MinerClientNetworking.requestRoomList();
    }

    private void useAsToolRoom() {
        String roomName = toolRoomField.getText();
        if (roomName.isBlank()) {
            log.append("Enter the name of an already-registered room first.\n");
            return;
        }
        MinerClientNetworking.setToolRoom(roomName);
        log.append("Requested '").append(roomName).append("' as the pickaxe room.\n");
        MinerClientNetworking.requestRoomPickaxes();
    }

    private void testStoragePaths() {
        log.append("Requested storage path validation (see chat for results).\n");
        MinerClientNetworking.requestDashboard();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 15, 0xFFFFFFFF);
        int centerX = width / 2;

        context.drawText(textRenderer, Text.literal("Chest rooms"), centerX - 140, 32, 0xFFFFFFFF, false);
        context.drawText(textRenderer, Text.literal("Look at a chest / barrel / shulker box in-world, then register it into a named room."),
                centerX - 140, 118, 0xFFAAAAAA, false);

        MinerPayloads.RoomListDataPayload roomList = MinerClientNetworking.getLastRoomListData();
        String roomsLine = (roomList != null && !roomList.roomNamesCsv().isEmpty())
                ? "Registered rooms: " + roomList.roomNamesCsv().replace(",", ", ")
                : "No rooms registered yet.";
        context.drawText(textRenderer, Text.literal(roomsLine), centerX - 140, 132, 0xFF55AAFF, false);

        context.drawText(textRenderer, Text.literal("Which chest room holds spare pickaxes?"), centerX - 140, 152, 0xFFFFFFFF, false);

        MinerPayloads.RoomPickaxesDataPayload pickaxes = MinerClientNetworking.getLastRoomPickaxesData();
        int previewY = 215;
        if (pickaxes == null || pickaxes.roomName().isEmpty()) {
            context.drawText(textRenderer, Text.literal("No pickaxe room selected yet."), centerX - 140, previewY, 0xFFAAAAAA, false);
        } else {
            context.drawText(textRenderer,
                    Text.literal("Pickaxes currently seen in '" + pickaxes.roomName() + "':").formatted(net.minecraft.util.Formatting.BOLD),
                    centerX - 140, previewY, 0xFFFFFFFF, false);
            String summary = pickaxes.pickaxeSummary().isEmpty() ? "(none found - add pickaxes to that room's chests)" : pickaxes.pickaxeSummary();
            context.drawText(textRenderer, Text.literal(summary), centerX - 140, previewY + 13, 0xFF55FF55, false);
        }

        String[] lines = log.toString().split("\n");
        int y = previewY + 40;
        for (String line : lines) {
            if (!line.isBlank()) {
                context.drawText(textRenderer, Text.literal(line), centerX - 140, y, 0xFFCCCCCC, false);
                y += 12;
            }
        }
    }
}
