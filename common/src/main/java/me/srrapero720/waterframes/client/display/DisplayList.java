package me.srrapero720.waterframes.client.display;

import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;

import java.util.ArrayList;
import java.util.List;

/** Every display alive on this client, for the operations that reach all of them at once. */
public final class DisplayList {
    private static final List<Display> DISPLAYS = new ArrayList<>();

    private DisplayList() {}

    public static void add(final Display display) {
        DISPLAYS.add(display);
    }

    public static void remove(final Display display) {
        DISPLAYS.remove(display);
    }

    /** Refetches every media on screen and rebuilds its player. */
    public static void reloadAll() {
        for (final Display display: List.copyOf(DISPLAYS)) display.tile().reload();
    }

    /** Releases every display; the loaders call it when the client level goes away. */
    public static void release() {
        // RELEASING A DISPLAY REMOVES IT FROM THE LIST, SO THE WALK GOES OVER A COPY
        for (final Display display: List.copyOf(DISPLAYS)) display.release();
        DISPLAYS.clear();
    }

    /**
     * Follows the pause menu; the loaders call it when the client pause state flips. It freezes the integrated
     * server, so its session clocks must freeze with it; a remote server never stops for one player.
     */
    public static void paused(final boolean paused) {
        final IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) server.execute(() -> DisplayTile.holdSessions(paused));
    }
}
