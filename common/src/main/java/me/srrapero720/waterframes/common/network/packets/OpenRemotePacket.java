package me.srrapero720.waterframes.common.network.packets;

import io.netty.buffer.ByteBuf;
import me.srrapero720.waterframes.common.network.DisplayNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client order to open the remote screen of a display. The server checks permissions and distance
 * before sending it, so the client never opens a screen the player is not allowed to use.
 */
public record OpenRemotePacket(BlockPos pos) implements CustomPacketPayload {
    public static final Type<OpenRemotePacket> TYPE = DisplayNetwork.type("open_remote");
    public static final StreamCodec<ByteBuf, OpenRemotePacket> CODEC = BlockPos.STREAM_CODEC.map(OpenRemotePacket::new, OpenRemotePacket::pos);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
