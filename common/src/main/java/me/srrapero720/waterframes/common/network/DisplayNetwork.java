package me.srrapero720.waterframes.common.network;

import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.client.display.DisplayList;
import me.srrapero720.waterframes.client.video.VideoOverlay;
import me.srrapero720.waterframes.client.video.VideoScreen;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.packets.ActivePacket;
import me.srrapero720.waterframes.common.network.packets.ConfigSyncPacket;
import me.srrapero720.waterframes.common.network.packets.DataListSyncPacket;
import me.srrapero720.waterframes.common.network.packets.DataSyncPacket;
import me.srrapero720.waterframes.common.network.packets.LoopPacket;
import me.srrapero720.waterframes.common.network.packets.MediaReportPacket;
import me.srrapero720.waterframes.common.network.packets.MediaSyncPacket;
import me.srrapero720.waterframes.common.network.packets.MutePacket;
import me.srrapero720.waterframes.common.network.packets.NextPacket;
import me.srrapero720.waterframes.common.network.packets.OpenScreenPacket;
import me.srrapero720.waterframes.common.network.packets.OverlayPacket;
import me.srrapero720.waterframes.common.network.packets.PausePacket;
import me.srrapero720.waterframes.common.network.packets.PositionPacket;
import me.srrapero720.waterframes.common.network.packets.PreviousPacket;
import me.srrapero720.waterframes.common.network.packets.ReloadAllPacket;
import me.srrapero720.waterframes.common.network.packets.SeekPacket;
import me.srrapero720.waterframes.common.network.packets.VideoPacket;
import me.srrapero720.waterframes.common.network.packets.VolumePacket;
import me.srrapero720.waterframes.common.network.packets.VolumeRangePacket;
import me.srrapero720.waterframes.platform.Platform;
import me.srrapero720.waterframes.platform.Platform.Flow;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import static me.srrapero720.waterframes.WaterFrames.LOGGER;

/**
 * Wire of the displays. Controls travel both ways and the server is the only authority: a
 * client command is checked against the sender's permissions and reach before it is applied
 * and echoed to the chunk, and a server change is applied locally and pushed the same way.
 */
public final class DisplayNetwork {
    private static final Marker IT = MarkerManager.getMarker(DisplayNetwork.class.getSimpleName());
    /** Protocol version; bump on any payload or codec change. NeoForge rejects a mismatched client while it joins. */
    public static final String VERSION = "10";

    // REPEATABLE ANOMALIES LOG THEIR FIRST OCCURRENCE ONLY; HANDLERS RUN ON THE MAIN THREAD
    private static boolean rejectWarned;
    private static boolean malformedWarned;

    private DisplayNetwork() {}

    public static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(final String name) {
        return new CustomPacketPayload.Type<>(WaterFrames.asResource(name));
    }

