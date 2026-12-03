package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.ControlPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public record VolumePacket(BlockPos pos, int volume) implements ControlPacket {
    /** Reads the packet off the wire. */
    public VolumePacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readVarInt());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeVarInt(this.volume);
    }

    @Override
    public void apply(DisplayTile tile) {
        tile.data.volume = WaterFramesConfig.maxVol(volume);
    }
}
