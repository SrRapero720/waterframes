package me.srrapero720.waterframes.common.network.packets;

import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.ControlPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.watermedia.api.player.MediaPlayer;
import org.watermedia.api.player.ServerMediaPlayer;

/** Playback position of a display: an absolute time, or a jump relative to where the clock stands. */
public record SeekPacket(BlockPos pos, long time, boolean relative) implements ControlPacket {
    /** Reads the packet off the wire. */
    public SeekPacket(final FriendlyByteBuf buffer) {
        this(buffer.readBlockPos(), buffer.readVarLong(), buffer.readBoolean());
    }

    @Override
    public void write(final FriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.pos);
        buffer.writeVarLong(this.time);
        buffer.writeBoolean(this.relative);
    }

    // THE CLOCK MOVES AND ITS NEXT SNAPSHOT CARRIES THE NEW POSITION TO EVERY VIEWER
    @Override
    public void apply(DisplayTile tile) {
        ServerMediaPlayer clock = tile.clock();
        if (clock == null) return;
        if (relative) clock.skipTime(time);
        else clock.seek(time);
    }

    // THE FOLLOWER JUMPS AHEAD OF THE SNAPSHOT SO THE PICTURE ANSWERS THE CLICK AT ONCE
    @Override
    public void applyClient(DisplayTile tile) {
        MediaPlayer follower = tile.follower();
        if (follower == null) return;
        follower.seekQuick(Math.max(0, relative ? follower.time() + time : time));
    }
}
