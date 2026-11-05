package me.srrapero720.waterframes;

import me.srrapero720.waterframes.client.rendering.DisplayRenderer;
import me.srrapero720.waterframes.client.ui.screen.widget.ScreenWidgets;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.function.BiConsumer;
import java.util.function.Function;

import static me.srrapero720.waterframes.WaterFrames.*;

/**
 * Client entry of WaterFrames. Loader modules call it only from their client entry point, which is the
 * whole side guard: nothing on a dedicated server reaches this class or the client classes behind it.
 */
public final class WaterFramesClient {

    private WaterFramesClient() {}

    /** Boots the client side; every loader calls it once from its client entry point. */
    public static void init() {
        WaterFramesConfig.initClient();
        ScreenWidgets.register();
    }

    /** Hands the renderer of every display tile type to the loader's block entity renderer registry. */
    public static void renderers(final BiConsumer<BlockEntityType<DisplayTile>, BlockEntityRendererProvider<DisplayTile>> registry) {
        registry.accept(TILE_FRAME.get(), DisplayRenderer::new);
        registry.accept(TILE_PROJECTOR.get(), DisplayRenderer::new);
        registry.accept(TILE_TV.get(), DisplayRenderer::new);
        registry.accept(TILE_BIG_TV.get(), DisplayRenderer::new);
        registry.accept(TILE_TV_BOX.get(), DisplayRenderer::new);
    }

    public static void openScreen(DisplayTile tile, Function<DisplayTile, Screen> screen) {
        Minecraft.getInstance().setScreen(screen.apply(tile));
    }

    public static void registerTexture(ResourceLocation location, AbstractTexture texture) {
        Minecraft.getInstance().getTextureManager().register(location, texture);
    }

    public static void unregisterTexture(ResourceLocation location) {
        Minecraft.getInstance().getTextureManager().release(location);
    }
}
