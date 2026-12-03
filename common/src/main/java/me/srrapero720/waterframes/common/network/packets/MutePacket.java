package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.ControlPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public record MutePacket(BlockPos pos, boolean muted) implements ControlPacket {
    /** Reads the packet off the wire. */
    public MutePacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readBoolean());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeBoolean(this.muted);
    }

    @Override
    public void apply(DisplayTile tile) {
        tile.data.muted = muted;
    }

    @Override
    public void applyClient(DisplayTile tile) {
        if (tile.display != null) tile.display.setMuteMode(muted);
    }
}
