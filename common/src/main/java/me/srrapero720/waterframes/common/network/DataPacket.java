package me.srrapero720.waterframes.common.network;

import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * Screen submission travelling client to server only. The sender is carried through so the
 * server can run the permission checks before writing anything.
 */
public interface DataPacket extends Payload {

    BlockPos pos();

    void applyServer(DisplayTile tile, ServerPlayer player);
}
