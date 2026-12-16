package me.srrapero720.waterframes.neoforge;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.common.network.DisplayNetwork;
import me.srrapero720.waterframes.platform.Permission;
import me.srrapero720.waterframes.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * NeoForge side of {@link Platform}. Created by the {@code ServiceLoader} the first time the common
 * code touches the platform, which happens inside the mod constructor, so it binds itself to the mod bus there.
 */
public final class NeoForgePlatform implements Platform {
    private final IEventBus bus = ModList.get().getModContainerById(WaterFrames.ID).orElseThrow().getEventBus();
    // ONE DEFERRED REGISTER PER VANILLA REGISTRY, BOUND TO THE MOD BUS THE MOMENT IT IS CREATED
    private final Map<ResourceKey<?>, DeferredRegister<?>> registers = new HashMap<>();
    // PAYLOADS DECLARED AT INIT WAIT FOR NEOFORGE TO OPEN ITS PAYLOAD REGISTRATION
    private final List<Consumer<PayloadRegistrar>> payloads = new ArrayList<>();
    private final Map<Permission, PermissionNode<Boolean>> nodes = new EnumMap<>(Permission.class);

    // setInformation RETURNS A RAW PermissionNode, HENCE THE UNCHECKED PUT
    @SuppressWarnings("unchecked")
    public NeoForgePlatform() {
        for (final Permission permission: Permission.values()) {
            this.nodes.put(permission, new PermissionNode<>(WaterFrames.ID, permission.node, PermissionTypes.BOOLEAN, (player, uuid, context) -> permission.granted)
                    .setInformation(Component.literal(permission.title), Component.literal(permission.description)));
        }
        // NEOFORGE DISPATCHES PAYLOAD HANDLERS ON THE MAIN THREAD BY DEFAULT, SO TOUCHING THE LEVEL IS SAFE
        this.bus.addListener(RegisterPayloadHandlersEvent.class, event -> {
            final PayloadRegistrar registrar = event.registrar(DisplayNetwork.VERSION);
            for (final Consumer<PayloadRegistrar> payload: this.payloads) payload.accept(registrar);
        });
        NeoForge.EVENT_BUS.addListener(PermissionGatherEvent.Nodes.class, event -> event.addNodes(this.nodes.values().toArray(new PermissionNode<?>[0])));
    }

    @Override
    public String name() {
        return "NeoForge";
    }

    @Override
    public boolean installed(final String modId) {
        // THE LOADING LIST ANSWERS BEFORE THE MODS ARE BUILT; THE COMPAT CLASSES ASK FROM STATIC INITIALIZERS
        return FMLLoader.getLoadingModList().getModFileById(modId) != null;
    }

    @Override
    public String version(final String modId) {
        final ModFileInfo file = FMLLoader.getLoadingModList().getModFileById(modId);
        return file != null ? file.versionString() : "?";
    }

    @Override
    @SuppressWarnings("unchecked")
    public <R, T extends R> Supplier<T> register(final ResourceKey<? extends Registry<R>> registry, final String name, final Supplier<T> factory) {
        final DeferredRegister<R> register = (DeferredRegister<R>) this.registers.computeIfAbsent(registry, key -> {
            final DeferredRegister<R> created = DeferredRegister.create(registry, WaterFrames.ID);
            created.register(this.bus);
            return created;
        });
        return register.register(name, factory);
    }

    @Override
    public <T extends CustomPacketPayload> void payload(final CustomPacketPayload.Type<T> type, final StreamCodec<? super RegistryFriendlyByteBuf, T> codec, final Flow flow, final BiConsumer<T, Player> handler) {
        final IPayloadHandler<T> receiver = (payload, context) -> handler.accept(payload, context.player());
        this.payloads.add(registrar -> {
            switch (flow) {
                case CLIENTBOUND -> registrar.playToClient(type, codec, receiver);
                case SERVERBOUND -> registrar.playToServer(type, codec, receiver);
                case BIDIRECTIONAL -> registrar.playBidirectional(type, codec, receiver);
            }
        });
    }

    @Override
    public void toPlayer(final ServerPlayer player, final CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    public void toChunk(final ServerLevel level, final ChunkPos pos, final CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersTrackingChunk(level, pos, payload);
    }

    @Override
    public void toServer(final CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    @Override
    public boolean permission(final ServerPlayer player, final Permission permission) {
        return PermissionAPI.getPermission(player, this.nodes.get(permission));
    }

    @Override
    public <M extends AbstractContainerMenu> MenuType<M> menuType(final MenuFactory<M> factory) {
        return IMenuTypeExtension.create((id, inventory, data) -> factory.create(id, inventory, data.readBlockPos()));
    }

    @Override
    public void openMenu(final ServerPlayer player, final MenuProvider provider, final BlockPos pos) {
        player.openMenu(provider, pos);
    }
}
