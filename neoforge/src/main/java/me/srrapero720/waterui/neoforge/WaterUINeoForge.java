package me.srrapero720.waterui.neoforge;

import me.srrapero720.waterui.WaterUI;
import me.srrapero720.waterui.format.UILoader;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** NeoForge entry of WaterUI; a client toolkit, so the entry only exists on a client. */
@Mod(value = WaterUI.ID, dist = Dist.CLIENT)
public final class WaterUINeoForge {

    public WaterUINeoForge(final IEventBus bus) {
        // THE ELEMENT CATALOG IS SHARED STATE; THE QUEUE BUILDS IT ON THE MAIN THREAD BEFORE ANY HOST EXTENDS IT
        bus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(WaterUI::bootstrap));
        // THE TOOLKIT OWNS ITS DOCUMENT AND THEME RELOADS: A HOST MOD EMBEDDING IT REGISTERS NOTHING
        bus.addListener(RegisterClientReloadListenersEvent.class, event -> event.registerReloadListener(new UILoader()));
    }
}
