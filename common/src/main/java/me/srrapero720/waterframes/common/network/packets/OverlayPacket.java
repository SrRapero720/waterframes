package me.srrapero720.waterframes.common.network.packets;

import io.netty.buffer.ByteBuf;
import me.srrapero720.waterframes.common.network.DisplayNetwork;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client order to play a video in a corner of the HUD, sent by {@code /playoverlay}. An empty url closes
 * it instead ({@code /stopoverlay}).
 */
public record OverlayPacket(String url) implements CustomPacketPayload {
    public static final Type<OverlayPacket> TYPE = DisplayNetwork.type("overlay");
    public static final StreamCodec<ByteBuf, OverlayPacket> CODEC = ByteBufCodecs.STRING_UTF8.map(OverlayPacket::new, OverlayPacket::url);
    public static final OverlayPacket STOP = new OverlayPacket("");

    /** Whether this packet closes the overlay. */
    public boolean stop() {
        return this.url.isEmpty();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
