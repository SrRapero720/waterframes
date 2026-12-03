package me.srrapero720.waterframes.common.network;

import net.minecraft.network.FriendlyByteBuf;

/** A packet of the mod: this Minecraft version has no payload type, so each one writes itself and is read by its buffer constructor. */
public interface Payload {
    /** Writes the packet on the wire, in the order its buffer constructor reads it. */
    void write(FriendlyByteBuf buffer);
}