    /** Declares every payload of the mod to the loader; called once from {@link WaterFrames#init()}. */
    public static void init() {
        final Platform platform = Platform.INSTANCE;
        platform.payload(ActivePacket.TYPE, ActivePacket.CODEC, Flow.BIDIRECTIONAL, DisplayNetwork::onControl);
        platform.payload(LoopPacket.TYPE, LoopPacket.CODEC, Flow.BIDIRECTIONAL, DisplayNetwork::onControl);
        platform.payload(MutePacket.TYPE, MutePacket.CODEC, Flow.BIDIRECTIONAL, DisplayNetwork::onControl);
        platform.payload(NextPacket.TYPE, NextPacket.CODEC, Flow.BIDIRECTIONAL, DisplayNetwork::onControl);
        platform.payload(PausePacket.TYPE, PausePacket.CODEC, Flow.BIDIRECTIONAL, DisplayNetwork::onControl);
        platform.payload(PositionPacket.TYPE, PositionPacket.CODEC, Flow.BIDIRECTIONAL, DisplayNetwork::onControl);
        platform.payload(PreviousPacket.TYPE, PreviousPacket.CODEC, Flow.BIDIRECTIONAL, DisplayNetwork::onControl);
        platform.payload(SeekPacket.TYPE, SeekPacket.CODEC, Flow.BIDIRECTIONAL, DisplayNetwork::onControl);
        platform.payload(VolumePacket.TYPE, VolumePacket.CODEC, Flow.BIDIRECTIONAL, DisplayNetwork::onControl);
        platform.payload(VolumeRangePacket.TYPE, VolumeRangePacket.CODEC, Flow.BIDIRECTIONAL, DisplayNetwork::onControl);

        platform.payload(MediaSyncPacket.TYPE, MediaSyncPacket.CODEC, Flow.CLIENTBOUND, DisplayNetwork::onMediaSync);
        platform.payload(MediaReportPacket.TYPE, MediaReportPacket.CODEC, Flow.SERVERBOUND, DisplayNetwork::onMediaReport);
        platform.payload(DataSyncPacket.TYPE, DataSyncPacket.CODEC, Flow.SERVERBOUND, DisplayNetwork::onData);
        platform.payload(DataListSyncPacket.TYPE, DataListSyncPacket.CODEC, Flow.SERVERBOUND, DisplayNetwork::onData);
        platform.payload(OpenScreenPacket.TYPE, OpenScreenPacket.CODEC, Flow.CLIENTBOUND, DisplayNetwork::onOpenScreen);
        platform.payload(ConfigSyncPacket.TYPE, ConfigSyncPacket.CODEC, Flow.CLIENTBOUND, DisplayNetwork::onConfigSync);
        platform.payload(ReloadAllPacket.TYPE, ReloadAllPacket.CODEC, Flow.CLIENTBOUND, DisplayNetwork::onReloadAll);
        platform.payload(VideoPacket.TYPE, VideoPacket.CODEC, Flow.CLIENTBOUND, DisplayNetwork::onVideo);
        platform.payload(OverlayPacket.TYPE, OverlayPacket.CODEC, Flow.CLIENTBOUND, DisplayNetwork::onOverlay);
    }

    // ==========================================================================
    // PUBLIC API: SENDING
    // ==========================================================================

    /** Asks a single player to open a display GUI; callers must have checked permissions first. */
    public static void openScreen(final ServerPlayer player, final BlockPos pos, final boolean remote) {
        Platform.INSTANCE.toPlayer(player, new OpenScreenPacket(pos, remote));
    }

    /** Pushes a payload to everyone who can see the block, which is everyone who cares about it. */
    public static void sendChunk(final ServerLevel level, final BlockPos pos, final CustomPacketPayload payload) {
        Platform.INSTANCE.toChunk(level, new ChunkPos(pos), payload);
    }

    public static void sendServer(final CustomPacketPayload packet) {
        Platform.INSTANCE.toServer(packet);
    }

    /** Server originated change: applies it locally and pushes it to everyone watching the chunk. */
    public static void sendClient(final ControlPacket packet, final DisplayTile tile) {
        packet.apply(tile);
        tile.setChanged();
        if (tile.getLevel() instanceof final ServerLevel level) sendChunk(level, packet.pos(), packet);
    }

    // ==========================================================================
    // HELPERS: HANDLERS (THE PLAYER IS THE SENDER ON THE SERVER AND THE LOCAL PLAYER ON A CLIENT)
    // ==========================================================================

    // SESSION TRAFFIC IS ROUTED, NEVER APPLIED: THE CLOCK LIVES ON THE SERVER AND THE FOLLOWERS ON THE CLIENTS;
    // DOWNSTREAM THE SNAPSHOT REACHES THE FOLLOWER, UPSTREAM THE VIEWER REPORT REACHES THE CLOCK
    private static void onMediaSync(final MediaSyncPacket packet, final Player player) {
        final DisplayTile tile = tile(packet.pos(), player);
        if (tile == null) return;
        try {
            tile.sync(packet.payload());
        } catch (final IllegalArgumentException e) {
            if (malformedWarned) return;
            malformedWarned = true;
            LOGGER.warn(IT, "Dropped a malformed media session payload for {}", packet.pos(), e);
        }
    }

