package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.ControlPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;

public record VolumeRangePacket(BlockPos pos, int min, int max) implements ControlPacket {
    /** Reads the packet off the wire. */
    public VolumeRangePacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readVarInt(), buffer.readVarInt());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeVarInt(this.min);
        buffer.writeVarInt(this.max);
    }

    @Override
    public void apply(DisplayTile tile) {
        tile.data.maxVolumeDistance = WaterFramesConfig.maxVolDis(max);
        tile.data.minVolumeDistance = Mth.clamp(min, 0, tile.data.maxVolumeDistance);
    }
}
