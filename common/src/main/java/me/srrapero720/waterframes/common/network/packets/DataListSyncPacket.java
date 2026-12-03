package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.block.data.DisplayData;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.DataPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public record DataListSyncPacket(BlockPos pos, CompoundTag nbt) implements DataPacket {
    // A BUFFER MAY CARRY NO TAG AT ALL; THE PACKET IS REFUSED RIGHT HERE INSTEAD OF FAILING DEEP INSIDE ITS HANDLER
    public DataListSyncPacket {
        if (nbt == null) throw new IllegalArgumentException("The packet carries no tag");
    }

    /** Reads the packet off the wire. */
    public DataListSyncPacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readNbt());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeNbt(this.nbt);
    }

    @Override
    public void applyServer(DisplayTile tile, ServerPlayer player) {
        DisplayData.syncList(tile, player, nbt);
    }
}
