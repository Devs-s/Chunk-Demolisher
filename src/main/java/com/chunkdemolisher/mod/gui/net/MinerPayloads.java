package com.chunkdemolisher.mod.gui.net;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * All custom network payloads used to drive the GUI. Defined as records
 * implementing {@link CustomPayload} per the modern (1.20.5+) Fabric
 * networking API, which replaced the older raw {@code PacketByteBuf}
 * channel-handler style API. Each payload is deliberately small and
 * single-purpose rather than one big multiplexed "generic action" packet,
 * so the server-side handler for each is easy to reason about and secure
 * (each handler only needs to validate the specific fields it declares).
 */
public final class MinerPayloads {

    private MinerPayloads() {
    }

    /** C2S: "give me the current dashboard snapshot for my active job." */
    public record RequestDashboardPayload() implements CustomPayload {
        public static final Id<RequestDashboardPayload> ID = new Id<>(Identifier.of("chunkdemolisher", "request_dashboard"));
        public static final PacketCodec<PacketByteBuf, RequestDashboardPayload> CODEC =
                PacketCodec.unit(new RequestDashboardPayload());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /**
     * S2C: dashboard snapshot reply.
     *
     * <p>Note: this payload has more fields than {@link PacketCodec#tuple}
     * overloads support (vanilla only provides tuple() up to 6 pairs), so
     * it's encoded/decoded manually via {@link PacketCodec#of} instead of
     * composing per-field codecs - this is the standard escape hatch for
     * "wide" payloads under the 1.20.5+ codec API.</p>
     */
    public record DashboardDataPayload(String status, String currentTask, long blocksMined, long oresMined,
                                        int chunkX, int chunkZ, int posX, int posY, int posZ,
                                        double etaMinutes, String dimension, double storageUsedPercent,
                                        int toolDurabilityPercent, String activeWarnings) implements CustomPayload {
        public static final Id<DashboardDataPayload> ID = new Id<>(Identifier.of("chunkdemolisher", "dashboard_data"));
        public static final PacketCodec<PacketByteBuf, DashboardDataPayload> CODEC = PacketCodec.of(
                DashboardDataPayload::write, DashboardDataPayload::read);

        private static void write(DashboardDataPayload p, PacketByteBuf buf) {
            buf.writeString(p.status);
            buf.writeString(p.currentTask);
            buf.writeLong(p.blocksMined);
            buf.writeLong(p.oresMined);
            buf.writeInt(p.chunkX);
            buf.writeInt(p.chunkZ);
            buf.writeInt(p.posX);
            buf.writeInt(p.posY);
            buf.writeInt(p.posZ);
            buf.writeDouble(p.etaMinutes);
            buf.writeString(p.dimension);
            buf.writeDouble(p.storageUsedPercent);
            buf.writeInt(p.toolDurabilityPercent);
            buf.writeString(p.activeWarnings);
        }

        private static DashboardDataPayload read(PacketByteBuf buf) {
            return new DashboardDataPayload(
                    buf.readString(), buf.readString(), buf.readLong(), buf.readLong(),
                    buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
                    buf.readDouble(), buf.readString(), buf.readDouble(), buf.readInt(), buf.readString());
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** C2S: generic lifecycle action button press (start/stop/pause/resume). */
    public record JobActionPayload(String action) implements CustomPayload {
        public static final Id<JobActionPayload> ID = new Id<>(Identifier.of("chunkdemolisher", "job_action"));
        public static final PacketCodec<PacketByteBuf, JobActionPayload> CODEC = PacketCodec.tuple(
                PacketCodec.of((v, buf) -> buf.writeString(v), PacketByteBuf::readString), JobActionPayload::action,
                JobActionPayload::new
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** C2S: create a new job from a chunk-selection screen result. */
    public record CreateJobPayload(int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ,
                                    int minY, int maxY, String pattern) implements CustomPayload {
        public static final Id<CreateJobPayload> ID = new Id<>(Identifier.of("chunkdemolisher", "create_job"));
        public static final PacketCodec<PacketByteBuf, CreateJobPayload> CODEC = PacketCodec.tuple(
                PacketCodec.of((v, buf) -> buf.writeInt(v), PacketByteBuf::readInt), CreateJobPayload::minChunkX,
                PacketCodec.of((v, buf) -> buf.writeInt(v), PacketByteBuf::readInt), CreateJobPayload::minChunkZ,
                PacketCodec.of((v, buf) -> buf.writeInt(v), PacketByteBuf::readInt), CreateJobPayload::maxChunkX,
                PacketCodec.of((v, buf) -> buf.writeInt(v), PacketByteBuf::readInt), CreateJobPayload::maxChunkZ,
                PacketCodec.of((v, buf) -> buf.writeInt(v), PacketByteBuf::readInt), CreateJobPayload::minY,
                PacketCodec.of((v, buf) -> buf.writeInt(v), PacketByteBuf::readInt), CreateJobPayload::maxY,
                PacketCodec.of((v, buf) -> buf.writeString(v), PacketByteBuf::readString), CreateJobPayload::pattern,
                CreateJobPayload::new
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** C2S: register the container the player is currently looking at into a named storage room. */
    public record RegisterContainerPayload(String roomName, BlockPos pos) implements CustomPayload {
        public static final Id<RegisterContainerPayload> ID = new Id<>(Identifier.of("chunkdemolisher", "register_container"));
        public static final PacketCodec<PacketByteBuf, RegisterContainerPayload> CODEC = PacketCodec.tuple(
                PacketCodec.of((v, buf) -> buf.writeString(v), PacketByteBuf::readString), RegisterContainerPayload::roomName,
                PacketCodec.of((v, buf) -> buf.writeBlockPos(v), PacketByteBuf::readBlockPos), RegisterContainerPayload::pos,
                RegisterContainerPayload::new
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** C2S: request the list of the player's active job's registered storage room names, so the GUI can offer them as tool-room choices. */
    public record RequestRoomListPayload() implements CustomPayload {
        public static final Id<RequestRoomListPayload> ID = new Id<>(Identifier.of("chunkdemolisher", "request_room_list"));
        public static final PacketCodec<PacketByteBuf, RequestRoomListPayload> CODEC =
                PacketCodec.unit(new RequestRoomListPayload());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** S2C: comma-separated list of registered storage room names, plus the currently-chosen tool room name (empty if none). */
    public record RoomListDataPayload(String roomNamesCsv, String currentToolRoomName) implements CustomPayload {
        public static final Id<RoomListDataPayload> ID = new Id<>(Identifier.of("chunkdemolisher", "room_list_data"));
        public static final PacketCodec<PacketByteBuf, RoomListDataPayload> CODEC = PacketCodec.tuple(
                PacketCodec.of((v, buf) -> buf.writeString(v), PacketByteBuf::readString), RoomListDataPayload::roomNamesCsv,
                PacketCodec.of((v, buf) -> buf.writeString(v), PacketByteBuf::readString), RoomListDataPayload::currentToolRoomName,
                RoomListDataPayload::new
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** C2S: designate a previously-registered storage room as the one the AI should look for pickaxes in. */
    public record SetToolRoomPayload(String roomName) implements CustomPayload {
        public static final Id<SetToolRoomPayload> ID = new Id<>(Identifier.of("chunkdemolisher", "set_tool_room"));
        public static final PacketCodec<PacketByteBuf, SetToolRoomPayload> CODEC = PacketCodec.tuple(
                PacketCodec.of((v, buf) -> buf.writeString(v), PacketByteBuf::readString), SetToolRoomPayload::roomName,
                SetToolRoomPayload::new
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** C2S: ask the server to scan the current tool room's chests and report which pickaxes are sitting in them. */
    public record RequestRoomPickaxesPayload() implements CustomPayload {
        public static final Id<RequestRoomPickaxesPayload> ID = new Id<>(Identifier.of("chunkdemolisher", "request_room_pickaxes"));
        public static final PacketCodec<PacketByteBuf, RequestRoomPickaxesPayload> CODEC =
                PacketCodec.unit(new RequestRoomPickaxesPayload());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** S2C: human-readable tally of pickaxes found in the configured tool room, e.g. "Diamond Pickaxe x3, Iron Pickaxe x1". Empty string if none/none configured. */
    public record RoomPickaxesDataPayload(String roomName, String pickaxeSummary) implements CustomPayload {
        public static final Id<RoomPickaxesDataPayload> ID = new Id<>(Identifier.of("chunkdemolisher", "room_pickaxes_data"));
        public static final PacketCodec<PacketByteBuf, RoomPickaxesDataPayload> CODEC = PacketCodec.tuple(
                PacketCodec.of((v, buf) -> buf.writeString(v), PacketByteBuf::readString), RoomPickaxesDataPayload::roomName,
                PacketCodec.of((v, buf) -> buf.writeString(v), PacketByteBuf::readString), RoomPickaxesDataPayload::pickaxeSummary,
                RoomPickaxesDataPayload::new
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** C2S: update one safety toggle/threshold. */
    public record UpdateSafetyPayload(String key, String value) implements CustomPayload {
        public static final Id<UpdateSafetyPayload> ID = new Id<>(Identifier.of("chunkdemolisher", "update_safety"));
        public static final PacketCodec<PacketByteBuf, UpdateSafetyPayload> CODEC = PacketCodec.tuple(
                PacketCodec.of((v, buf) -> buf.writeString(v), PacketByteBuf::readString), UpdateSafetyPayload::key,
                PacketCodec.of((v, buf) -> buf.writeString(v), PacketByteBuf::readString), UpdateSafetyPayload::value,
                UpdateSafetyPayload::new
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }
}
