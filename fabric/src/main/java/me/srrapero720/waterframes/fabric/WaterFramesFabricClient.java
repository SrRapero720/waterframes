package me.srrapero720.waterframes.fabric;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.WaterFramesClient;
import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.client.display.DisplayList;
import me.srrapero720.waterframes.client.ui.screen.DisplayScreen;
import me.srrapero720.waterframes.client.video.VideoOverlay;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Fabric client entry of WaterFrames. Fabric only runs {@code client} entry points on a client, which is the
 * whole side guard: the client code reached from here is never linked on a dedicated server.
 */
public final class WaterFramesFabricClient implements ClientModInitializer {
    // FABRIC HAS NO PAUSE EVENT, SO THE FLIP IS WATCHED FROM THE TICK; CLIENT THREAD ONLY
    private static boolean paused;

    @Override
    public void onInitializeClient() {
        for (final FabricPlatform.Receiver<?> receiver: FabricPlatform.RECEIVERS) receive(receiver);
        WaterFramesClient.init();
        WaterFramesClient.renderers(BlockEntityRenderers::register);
        MenuScreens.register(WaterFrames.DISPLAY_MENU.get(), DisplayScreen::new);
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (client.isPaused() == paused) return;
            paused = client.isPaused();
            DisplayList.paused(paused);
            VideoOverlay.paused(paused);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> VideoOverlay.tick());
        HudRenderCallback.EVENT.register((graphics, delta) -> VideoOverlay.render(graphics));
        // A LEVEL SWAP (DIMENSION CHANGE) AND A DISCONNECT ARE THE TWO WAYS A CLIENT LEVEL GOES AWAY
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, level) -> DisplayList.release());
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> {
            DisplayList.release();
            WaterFramesConfig.restore();
            VideoOverlay.release();
        });
    }

    // CAPTURES THE PAYLOAD TYPE OF A RECORDED RECEIVER
    private static <T extends CustomPacketPayload> void receive(final FabricPlatform.Receiver<T> receiver) {
        ClientPlayNetworking.registerGlobalReceiver(receiver.type(), (payload, context) -> receiver.handler().accept(payload, context.player()));
    }
}
