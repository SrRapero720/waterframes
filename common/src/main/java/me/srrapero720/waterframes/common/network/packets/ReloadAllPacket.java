package me.srrapero720.waterframes.common.network.packets;

import io.netty.buffer.ByteBuf;
import me.srrapero720.waterframes.common.network.DisplayNetwork;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client order to refetch the media of every display the client holds, sent by
 * {@code /waterframes reload_all} to the player who ran it.
 */
public record ReloadAllPacket() implements CustomPacketPayload {
    public static final ReloadAllPacket INSTANCE = new ReloadAllPacket();
    public static final Type<ReloadAllPacket> TYPE = DisplayNetwork.type("reload_all");
    public static final StreamCodec<ByteBuf, ReloadAllPacket> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
