package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.ControlPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public record PreviousPacket(BlockPos pos) implements ControlPacket {
    /** Reads the packet off the wire. */
    public PreviousPacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
    }

    @Override
    public void apply(DisplayTile tile) {
        // A ONE ENTRY PLAYLIST LANDS BACK ON THE SAME URL, AND STILL HAS TO START OVER
        tile.data.prevUrl();
        tile.restartClock();
    }
}
