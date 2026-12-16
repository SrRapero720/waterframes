package me.srrapero720.waterframes;

import me.srrapero720.waterframes.common.block.DisplayBlock;
import me.srrapero720.waterframes.common.block.DisplayMenu;
import me.srrapero720.waterframes.common.block.data.DisplayCaps;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.compat.sable.SableCompat;
import me.srrapero720.waterframes.common.compat.valkyrienskies.VSCompat;
import me.srrapero720.waterframes.common.item.RemoteControl;
import me.srrapero720.waterframes.common.item.data.CodecManager;
import me.srrapero720.waterframes.common.item.data.RemoteData;
import me.srrapero720.waterframes.common.network.DisplayNetwork;
import me.srrapero720.waterframes.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Position;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Common entry of WaterFrames: the registry entries and the boot of the shared side. Loader modules call
 * {@link #init()} from their entry point; everything a loader must provide is reached through {@link Platform}.
 */
public final class WaterFrames {
    private static final Marker IT = MarkerManager.getMarker(WaterFrames.class.getSimpleName());
    public static final String ID = "waterframes";
    public static final String NAME = "WATERFrAMES";
    public static final Logger LOGGER = LogManager.getLogger(ID);
    // SCHEMES THAT LEAD TO A SITE; ANYTHING ELSE (A PATH, file:, jar:, WATERMEDIA'S water://local) READS THE VIEWER'S DISK OR SHARES
    private static final Set<String> SITE_SCHEMES = Set.of("http", "https", "rtmp", "rtmps", "rtsp", "rtsps");
    /** Items the slot of a display takes. The tag ships empty for datapacks to fill. */
    public static final TagKey<Item> DISPLAY_ITEMS = TagKey.create(Registries.ITEM, asResource("display_items"));

    // ==========================================================================
    // REGISTRY ENTRIES, IN DEPENDENCY ORDER: A LOADER MAY REGISTER EACH ONE THE MOMENT IT IS DECLARED
    // ==========================================================================

    // DATA
    public static final Supplier<DataComponentType<RemoteData>> REMOTE_DATA = register(Registries.DATA_COMPONENT_TYPE, "remote", () -> DataComponentType.<RemoteData>builder()
            .persistent(CodecManager.REMOTE_CODEC)
            .networkSynchronized(CodecManager.REMOTE_STREAM_CODEC)
            .build()
    );

    // BLOCKS
    public static final Supplier<DisplayBlock> FRAME = register(Registries.BLOCK, "frame", () -> DisplayBlock.of(DisplayCaps.FRAME));
    public static final Supplier<DisplayBlock> TV_BOX = register(Registries.BLOCK, "tv_box", () -> DisplayBlock.of(DisplayCaps.TV_BOX));
    public static final Supplier<DisplayBlock> BIG_TV = register(Registries.BLOCK, "big_tv", () -> DisplayBlock.of(DisplayCaps.BIG_TV));
    public static final Supplier<DisplayBlock> TV = register(Registries.BLOCK, "tv", () -> DisplayBlock.of(DisplayCaps.TV));
    public static final Supplier<DisplayBlock> PROJECTOR = register(Registries.BLOCK, "projector", () -> DisplayBlock.of(DisplayCaps.PROJECTOR));

    // TILES: ONE TYPE PER KIND SO SAVED WORLDS KEEP THEIR DISPLAYS
    public static final Supplier<BlockEntityType<DisplayTile>> TILE_TV_BOX = tile("tv_box", TV_BOX);
    public static final Supplier<BlockEntityType<DisplayTile>> TILE_TV = tile("tv", TV);
    public static final Supplier<BlockEntityType<DisplayTile>> TILE_BIG_TV = tile("big_tv", BIG_TV);
    public static final Supplier<BlockEntityType<DisplayTile>> TILE_PROJECTOR = tile("projector", PROJECTOR);
    public static final Supplier<BlockEntityType<DisplayTile>> TILE_FRAME = tile("frame", FRAME);

    // MENUS
    public static final Supplier<MenuType<DisplayMenu>> DISPLAY_MENU = register(Registries.MENU, "display", () -> Platform.INSTANCE.menuType(DisplayMenu::new));

    // ITEMS
    public static final Supplier<Item> REMOTE_ITEM = register(Registries.ITEM, "remote", () -> new RemoteControl(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()));
    public static final Supplier<Item> FRAME_ITEM = register(Registries.ITEM, "frame", () -> new BlockItem(FRAME.get(), prop()));
    public static final Supplier<Item> PROJECTOR_ITEM = register(Registries.ITEM, "projector", () -> new BlockItem(PROJECTOR.get(), prop()));
    public static final Supplier<Item> TV_BOX_ITEM = register(Registries.ITEM, "tv_box", () -> new BlockItem(TV_BOX.get(), prop()));
    public static final Supplier<Item> TV_ITEM = register(Registries.ITEM, "tv", () -> new BlockItem(TV.get(), prop()));
    public static final Supplier<Item> BIG_TV_ITEM = register(Registries.ITEM, "big_tv", () -> new BlockItem(BIG_TV.get(), prop()));

    // TABS
    public static final Supplier<CreativeModeTab> TAB = register(Registries.CREATIVE_MODE_TAB, "tab", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 0)
            .icon(() -> new ItemStack(FRAME.get()))
            .title(Component.translatable("itemGroup.waterframes"))
            .displayItems((parameters, output) -> {
                output.accept(REMOTE_ITEM.get());
                output.accept(FRAME_ITEM.get());
                output.accept(PROJECTOR_ITEM.get());
                output.accept(TV_ITEM.get());
                output.accept(BIG_TV_ITEM.get());
                output.accept(TV_BOX_ITEM.get());
            })
            .build()
    );

    // SOUNDS
    public static final Supplier<SoundEvent> DISPLAY_SOUND = register(Registries.SOUND_EVENT, "display", () -> SoundEvent.createVariableRangeEvent(asResource("display")));

    private WaterFrames() {}

    /** Boots the common side; every loader calls it once from its entry point, before its registration window opens. */
    public static void init() {
        LOGGER.info(IT, "Running {} v{} on {}", NAME, Platform.INSTANCE.version(ID), Platform.INSTANCE.name());
        WaterFramesConfig.init();
        DisplayNetwork.init();
    }

    public static ResourceLocation asResource(String id) {
        return Objects.requireNonNull(ResourceLocation.tryBuild(ID, id));
    }

    public static boolean isInstalled(String modId) {
        return Platform.INSTANCE.installed(modId);
    }

    /** Returns whether the text is a link to a site instead of a file on the viewer's disk or shares; nothing is looked up. */
    public static boolean isLink(final String url) {
        if (url == null) return false;
        final String link = url.toLowerCase(Locale.ROOT);
        // WATERMEDIA'S OWN PROTOCOL: remote AND global ARE ITS SERVERS, local IS A FILE OF WHOEVER PLAYS IT
        if (link.startsWith("water://")) return link.startsWith("water://remote/") || link.startsWith("water://global/");
        final int scheme = link.indexOf("://");
        return scheme > 0 && SITE_SCHEMES.contains(link.substring(0, scheme));
    }

    public static double getDistance(DisplayTile tile, Position playerPos) {
        return getDistance(tile.getLevel(), tile.getBlockPos(), playerPos);
    }

    public static double getDistance(Level level, BlockPos pos, Position position) {
        if (SableCompat.installed() && WaterFramesConfig.sableCompat()) {
            return Math.sqrt(SableCompat.getSquaredDistance(level, pos, position));
        }
        if (VSCompat.installed() && WaterFramesConfig.vsEurekaCompat()) {
            return Math.sqrt(VSCompat.getSquaredDistance(level, pos, position));
        }
        return Math.sqrt(pos.distToLowCornerSqr(position.x(), position.y(), position.z()));
    }

    public static float deltaFrames() { return Minecraft.getInstance().isPaused() ? 1.0F : Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false); }

    /** The block entity type of a display kind; the tile looks its own up here when the block creates it. */
    public static BlockEntityType<DisplayTile> tileType(final DisplayCaps caps) {
        return switch (caps) {
            case FRAME -> TILE_FRAME.get();
            case PROJECTOR -> TILE_PROJECTOR.get();
            case TV -> TILE_TV.get();
            case BIG_TV -> TILE_BIG_TV.get();
            case TV_BOX -> TILE_TV_BOX.get();
        };
    }

    private static <R, T extends R> Supplier<T> register(final ResourceKey<? extends Registry<R>> registry, final String name, final Supplier<T> factory) {
        return Platform.INSTANCE.register(registry, name, factory);
    }

    private static Supplier<BlockEntityType<DisplayTile>> tile(final String name, final Supplier<DisplayBlock> block) {
        return register(Registries.BLOCK_ENTITY_TYPE, name, () -> BlockEntityType.Builder.of((pos, state) -> new DisplayTile(tileType(((DisplayBlock) state.getBlock()).caps), pos, state), block.get()).build(null));
    }

    private static Item.Properties prop() {
        return new Item.Properties().stacksTo(16).rarity(Rarity.RARE);
    }
}
