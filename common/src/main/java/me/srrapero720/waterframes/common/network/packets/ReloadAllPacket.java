package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.network.Payload;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Server to client order to refetch the media of every display the client holds, sent by
 * {@code /waterframes reload_all} to the player who ran it.
 */
public record ReloadAllPacket() implements Payload {
    public static final ReloadAllPacket INSTANCE = new ReloadAllPacket();

    @Override
    public void write(final FriendlyByteBuf buffer) {}
}
