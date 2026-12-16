package me.srrapero720.waterframes.common.network.packets;

import io.netty.buffer.ByteBuf;
import me.srrapero720.waterframes.common.network.DisplayNetwork;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client order to play a video over the whole screen, sent by {@code /playvideo}. Fades are in ticks and
 * an empty url closes the video instead ({@code /stopvideo}).
 */
public record VideoPacket(String url, int volume, float speed, boolean stretch, float gameFade, float videoFade,
                          boolean controls, boolean exit) implements CustomPacketPayload {
    public static final Type<VideoPacket> TYPE = DisplayNetwork.type("video");
    public static final StreamCodec<ByteBuf, VideoPacket> CODEC = StreamCodec.ofMember(VideoPacket::write, VideoPacket::read);
    public static final VideoPacket STOP = new VideoPacket("", 0, 1f, false, 0f, 0f, false, false);
    /** Longest fade in ticks. The command refuses more and the client clamps to it. */
    public static final float MAX_FADE_TICKS = 100f;

    /** Whether this packet closes the video. */
    public boolean stop() {
        return this.url.isEmpty();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private void write(final ByteBuf buf) {
        ByteBufCodecs.STRING_UTF8.encode(buf, this.url);
        VarInt.write(buf, this.volume);
        buf.writeFloat(this.speed);
        buf.writeBoolean(this.stretch);
        buf.writeFloat(this.gameFade);
        buf.writeFloat(this.videoFade);
        buf.writeBoolean(this.controls);
        buf.writeBoolean(this.exit);
    }

    // ARGUMENTS EVALUATE LEFT TO RIGHT, SO THE READS FOLLOW THE WRITE ORDER
    private static VideoPacket read(final ByteBuf buf) {
        return new VideoPacket(ByteBufCodecs.STRING_UTF8.decode(buf), VarInt.read(buf), buf.readFloat(), buf.readBoolean(),
                buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readBoolean());
    }
}