    // ONLY A PLAYER WHO ACTUALLY WATCHES THE BLOCK CAN TELL THE CLOCK WHAT THE MEDIA IS
    private static void onMediaReport(final MediaReportPacket packet, final Player player) {
        final DisplayTile tile = tile(packet.pos(), player);
        if (tile != null && player instanceof final ServerPlayer server && tile.getLevel() instanceof final ServerLevel level
                && level.getChunkSource().chunkMap.getPlayers(new ChunkPos(tile.getBlockPos()), false).contains(server)) tile.report(packet.duration(), packet.live());
    }

    // tile.openScreen IS CLIENT-ONLY, SO THE UI CLASSES ARE NEVER LINKED ON A DEDICATED SERVER
    private static void onOpenScreen(final OpenScreenPacket packet, final Player player) {
        final DisplayTile tile = tile(packet.pos(), player);
        if (tile != null) tile.openScreen(packet.remote());
    }

    // DisplayList IS CLIENT-ONLY AND THIS BODY ONLY RUNS ON A CLIENT, SO A DEDICATED SERVER NEVER LINKS IT
    private static void onReloadAll(final ReloadAllPacket packet, final Player player) {
        DisplayList.reloadAll();
    }

    // BOTH VIDEO CLASSES ARE CLIENT-ONLY AND THESE BODIES ONLY RUN ON A CLIENT, SO A DEDICATED SERVER NEVER LINKS THEM
    private static void onVideo(final VideoPacket packet, final Player player) {
        VideoScreen.play(packet);
    }

    private static void onOverlay(final OverlayPacket packet, final Player player) {
        VideoOverlay.play(packet);
    }

    private static void onConfigSync(final ConfigSyncPacket packet, final Player player) {
        try {
            WaterFramesConfig.remote(packet.values());
        } catch (final IllegalArgumentException e) {
            if (malformedWarned) return;
            malformedWarned = true;
            LOGGER.warn(IT, "Dropped a malformed config sync from the server", e);
        }
    }

    private static void onControl(final ControlPacket packet, final Player player) {
        final DisplayTile tile = tile(packet.pos(), player);
        if (tile == null) return;
        if (!(player instanceof final ServerPlayer server)) {
            packet.apply(tile);
            packet.applyClient(tile);
            return;
        }
        if (!allowed(server, tile)) return;
        packet.apply(tile);
        // A CONTROL IS STATE TOO: WITHOUT THE DIRTY MARK A PAUSE OR A MUTE WOULD BE LOST ON THE NEXT RESTART
        tile.setChanged();
        if (tile.getLevel() instanceof final ServerLevel level) sendChunk(level, packet.pos(), packet);
    }

    private static void onData(final DataPacket packet, final Player player) {
        final DisplayTile tile = tile(packet.pos(), player);
        if (tile != null && player instanceof final ServerPlayer server && allowed(server, tile)) packet.applyServer(tile, server);
    }

    // ==========================================================================
    // HELPERS: GATES
    // ==========================================================================

    // THE SENDER MUST BE ALLOWED TO USE THE DISPLAY AND BE WITHIN REACH OF IT; ANYTHING ELSE IS A FORGED OR STALE
    // PACKET AND IS DROPPED WITHOUT TOUCHING THE BLOCK. ONE WARNING: A HOSTILE CLIENT MUST NOT FLOOD THE LOG
    private static boolean allowed(final ServerPlayer player, final DisplayTile tile) {
        if (WaterFramesConfig.canControl(player, tile)) return true;
        if (!rejectWarned) {
            rejectWarned = true;
            LOGGER.warn(IT, "Dropped a display command from {} for {}: not allowed or out of reach", player.getName().getString(), tile.getBlockPos());
        }
        return false;
    }

    // A PACKET OUTLIVING ITS DISPLAY IS ORDINARY (A BROKEN BLOCK, AN UNLOADED CHUNK), NOT AN ERROR. THE CHUNK IS
    // NEVER LOADED FOR IT: A FORGED FAR AWAY POSITION WOULD OTHERWISE MAKE THE SERVER GENERATE TERRAIN ON DEMAND
    private static DisplayTile tile(final BlockPos pos, final Player player) {
        final Level level = player.level();
        if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof final DisplayTile tile) return tile;
        LOGGER.debug(IT, "Dropped a packet pointing at {}, no display there", pos);
        return null;
    }
}
