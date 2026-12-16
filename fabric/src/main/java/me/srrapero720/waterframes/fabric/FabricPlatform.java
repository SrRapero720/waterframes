package me.srrapero720.waterframes.fabric;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.platform.Permission;
import me.srrapero720.waterframes.platform.Platform;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Fabric side of {@link Platform}. Fabric registers on the spot, so every registry entry exists the moment the
 * common code declares it. Clientbound handlers are only recorded here: the client entry hands them to
 * {@link ClientPlayNetworking}, which a dedicated server never loads.
 */
public final class FabricPlatform implements Platform {
    // OPERATOR LEVEL A NODE THAT IS NOT GRANTED BY DEFAULT ASKS FOR, THE SAME FALLBACK FABRIC PERMISSION MODS USE
    private static final int OPERATOR_LEVEL = 2;

    /** A clientbound payload handler waiting for the client entry point. */
    public record Receiver<T extends CustomPacketPayload>(CustomPacketPayload.Type<T> type, BiConsumer<T, Player> handler) {}

    static final List<Receiver<?>> RECEIVERS = new ArrayList<>();

    @Override
    public String name() {
        return "Fabric";
    }

    @Override
    public boolean installed(final String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public String version(final String modId) {
        return FabricLoader.getInstance().getModContainer(modId).map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }

    @Override
    @SuppressWarnings("unchecked")
    public <R, T extends R> Supplier<T> register(final ResourceKey<? extends Registry<R>> registry, final String name, final Supplier<T> factory) {
        final T value = Registry.register((Registry<R>) BuiltInRegistries.REGISTRY.get(registry.location()), WaterFrames.asResource(name), factory.get());
        return () -> value;
    }

    @Override
    public <T extends CustomPacketPayload> void payload(final CustomPacketPayload.Type<T> type, final StreamCodec<? super RegistryFriendlyByteBuf, T> codec, final Flow flow, final BiConsumer<T, Player> handler) {
        // FABRIC RUNS BOTH RECEIVER KINDS ON THE MAIN THREAD OF THEIR SIDE
        if (flow.clientbound()) {
            PayloadTypeRegistry.playS2C().register(type, codec);
            RECEIVERS.add(new Receiver<>(type, handler));
        }
        if (flow.serverbound()) {
            PayloadTypeRegistry.playC2S().register(type, codec);
            ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) -> handler.accept(payload, context.player()));
        }
    }

    @Override
    public void toPlayer(final ServerPlayer player, final CustomPacketPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    @Override
    public void toChunk(final ServerLevel level, final ChunkPos pos, final CustomPacketPayload payload) {
        for (final ServerPlayer player: PlayerLookup.tracking(level, pos)) ServerPlayNetworking.send(player, payload);
    }

    @Override
    public void toServer(final CustomPacketPayload payload) {
        ClientPlayNetworking.send(payload);
    }

    @Override
    public boolean permission(final ServerPlayer player, final Permission permission) {
        return permission.granted || player.hasPermissions(OPERATOR_LEVEL);
    }

    @Override
    public <M extends AbstractContainerMenu> MenuType<M> menuType(final MenuFactory<M> factory) {
        return new ExtendedScreenHandlerType<>(factory::create, BlockPos.STREAM_CODEC);
    }

    @Override
    public void openMenu(final ServerPlayer player, final MenuProvider provider, final BlockPos pos) {
        // FABRIC READS THE OPENING DATA FROM THE PROVIDER ITSELF, SO THE POSITION RIDES ON A WRAPPER
        player.openMenu(new ExtendedScreenHandlerFactory<BlockPos>() {
            @Override
            public BlockPos getScreenOpeningData(final ServerPlayer target) {
                return pos;
            }

            @Override
            public Component getDisplayName() {
                return provider.getDisplayName();
            }

            @Override
            public AbstractContainerMenu createMenu(final int id, final Inventory inventory, final Player target) {
                return provider.createMenu(id, inventory, target);
            }
        });
    }
}
