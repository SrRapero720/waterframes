package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.network.Payload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Server to client order to open a display GUI. The server checks permissions and distance
 * before sending it, so the client never opens a screen the player is not allowed to use.
 */
public record OpenScreenPacket(BlockPos pos, boolean remote) implements Payload {
    /** Reads the packet off the wire. */
    public OpenScreenPacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readBoolean());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeBoolean(this.remote);
    }
}
