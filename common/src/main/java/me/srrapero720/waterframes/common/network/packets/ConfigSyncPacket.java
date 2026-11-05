package me.srrapero720.waterframes.common.network.packets;

import io.netty.buffer.ByteBuf;
import me.srrapero720.waterframes.common.network.DisplayNetwork;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.Map;

/**
 * The server config values, keyed by config id. A player gets them when it joins and again whenever an
 * operator changes them, so every screen judges limits, permissions and the whitelist the way the server does.
 */
public record ConfigSyncPacket(Map<String, String> values) implements CustomPacketPayload {
    // A WHOLE HOST LIST TRAVELS AS ONE VALUE AND MAY OUTGROW THE DEFAULT STRING CAP
    private static final int MAX_VALUE_SIZE = 262_144;

    public static final Type<ConfigSyncPacket> TYPE = DisplayNetwork.type("config_sync");
    public static final StreamCodec<ByteBuf, ConfigSyncPacket> CODEC = ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.stringUtf8(MAX_VALUE_SIZE))
            .map(ConfigSyncPacket::new, packet -> new HashMap<>(packet.values()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
