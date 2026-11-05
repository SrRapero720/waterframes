package me.srrapero720.waterui.fabric;

import me.srrapero720.waterui.WaterUI;
import me.srrapero720.waterui.format.UILoader;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;

/**
 * Fabric entry of WaterUI. Fabric keeps one mod per jar, so the toolkit rides in the host jar as a provided id
 * and boots from its own client entry point, listed before the host's.
 */
public final class WaterUIFabric implements ClientModInitializer {
    private static final ResourceLocation LOADER_ID = WaterUI.id("documents");

    @Override
    public void onInitializeClient() {
        WaterUI.bootstrap();
        // THE TOOLKIT OWNS ITS DOCUMENT AND THEME RELOADS: A HOST MOD EMBEDDING IT REGISTERS NOTHING
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new Loader());
    }

    // FABRIC ONLY TAKES RELOAD LISTENERS THAT CARRY AN ID
    private static final class Loader extends UILoader implements IdentifiableResourceReloadListener {
        @Override
        public ResourceLocation getFabricId() {
            return LOADER_ID;
        }
    }
}
