package me.srrapero720.waterframes.client.sound;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.SoundBuffer;
import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;

/**
 * A {@link Channel} over an OpenAL source owned by WaterMedia, the audio twin of the display
 * texture: the game and audio mods drive gain, position and filters on the real source,
 * while every ownership operation is a no-op so the engine can never stop, starve or delete a
 * source it did not create.
 */
public class SourceWrapper extends Channel {
    private final int source;
    private final DisplaySound owner;
    private volatile boolean dropped;

    public SourceWrapper(int source, DisplaySound owner) {
        super(source);
        this.source = source;
        this.owner = owner;
    }

    /**
     * Hands the display's range to the engine: full gain until {@code min} blocks, fading
     * linearly to silence at {@code max}, measured by OpenAL per audio frame. Only for the mono
     * sinks of 3D audio, the only sources OpenAL positions.
     */
    public void linearRange(int min, int max) {
        // WATERMEDIA HANDS EVERY SINK LISTENER-RELATIVE, WORLD POSITIONS NEED IT ABSOLUTE
        this.setRelative(false);
        // AL_DISTANCE_MODEL (0xD000) IS THE PER-SOURCE PROPERTY; EXTSourceDistanceModel's
        // CONSTANT (0x200) IS THE alEnable CAPABILITY TOKEN AND RAISES AL_INVALID_ENUM HERE
        AL10.alSourcei(this.source, AL11.AL_DISTANCE_MODEL, AL11.AL_LINEAR_DISTANCE_CLAMPED);
        AL10.alSourcef(this.source, AL10.AL_REFERENCE_DISTANCE, min);
        AL10.alSourcef(this.source, AL10.AL_MAX_DISTANCE, max);
        AL10.alSourcef(this.source, AL10.AL_ROLLOFF_FACTOR, 1.0f);
    }

    /**
     * Plain audio: the source rides the listener's head and keeps every channel of the media,
     * the distance lives in the gain the owner computes.
     */
    public void headLocked() {
        this.setRelative(true);
        this.disableAttenuation();
    }

    // A STOP FROM MINECRAFT (/stopsound, CATEGORY SLIDER AT ZERO) MEANS "DROP THE SOUND",
    // NOT "HALT THE SOURCE": WATERMEDIA WOULD JUST RESTART IT ON THE NEXT UPLOAD
    @Override public void stop() {
        this.dropped = true;
        this.owner.drop();
    }

    @Override public boolean stopped() {
        return this.dropped;
    }

    // WaterMedia owns playback pitch; Minecraft clamps its sound pitch to 0.5–2.0.
    @Override public void setPitch(float pitch) { /* NO OP */ }

    // WATERMEDIA OWNS PLAY STATE AND THE BUFFER QUEUE; MINECRAFT MUST NEVER START,
    // FEED OR DELETE THE SOURCE
    @Override public void play() { /* NO OP */ }
    @Override public void destroy() { /* NO OP */ }
    @Override public void updateStream() { /* NO OP */ }
    @Override public void attachStaticBuffer(SoundBuffer buffer) { /* NO OP */ }
    @Override public void attachBufferStream(AudioStream stream) { /* NO OP */ }
}
