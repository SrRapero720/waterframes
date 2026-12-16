package me.srrapero720.waterframes.client.video;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import me.srrapero720.waterframes.client.ui.screen.widget.SourceRow;
import me.srrapero720.waterframes.common.block.data.DisplayData;
import me.srrapero720.waterframes.common.network.packets.VideoPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import org.watermedia.api.player.MRL;
import org.watermedia.api.player.MediaPlayer;
import org.watermedia.api.player.PlayerAPI;

import static me.srrapero720.waterframes.WaterFrames.LOGGER;

/**
 * Video over the whole screen, opened by {@code /playvideo}. The game fades to black, the video fades in, and once it
 * ends, stops or fails both fades run backwards and the screen closes. Game sounds stay paused meanwhile.
 */
public final class VideoScreen extends Screen {
    private static final Marker IT = MarkerManager.getMarker(VideoScreen.class.getSimpleName());
    private static final long TICK_MS = 50;
    private static final int TEXT_MARGIN = 8;

    private final int volume;
    private final float speed;
    private final boolean stretch;
    private final long gameFadeMs;
    private final long videoFadeMs;
    private final boolean controls;
    private final boolean exit;
    private final MRL mrl;
    private MediaPlayer player;
    private int appliedVolume = -1;

    // FADE CLOCK IN WALL MILLISECONDS, SO IT RUNS ON WHILE A SINGLEPLAYER GAME IS PAUSED. -1 MEANS NOT YET
    private final long openedAt;
    private long startedAt = -1;
    private long endedAt = -1;

    private VideoScreen(final VideoPacket packet) {
        super(Component.empty());
        this.volume = Math.clamp(packet.volume(), 0, 100);
        this.speed = DisplayData.speed(packet.speed());
        this.stretch = packet.stretch();
        this.gameFadeMs = fadeMs(packet.gameFade());
        this.videoFadeMs = fadeMs(packet.videoFade());
        this.controls = packet.controls();
        this.exit = packet.exit();
        this.mrl = PlayerAPI.mrl(packet.url());
        this.openedAt = Util.getMillis();
    }

    /** Opens the video of the packet, or fades out the open one when the packet stops it. */
    public static void play(final VideoPacket packet) {
        final Minecraft client = Minecraft.getInstance();
        if (packet.stop()) {
            if (client.screen instanceof final VideoScreen screen) screen.finish();
            return;
        }
        client.setScreen(new VideoScreen(packet));
    }

    // setScreen CALLS added() BEFORE init(), SO this.minecraft IS STILL NULL HERE
    @Override
    public void added() {
        Minecraft.getInstance().getSoundManager().pause();
    }

    @Override
    public void tick() {
        // OPENING: THE PLAYER OPENS PAUSED ONCE THE LINK RESOLVED, AND RESUMES WHEN THE GAME IS FULLY BLACK AND IT LANDED
        if (this.endedAt < 0 && this.startedAt < 0) {
            if (this.mrl.status().failed()) {
                this.fail(this.mrl.status() == MRL.Status.BLOCKED ? SourceRow.blocked(this.mrl) : "waterframes.status.failed.video");
                return;
            }
            if (this.player == null && this.mrl.status().loaded()) {
                this.player = PlayerAPI.player(this.mrl, () -> PlayerAPI.glEngine(this.minecraft.gameThread, this.minecraft), PlayerAPI::alEngine);
                if (this.player == null) {
                    this.fail("waterframes.status.failed.video");
                    return;
                }
                this.player.speed(this.speed);
                this.player.repeat(false);
                this.player.startPaused();
            }
            if (this.player != null && this.player.error()) {
                this.fail("waterframes.status.failed.video");
                return;
            }
            if (this.player != null && this.player.paused() && Util.getMillis() - this.openedAt >= this.gameFadeMs) {
                this.player.resume();
                this.startedAt = Util.getMillis();
            }
        }

        // PLAYING: THE MEDIA RUNS TO ITS END, OR STOPS BY ITSELF
        if (this.endedAt < 0 && this.startedAt >= 0 && (this.player.ended() || this.player.stopped() || this.player.error())) this.endedAt = Util.getMillis();

        // ENDING: CLOSES ONCE BOTH FADES RAN BACKWARDS
        if (this.endedAt >= 0 && Util.getMillis() - this.endedAt >= this.endFadeMs() + this.gameFadeMs) {
            this.minecraft.setScreen(null);
            return;
        }

        // THE MASTER SLIDER SCALES THE VOLUME OF THE COMMAND, LIKE EVERY OTHER SOUND OF THE GAME
        if (this.player != null) {
            final int gain = Math.round(this.volume * this.minecraft.options.getSoundSourceVolume(SoundSource.MASTER));
            if (gain != this.appliedVolume) this.player.volume(this.appliedVolume = gain);
        }
    }

