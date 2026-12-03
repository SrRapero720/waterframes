package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.ControlPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public record LoopPacket(BlockPos pos, boolean loop) implements ControlPacket {
    /** Reads the packet off the wire. */
    public LoopPacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readBoolean());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeBoolean(this.loop);
    }

    @Override
    public void apply(DisplayTile tile) {
        tile.data.loop = loop;
        // REPEAT IS SESSION STATE: THE CLOCK WRAPS ON IT AND EVERY VIEWER MIRRORS IT FROM THERE
        if (tile.clock() != null) tile.clock().repeat(loop);
    }
}
