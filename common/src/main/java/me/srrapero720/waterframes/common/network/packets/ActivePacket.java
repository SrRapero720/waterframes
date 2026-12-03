package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.ControlPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public record ActivePacket(BlockPos pos, boolean active) implements ControlPacket {
    /** Reads the packet off the wire. */
    public ActivePacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readBoolean());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeBoolean(this.active);
    }

    @Override
    public void apply(DisplayTile tile) {
        tile.data.active = active;
    }
}
