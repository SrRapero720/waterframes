package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.network.Payload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/**
 * What a viewer learned about the media it opened. The server clock decodes nothing itself, so
 * the length of the media and whether it is a live stream reach it from here, client to server.
 */
public record MediaReportPacket(BlockPos pos, long duration, boolean live) implements Payload {
    /** Reads the packet off the wire. */
    public MediaReportPacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readVarLong(), buffer.readBoolean());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeVarLong(this.duration);
        buffer.writeBoolean(this.live);
    }
}
