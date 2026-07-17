package com.chunkdemolisher.mod.gui.net;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.util.math.BlockPos;

/**
 * Client-side entry point for sending GUI actions to the server and
 * receiving dashboard updates back. Screens should go through this class
 * rather than calling {@code ClientPlayNetworking} directly, so there's a
 * single place that knows the current payload shapes.
 */
public final class MinerClientNetworking {

    private static volatile MinerPayloads.DashboardDataPayload lastDashboardData;
    private static volatile MinerPayloads.RoomListDataPayload lastRoomListData;
    private static volatile MinerPayloads.RoomPickaxesDataPayload lastRoomPickaxesData;

    private MinerClientNetworking() {
    }

    public static void registerClientReceivers() {
        ClientPlayNetworking.registerGlobalReceiver(MinerPayloads.DashboardDataPayload.ID,
                (payload, context) -> lastDashboardData = payload);
        ClientPlayNetworking.registerGlobalReceiver(MinerPayloads.RoomListDataPayload.ID,
                (payload, context) -> lastRoomListData = payload);
        ClientPlayNetworking.registerGlobalReceiver(MinerPayloads.RoomPickaxesDataPayload.ID,
                (payload, context) -> lastRoomPickaxesData = payload);
    }

    public static MinerPayloads.DashboardDataPayload getLastDashboardData() {
        return lastDashboardData;
    }

    public static MinerPayloads.RoomListDataPayload getLastRoomListData() {
        return lastRoomListData;
    }

    public static MinerPayloads.RoomPickaxesDataPayload getLastRoomPickaxesData() {
        return lastRoomPickaxesData;
    }

    public static void requestDashboard() {
        if (ClientPlayNetworking.canSend(MinerPayloads.RequestDashboardPayload.ID)) {
            ClientPlayNetworking.send(new MinerPayloads.RequestDashboardPayload());
        }
    }

    public static void requestRoomList() {
        if (ClientPlayNetworking.canSend(MinerPayloads.RequestRoomListPayload.ID)) {
            ClientPlayNetworking.send(new MinerPayloads.RequestRoomListPayload());
        }
    }

    public static void setToolRoom(String roomName) {
        ClientPlayNetworking.send(new MinerPayloads.SetToolRoomPayload(roomName));
    }

    public static void requestRoomPickaxes() {
        if (ClientPlayNetworking.canSend(MinerPayloads.RequestRoomPickaxesPayload.ID)) {
            ClientPlayNetworking.send(new MinerPayloads.RequestRoomPickaxesPayload());
        }
    }

    public static void sendJobAction(String action) {
        ClientPlayNetworking.send(new MinerPayloads.JobActionPayload(action));
    }

    public static void createJob(int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ, int minY, int maxY, String pattern) {
        ClientPlayNetworking.send(new MinerPayloads.CreateJobPayload(minChunkX, minChunkZ, maxChunkX, maxChunkZ, minY, maxY, pattern));
    }

    public static void registerContainer(String roomName, BlockPos pos) {
        ClientPlayNetworking.send(new MinerPayloads.RegisterContainerPayload(roomName, pos));
    }

    public static void updateSafety(String key, String value) {
        ClientPlayNetworking.send(new MinerPayloads.UpdateSafetyPayload(key, value));
    }
}
