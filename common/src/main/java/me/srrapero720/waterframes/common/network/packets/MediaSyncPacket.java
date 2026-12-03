package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.network.Payload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.watermedia.api.player.MediaPlayer.PlayerState;

import java.nio.ByteBuffer;

/**
 * Snapshot of a display's session clock, straight from WaterMedia and never read by the mod. It
 * travels one way: the server broadcasts where playback stands and every viewer follows it.
 */
public record MediaSyncPacket(BlockPos pos, byte[] payload) implements Payload {
    public MediaSyncPacket(BlockPos pos, PlayerState state) {
        this(pos, bytes(state));
    }

    /** Reads the packet off the wire. */
    public MediaSyncPacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readByteArray(PlayerState.BYTES));
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeByteArray(this.payload);
    }

    private static byte[] bytes(PlayerState state) {
        ByteBuffer buffer = state.toBytes();
        byte[] payload = new byte[buffer.remaining()];
        buffer.get(payload);
        return payload;
    }
}
