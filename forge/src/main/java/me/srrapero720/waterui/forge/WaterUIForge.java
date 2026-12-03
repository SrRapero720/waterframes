package me.srrapero720.waterui.forge;

import me.srrapero720.waterui.WaterUI;
import me.srrapero720.waterui.format.UILoader;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Forge entry of WaterUI; a client toolkit, so a dedicated server builds the entry and wires nothing. */
@Mod(WaterUI.ID)
public final class WaterUIForge {

    public WaterUIForge(final FMLJavaModLoadingContext context) {
        // FORGE HAS NO CLIENT-ONLY @Mod ENTRY ON THIS VERSION: THE DIST IS ASKED ONCE, RIGHT HERE
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        final IEventBus bus = context.getModEventBus();
        // THE ELEMENT CATALOG IS SHARED STATE; THE QUEUE BUILDS IT ON THE MAIN THREAD BEFORE ANY HOST EXTENDS IT
        bus.addListener((final FMLClientSetupEvent event) -> event.enqueueWork(WaterUI::bootstrap));
        // THE TOOLKIT OWNS ITS DOCUMENT AND THEME RELOADS: A HOST MOD EMBEDDING IT REGISTERS NOTHING
        bus.addListener((final RegisterClientReloadListenersEvent event) -> event.registerReloadListener(new UILoader()));
    }
}
