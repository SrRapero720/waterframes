package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.block.data.types.PositionHorizontal;
import me.srrapero720.waterframes.common.block.data.types.PositionVertical;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.ControlPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Ordinals travel on the wire; -1 means "leave this axis untouched". */
public record PositionPacket(BlockPos pos, int horizontal, int vertical) implements ControlPacket {
    public PositionPacket(BlockPos pos, PositionHorizontal horizontal, PositionVertical vertical) {
        this(pos, horizontal == null ? -1 : horizontal.ordinal(), vertical == null ? -1 : vertical.ordinal());
    }

    /** Reads the packet off the wire. */
    public PositionPacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readVarInt(), buffer.readVarInt());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeVarInt(this.horizontal);
        buffer.writeVarInt(this.vertical);
    }

    @Override
    public void apply(DisplayTile tile) {
        if (horizontal > -1 && horizontal < PositionHorizontal.VALUES.length) {
            tile.data.setWidth(PositionHorizontal.VALUES[horizontal], tile.data.getWidth());
        }
        if (vertical > -1 && vertical < PositionVertical.VALUES.length) {
            tile.data.setHeight(PositionVertical.VALUES[vertical], tile.data.getHeight());
        }
    }
}
