package me.srrapero720.waterframes.neoforge;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.WaterFramesClient;
import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.client.display.DisplayList;
import me.srrapero720.waterframes.common.commands.WaterFramesCommand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPauseChangeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * NeoForge client entry of WaterFrames. The {@code dist} of the entry is the side guard: NeoForge never builds this
 * class on a dedicated server, so the client code it reaches is never linked there.
 */
@Mod(value = WaterFrames.ID, dist = Dist.CLIENT)
public final class WaterFramesNeoForgeClient {

    public WaterFramesNeoForgeClient(final IEventBus bus) {
        // SETUP LISTENERS RUN IN PARALLEL ACROSS MODS; THE QUEUE PUTS THE BOOT ON THE MAIN THREAD, AFTER WATERUI'S
        bus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(WaterFramesClient::init));
        bus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> WaterFramesClient.renderers(event::registerBlockEntityRenderer));
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, event -> WaterFramesCommand.registerClient(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(LevelEvent.Unload.class, event -> {
            if (event.getLevel().isClientSide()) DisplayList.release();
        });
        NeoForge.EVENT_BUS.addListener(ClientPauseChangeEvent.Post.class, event -> DisplayList.paused(event.isPaused()));
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> WaterFramesConfig.restore());
    }
}
