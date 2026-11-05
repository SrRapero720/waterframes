package me.srrapero720.waterui;

import me.srrapero720.waterui.format.UIRegistry;
import net.minecraft.resources.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Entry point of WaterUI, a self-contained {@code .ui} widget toolkit shipped as its own client
 * library mod. Each loader module boots it from its client entry point and registers its
 * {@code UILoader}; otherwise it knows nothing about the mod that hosts
 * it: documents, themes and atlases are supplied by whoever embeds it.
 */
public final class WaterUI {
    public static final String ID = "waterui";
    public static final Logger LOGGER = LogManager.getLogger("WaterUI");

    private WaterUI() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    /** Registers the built-in element catalog so {@code .ui} documents inflate. Idempotent. */
    public static void bootstrap() {
        UIRegistry.bootstrap();
    }
}
