package me.srrapero720.waterframes.forge;

import me.srrapero720.waterframes.WaterFramesClient;
import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.client.display.DisplayList;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Forge client wiring of WaterFrames. Only {@link WaterFramesForge} reaches it, behind its dist check, and
 * {@link ForgePlatform} from a client-side packet: a dedicated server never loads this class or what it names.
 */
public final class WaterFramesForgeClient {
    // THE PAUSE STATE THE DISPLAYS LAST HEARD OF: FORGE FIRES NO EVENT FOR IT ON THIS VERSION, THE CLIENT TICK WATCHES IT
    private static boolean paused;

    private WaterFramesForgeClient() {}

    static void init(final IEventBus bus) {
        // SETUP LISTENERS RUN IN PARALLEL ACROSS MODS; THE QUEUE PUTS THE BOOT ON THE MAIN THREAD. FORGE MAY RUN IT BEFORE
        // WATERUI'S OWN, WHICH IS FINE: THE ELEMENT CATALOG IS A SET OF MAPS, WHOEVER FILLS ITS PART FIRST
        bus.addListener((final FMLClientSetupEvent event) -> event.enqueueWork(WaterFramesClient::init));
        bus.addListener((final EntityRenderersEvent.RegisterRenderers event) -> WaterFramesClient.renderers(event::registerBlockEntityRenderer));
        MinecraftForge.EVENT_BUS.addListener((final LevelEvent.Unload event) -> {
            if (event.getLevel().isClientSide()) DisplayList.release();
        });
        MinecraftForge.EVENT_BUS.addListener((final TickEvent.ClientTickEvent event) -> {
            if (event.phase != TickEvent.Phase.START || paused == Minecraft.getInstance().isPaused()) return;
            paused = Minecraft.getInstance().isPaused();
            DisplayList.paused(paused);
        });
        MinecraftForge.EVENT_BUS.addListener((final ClientPlayerNetworkEvent.LoggingOut event) -> WaterFramesConfig.restore());
    }

    // THE LOCAL PLAYER AS THE SHARED TYPE THE PACKET HANDLERS TAKE
    static Player player() {
        return Minecraft.getInstance().player;
    }
}
