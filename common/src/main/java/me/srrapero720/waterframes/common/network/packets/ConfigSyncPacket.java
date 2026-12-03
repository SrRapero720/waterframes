package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.network.Payload;
import net.minecraft.network.FriendlyByteBuf;

import java.util.HashMap;
import java.util.Map;

/**
 * The server config values, keyed by config id. A player gets them when it joins, so every screen judges
 * limits and permissions the way the server does.
 */
public record ConfigSyncPacket(Map<String, String> values) implements Payload {
    // THE MAP IS SIZED BY THE COUNT THE SERVER CLAIMS: A FORGED ONE MUST NOT RESERVE MEMORY FOR ENTRIES THAT NEVER COME
    private static final int MAX_RESERVED_SIZE = 64;

    /** Reads the packet off the wire. */
    public ConfigSyncPacket(final FriendlyByteBuf buffer) {
        this(buffer.<String, String, Map<String, String>>readMap(count -> new HashMap<>(Math.min(count, MAX_RESERVED_SIZE)), FriendlyByteBuf::readUtf, FriendlyByteBuf::readUtf));
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeMap(this.values, FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeUtf);
    }
}
