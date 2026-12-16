package me.srrapero720.waterframes.client.video;

import me.srrapero720.waterframes.client.ui.screen.widget.SourceRow;
import me.srrapero720.waterframes.common.network.packets.OverlayPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;
import org.watermedia.api.player.MRL;
import org.watermedia.api.player.MediaPlayer;
import org.watermedia.api.player.PlayerAPI;

import static me.srrapero720.waterframes.WaterFrames.LOGGER;

/**
 * Video in the bottom right corner of the HUD, opened by {@code /playoverlay}. It plays once with its sound, pauses
 * with the game and goes away when it ends, fails, is stopped or the player leaves the server.
 */
public final class VideoOverlay {
    private static final Marker IT = MarkerManager.getMarker(VideoOverlay.class.getSimpleName());
    // SHARE OF THE GUI WIDTH AND HEIGHT THE PICTURE MAY TAKE, AND ITS GAP TO THE CORNER
    private static final float SIZE = 0.375f;
    private static final int MARGIN = 8;

    // CLIENT THREAD ONLY: PACKETS, TICKS AND THE HUD ALL RUN THERE
    private static MRL mrl;
    private static MediaPlayer player;
    private static boolean paused;
    private static int appliedVolume = -1;

    private VideoOverlay() {}

    /** Plays the video of the packet in place of the current one, or closes it when the packet stops it. */
    public static void play(final OverlayPacket packet) {
        release();
        if (!packet.stop()) mrl = PlayerAPI.mrl(packet.url());
    }

    /** Opens the player once the link resolved and drops it once the video is over, every client tick. */
    public static void tick() {
        if (mrl == null) return;
        if (player == null) {
            if (mrl.status().failed()) {
                fail(mrl.status() == MRL.Status.BLOCKED ? SourceRow.blocked(mrl) : "waterframes.status.failed.video");
                return;
            }
            if (!mrl.status().loaded()) return;
            final Minecraft client = Minecraft.getInstance();
            player = PlayerAPI.player(mrl, () -> PlayerAPI.glEngine(client.gameThread, client), PlayerAPI::alEngine);
            if (player == null) {
                fail("waterframes.status.failed.video");
                return;
            }
            player.repeat(false);
            if (paused) player.startPaused();
            else player.start();
        }
        if (player.error()) {
            fail("waterframes.status.failed.video");
            return;
        }
        if (player.ended() || player.stopped()) {
            release();
            return;
        }
        // THE MASTER SLIDER IS THE ONLY VOLUME AN OVERLAY HAS
        final int gain = Math.round(100 * Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.MASTER));
        if (gain != appliedVolume) player.volume(appliedVolume = gain);
    }

    /** Draws the picture over the HUD, sized after the video and hidden with the rest of the HUD. */
    public static void render(final GuiGraphics graphics) {
        if (player == null || !player.canPlay() || Minecraft.getInstance().options.hideGui) return;
        final int texture = (int) player.texture();
        final int videoWidth = player.width();
        final int videoHeight = player.height();
        if (texture <= 0 || videoWidth <= 0 || videoHeight <= 0) return;

        // THE PICTURE KEEPS ITS ASPECT INSIDE THE CORNER BOX
        final float scale = Math.min(graphics.guiWidth() * SIZE / videoWidth, graphics.guiHeight() * SIZE / videoHeight);
        final int width = Math.round(videoWidth * scale);
        final int height = Math.round(videoHeight * scale);
        graphics.flush();
        VideoScreen.blit(graphics, texture, graphics.guiWidth() - width - MARGIN, graphics.guiHeight() - height - MARGIN, width, height);
    }

    /** Follows the pause state of the game. */
    public static void paused(final boolean value) {
        paused = value;
        if (player != null) player.pause(value);
    }

    /** Drops the video, on disconnect and whenever another one replaces it. */
    public static void release() {
        if (player != null) player.release();
        player = null;
        mrl = null;
        appliedVolume = -1;
    }

    // UTILITY

    private static void fail(final String reason) {
        LOGGER.warn(IT, "Failed to play {} over the HUD: {}", mrl.uri(), reason);
        final Minecraft client = Minecraft.getInstance();
        if (client.player != null) client.player.displayClientMessage(Component.translatable(reason).withStyle(ChatFormatting.RED), true);
        release();
    }
}
