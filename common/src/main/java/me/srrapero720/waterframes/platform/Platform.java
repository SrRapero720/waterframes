package me.srrapero720.waterframes.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.ChunkPos;

import java.util.ServiceLoader;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * The mod loader beneath WaterFrames, the only door from the common code into a loader. Every loader module ships
 * one implementation listed in its {@code META-INF/services}. No member is tied to a side: the ones that only make
 * sense on a client are only ever reached from client code, so a dedicated server never links their bodies.
 */
public interface Platform {
    /** Implementation of the running loader. */
    Platform INSTANCE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader()).findFirst()
            .orElseThrow(() -> new IllegalStateException("No loader implementation of Platform on the classpath"));

    /** Name of the loader, for the logs. */
    String name();

    /** Whether a mod is present on the loader's mod list. */
    boolean installed(String modId);

    /** Version of an installed mod. */
    String version(String modId);

    /** Registers an entry of a vanilla registry in the mod namespace; the holder resolves once the loader has registered it. */
    <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String name, Supplier<T> factory);

    /**
     * Declares a payload, the way it travels and its handler. Handlers run on the main thread of the receiving
     * side and get the sending player on the server, the local player on the client.
     */
    <T extends CustomPacketPayload> void payload(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Flow flow, BiConsumer<T, Player> handler);

    /** Sends a payload to one player. */
    void toPlayer(ServerPlayer player, CustomPacketPayload payload);

    /** Sends a payload to every player tracking a chunk. */
    void toChunk(ServerLevel level, ChunkPos pos, CustomPacketPayload payload);

    /** Sends a payload from this client to the server; client only. */
    void toServer(CustomPacketPayload payload);

    /** Answer of the loader's permission API; a loader without one answers from the vanilla operator level. */
    boolean permission(ServerPlayer player, Permission permission);

    /** Creates a menu type whose client copy is built from the block position the server opened it on. */
    <M extends AbstractContainerMenu> MenuType<M> menuType(MenuFactory<M> factory);

    /** Opens a menu to a player and tells his client the block position it belongs to. */
    void openMenu(ServerPlayer player, MenuProvider provider, BlockPos pos);

    /** Builds the client copy of a menu from the block position the server sent. */
    @FunctionalInterface
    interface MenuFactory<M extends AbstractContainerMenu> {
        M create(int id, Inventory inventory, BlockPos pos);
    }

    /** Directions a payload may travel. */
    enum Flow {
        CLIENTBOUND, SERVERBOUND, BIDIRECTIONAL;

        public boolean clientbound() { return this != SERVERBOUND; }
        public boolean serverbound() { return this != CLIENTBOUND; }
    }
}
