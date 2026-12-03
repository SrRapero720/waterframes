package me.srrapero720.waterframes.forge;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.common.network.DisplayNetwork;
import me.srrapero720.waterframes.common.network.Payload;
import me.srrapero720.waterframes.platform.Permission;
import me.srrapero720.waterframes.platform.Platform;
import net.minecraft.core.Registry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.javafmlmod.FMLModContainer;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.server.permission.PermissionAPI;
import net.minecraftforge.server.permission.events.PermissionGatherEvent;
import net.minecraftforge.server.permission.nodes.PermissionNode;
import net.minecraftforge.server.permission.nodes.PermissionTypes;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Forge side of {@link Platform}. Created by the {@code ServiceLoader} the first time the common code touches
 * the platform, which happens inside the mod constructor, so it binds itself to the mod bus there.
 */
public final class ForgePlatform implements Platform {
    private static final Marker IT = MarkerManager.getMarker(ForgePlatform.class.getSimpleName());

    private final IEventBus bus = ((FMLModContainer) ModList.get().getModContainerById(WaterFrames.ID).orElseThrow()).getEventBus();
    // ONE DEFERRED REGISTER PER VANILLA REGISTRY, BOUND TO THE MOD BUS THE MOMENT IT IS CREATED
    private final Map<ResourceKey<?>, DeferredRegister<?>> registers = new HashMap<>();
    // EVERY PAYLOAD RIDES ONE CHANNEL. A SERVER ONLY TAKES CLIENTS SPEAKING ITS PROTOCOL VERSION; A CLIENT ALSO JOINS
    // SERVERS WITHOUT THE MOD, WHERE THERE IS NO DISPLAY TO TALK ABOUT
    private final SimpleChannel channel = NetworkRegistry.newSimpleChannel(WaterFrames.asResource("network"), () -> DisplayNetwork.VERSION, NetworkRegistry.acceptMissingOr(DisplayNetwork.VERSION), DisplayNetwork.VERSION::equals);
    // DISCRIMINATOR OF THE NEXT PAYLOAD; BOTH SIDES DECLARE THEM IN THE SAME ORDER
    private int payloads;
    // A HANDLER THAT THROWS LOGS ITS FIRST FAILURE ONLY: A HOSTILE PEER MUST NOT FLOOD THE LOG; MAIN THREAD OF EITHER SIDE
    private boolean failureWarned;
    private final Map<Permission, PermissionNode<Boolean>> nodes = new EnumMap<>(Permission.class);

    // setInformation RETURNS A RAW PermissionNode, HENCE THE UNCHECKED PUT
    @SuppressWarnings("unchecked")
    public ForgePlatform() {
        for (final Permission permission: Permission.values()) {
            this.nodes.put(permission, new PermissionNode<>(WaterFrames.ID, permission.node, PermissionTypes.BOOLEAN, (player, uuid, context) -> permission.granted)
                    .setInformation(Component.literal(permission.title), Component.literal(permission.description)));
        }
        MinecraftForge.EVENT_BUS.addListener((final PermissionGatherEvent.Nodes event) -> event.addNodes(this.nodes.values().toArray(new PermissionNode<?>[0])));
    }

    @Override
    public String name() {
        return "Forge";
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
    public <T extends Payload> void payload(final Class<T> type, final Function<FriendlyByteBuf, T> reader, final Flow flow, final BiConsumer<T, Player> handler) {
        final int id = this.payloads++;
        final SimpleChannel.MessageBuilder<T> builder = switch (flow) {
            case CLIENTBOUND -> this.channel.messageBuilder(type, id, NetworkDirection.PLAY_TO_CLIENT);
            case SERVERBOUND -> this.channel.messageBuilder(type, id, NetworkDirection.PLAY_TO_SERVER);
            case BIDIRECTIONAL -> this.channel.messageBuilder(type, id);
        };
        // THE MAIN THREAD CONSUMER MARKS THE PACKET HANDLED AND QUEUES THE HANDLER, SO TOUCHING THE LEVEL IS SAFE. A
        // CLIENT HAS NO SENDER: ITS PLAYER COMES FROM THE CLIENT ENTRY, THE ONLY CLASS HERE THAT MAY NAME A CLIENT TYPE
        builder.encoder(Payload::write).decoder(reader).consumerMainThread((payload, context) -> {
            final NetworkEvent.Context received = context.get();
            // FORGE QUEUES THIS BODY IN A FUTURE NOBODY READS: A FAILURE NOT LOGGED HERE WOULD VANISH WITHOUT A TRACE
            try {
                handler.accept(payload, received.getDirection().getReceptionSide().isServer() ? received.getSender() : WaterFramesForgeClient.player());
            } catch (final RuntimeException e) {
                if (!this.failureWarned) WaterFrames.LOGGER.error(IT, "Failed to handle {}", type.getSimpleName(), e);
                this.failureWarned = true;
            }
        }).add();
    }

    @Override
    public void toPlayer(final ServerPlayer player, final Payload payload) {
        this.channel.send(PacketDistributor.PLAYER.with(() -> player), payload);
    }

    @Override
    public void toChunk(final ServerLevel level, final ChunkPos pos, final Payload payload) {
        // THE TRACKERS ARE READ OFF THE CHUNK MAP: FORGE'S OWN CHUNK TARGET WANTS THE CHUNK ITSELF AND WOULD LOAD IT
        for (final ServerPlayer player: level.getChunkSource().chunkMap.getPlayers(pos, false)) this.toPlayer(player, payload);
    }

    @Override
    public void toServer(final Payload payload) {
        this.channel.sendToServer(payload);
    }

    @Override
    public boolean permission(final ServerPlayer player, final Permission permission) {
        return PermissionAPI.getPermission(player, this.nodes.get(permission));
    }

    @Override
    public double reach(final Player player) {
        return player.getBlockReach();
    }
}
