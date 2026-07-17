package com.chunkdemolisher.mod.gui.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/**
 * Registers the {@link CustomPayload} types declared in
 * {@link MinerPayloads} with Fabric's payload registry. Must be called
 * identically on both the client and server entrypoints before any
 * messages of these types are sent, or the connection will reject them as
 * unknown packets.
 */
public final class MinerNetworking {

    private MinerNetworking() {
    }

    /** Common registration shared by client and server (payload codecs themselves are symmetric). */
    public static void registerCommon() {
        PayloadTypeRegistry.playC2S().register(MinerPayloads.RequestDashboardPayload.ID, MinerPayloads.RequestDashboardPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MinerPayloads.DashboardDataPayload.ID, MinerPayloads.DashboardDataPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MinerPayloads.JobActionPayload.ID, MinerPayloads.JobActionPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MinerPayloads.CreateJobPayload.ID, MinerPayloads.CreateJobPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MinerPayloads.RegisterContainerPayload.ID, MinerPayloads.RegisterContainerPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MinerPayloads.UpdateSafetyPayload.ID, MinerPayloads.UpdateSafetyPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MinerPayloads.RequestRoomListPayload.ID, MinerPayloads.RequestRoomListPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MinerPayloads.RoomListDataPayload.ID, MinerPayloads.RoomListDataPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MinerPayloads.SetToolRoomPayload.ID, MinerPayloads.SetToolRoomPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MinerPayloads.RequestRoomPickaxesPayload.ID, MinerPayloads.RequestRoomPickaxesPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MinerPayloads.RoomPickaxesDataPayload.ID, MinerPayloads.RoomPickaxesDataPayload.CODEC);
    }
}