    @Override
    public void render(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partial) {
        final long now = Util.getMillis();
        final float gameVeil;
        final float videoVeil;
        if (this.endedAt < 0) {
            gameVeil = progress(now - this.openedAt, this.gameFadeMs);
            videoVeil = this.startedAt < 0 ? 1f : 1f - progress(now - this.startedAt, this.videoFadeMs);
        } else {
            videoVeil = this.startedAt < 0 ? 1f : progress(now - this.endedAt, this.videoFadeMs);
            gameVeil = 1f - progress(now - this.endedAt - this.endFadeMs(), this.gameFadeMs);
        }

        graphics.fill(0, 0, this.width, this.height, veil(gameVeil));
        if (this.startedAt >= 0 && this.player != null && this.player.canPlay()) {
            final int texture = (int) this.player.texture();
            final int videoWidth = this.player.width();
            final int videoHeight = this.player.height();
            if (texture > 0 && videoWidth > 0 && videoHeight > 0) {
                // THE BATCHED VEIL GOES DOWN BEFORE THE PICTURE, WHICH DRAWS AT ONCE
                graphics.flush();
                if (this.stretch) {
                    blit(graphics, texture, 0, 0, this.width, this.height);
                } else {
                    final float scale = Math.min(this.width / (float) videoWidth, this.height / (float) videoHeight);
                    final int w = Math.round(videoWidth * scale);
                    final int h = Math.round(videoHeight * scale);
                    blit(graphics, texture, (this.width - w) / 2, (this.height - h) / 2, w, h);
                }
                graphics.fill(0, 0, this.width, this.height, veil(videoVeil));
            }
        }

        if (this.endedAt < 0 && (this.player == null || this.player.loading() || this.player.buffering() || this.player.waiting())) {
            final Component text = Component.translatable(this.player != null && this.player.buffering() ? "waterframes.status.buffering" : "waterframes.status.loading");
            graphics.drawString(this.font, text, this.width - this.font.width(text) - TEXT_MARGIN, this.height - this.font.lineHeight - TEXT_MARGIN, 0xFF_FF_FF_FF);
        }
    }

    @Override
    public boolean keyPressed(final int key, final int scan, final int modifiers) {
        // PAUSE AND SEEK ONLY WHILE THE VIDEO SHOWS, ESCAPE FALLS THROUGH TO onClose
        if (this.controls && this.startedAt >= 0 && this.endedAt < 0) {
            switch (key) {
                case GLFW.GLFW_KEY_SPACE -> { this.player.togglePlay(); return true; }
                case GLFW.GLFW_KEY_LEFT -> { this.player.rewind(); return true; }
                case GLFW.GLFW_KEY_RIGHT -> { this.player.forward(); return true; }
                default -> {}
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return this.exit;
    }

    // ESCAPE FADES OUT, A SECOND ONE WHILE FADING CLOSES AT ONCE
    @Override
    public void onClose() {
        if (this.endedAt >= 0) this.minecraft.setScreen(null);
        else this.finish();
    }

    @Override
    public void removed() {
        if (this.player != null) this.player.release();
        this.minecraft.getSoundManager().resume();
    }

    // STARTS THE FADES OUT, PAUSING THE PICTURE ON ITS LAST FRAME
    private void finish() {
        if (this.endedAt >= 0) return;
        if (this.player != null) this.player.pause();
        this.endedAt = Util.getMillis();
    }

    private void fail(final String reason) {
        LOGGER.warn(IT, "Failed to play {} over the screen: {}", this.mrl.uri(), reason);
        if (this.minecraft.player != null) this.minecraft.player.displayClientMessage(Component.translatable(reason).withStyle(ChatFormatting.RED), true);
        this.endedAt = Util.getMillis();
    }

    // A VIDEO THAT NEVER SHOWED UP HAS NO PICTURE TO FADE OUT
    private long endFadeMs() {
        return this.startedAt < 0 ? 0 : this.videoFadeMs;
    }

    // UTILITY

    private static long fadeMs(final float ticks) {
        return Float.isFinite(ticks) ? (long) (Math.clamp(ticks, 0f, VideoPacket.MAX_FADE_TICKS) * TICK_MS) : 0;
    }

    private static float progress(final long elapsed, final long duration) {
        return duration <= 0 ? 1f : Mth.clamp(elapsed / (float) duration, 0f, 1f);
    }

    private static int veil(final float alpha) {
        return Math.round(alpha * 255) << 24;
    }

    // DRAWS A GL TEXTURE OF WATERMEDIA STRAIGHT, NO TEXTURE MANAGER ENTRY: THE PLAYER OWNS AND SWAPS IT
    static void blit(final GuiGraphics graphics, final int texture, final int x, final int y, final int width, final int height) {
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        final Matrix4f pose = graphics.pose().last().pose();
        final BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(pose, x, y, 0).setUv(0, 0);
        buffer.addVertex(pose, x, y + height, 0).setUv(0, 1);
        buffer.addVertex(pose, x + width, y + height, 0).setUv(1, 1);
        buffer.addVertex(pose, x + width, y, 0).setUv(1, 0);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
}
