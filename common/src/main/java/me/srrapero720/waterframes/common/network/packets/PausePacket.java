package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.ControlPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.watermedia.api.player.ServerMediaPlayer;

/** Playback state of a display. A rewind is the stop button: it holds and goes back to zero. */
public record PausePacket(BlockPos pos, boolean paused, boolean rewind) implements ControlPacket {
    /** Reads the packet off the wire. */
    public PausePacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readBoolean(), buffer.readBoolean());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeBoolean(this.paused);
        buffer.writeBoolean(this.rewind);
    }

    @Override
    public void apply(DisplayTile tile) {
        tile.data.paused = (WaterFramesConfig.useMasterModeRedstone() && tile.isPowered()) || paused;
        // A RESUME BY HAND ENDS THE REDSTONE PAUSE TOO; THE SIGNAL DROPPING LATER HAS NOTHING LEFT TO UNDO
        if (!tile.data.paused) tile.data.redstonePaused = false;

        // ORDINARY PAUSING IS RECONCILED BY THE TILE EVERY TICK; ONLY THE TWO ENDS NEED SAYING,
        // BECAUSE A STOPPED OR FINISHED CLOCK REFUSES TO BE RESUMED AND HAS TO BE STARTED OVER
        ServerMediaPlayer clock = tile.clock();
        if (clock == null) return;
        if (rewind) clock.stop();
        else if (!tile.data.paused && (clock.stopped() || clock.ended())) clock.start();
    }
}
