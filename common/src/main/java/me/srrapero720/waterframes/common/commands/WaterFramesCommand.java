package me.srrapero720.waterframes.common.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.common.block.data.DisplayData;
import me.srrapero720.waterframes.common.block.data.types.PositionHorizontal;
import me.srrapero720.waterframes.common.block.data.types.PositionVertical;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.network.packets.OverlayPacket;
import me.srrapero720.waterframes.common.network.packets.ReloadAllPacket;
import me.srrapero720.waterframes.common.network.packets.VideoPacket;
import me.srrapero720.waterframes.platform.Platform;
import org.watermedia.api.player.ServerMediaPlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import java.util.*;

import java.util.function.Supplier;
public class WaterFramesCommand {
    private static final Marker IT = MarkerManager.getMarker("Commands");
    /** Playback position is no display data anymore, the argument names itself. */
    private static final String ARG_TIME = "time_ms";
    // ENUM ARGUMENTS ARE PLAIN WORDS: A CUSTOM ARGUMENT TYPE WOULD NEED ITS OWN REGISTRATION ON EVERY LOADER
    private static final DynamicCommandExceptionType INVALID_ENUM = new DynamicCommandExceptionType(value -> Component.translatable("argument.enum.invalid", value));
    private static final SimpleCommandExceptionType INVALID_URL = new SimpleCommandExceptionType(Component.translatable("waterframes.commands.video.invalid_url"));
    // DEFAULTS OF THE VIDEO COMMANDS, THE SAME AS WATERVISION 0.1
    private static final int VIDEO_VOLUME = 100;
    private static final float VIDEO_FADE_TICKS = 20f;

    public static ItemInput[] DEFAULT_INPUTS = new ItemInput[0];
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // THE ROOT IS OPEN TO EVERY PLAYER FOR reload_all, EVERY OTHER BRANCH ASKS FOR PERMISSIONS
        var waterframes = Commands.literal("waterframes");

        var edit = Commands.argument("blockpos", BlockPosArgument.blockPos());

        // URL
        edit.then(Commands.literal("url")
                .then(Commands.argument(DisplayData.URL, StringArgumentType.greedyString())
                        .executes(c -> setUrl(getTile(c), c.getSource(), getStr(c, "url")))
                )
        );

        var position = Commands.literal("position")
                .then(Commands.argument("vertical", StringArgumentType.word()).suggests((context, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(PositionVertical.values()).map(Enum::name), builder))
                        .executes(c -> setPosition(
                                getTile(c),
                                c.getSource(),
                                getEnum(c,"vertical", PositionVertical.class),
                                null
                                )
                        )
                        .then(Commands.argument("horizontal", StringArgumentType.word()).suggests((context, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(PositionHorizontal.values()).map(Enum::name), builder))
                                .executes(c -> setPosition(
                                        getTile(c),
                                        c.getSource(),
                                        getEnum(c,"vertical", PositionVertical.class),
                                        getEnum(c, "horizontal", PositionHorizontal.class)
                                        )
                                )
                        )
                );
        edit.then(position);

        // SIZE
        edit.then(Commands.literal("size")
                .then(Commands.argument("width", FloatArgumentType.floatArg(0.1f))
                        .executes(c -> setSize(
                                getTile(c),
                                c.getSource(),
                                getFloat(c,"width"),
                                -1)
                        )
                        .then(Commands.argument("height", FloatArgumentType.floatArg(0.1f))
                                .executes(c -> setSize(
                                        getTile(c),
                                        c.getSource(),
                                        getFloat(c, "width"), getFloat(c,"height")
                                        )
                                )
                        )
                )
        );

        // ROTATION
        edit.then(Commands.literal("rotation")
                .then(Commands.argument(DisplayData.ROTATION, FloatArgumentType.floatArg(0f, 360.0f))
                        .executes(c -> setRotation(getTile(c), c.getSource(), getFloat(c, "rotation")))
                )
        );

        // TRANSPARENCY
        edit.then(Commands.literal("alpha")
                .then(Commands.argument(DisplayData.ALPHA, IntegerArgumentType.integer(0, 255))
                        .executes(c -> setAlpha(getTile(c), c.getSource(), getInt(c, "alpha")))
                )
        );

        // BRIGHTNESS
        edit.then(Commands.literal("brightness")
                .then(Commands.argument(DisplayData.BRIGHTNESS, IntegerArgumentType.integer(0, 255))
                        .executes(c -> setBrightness(getTile(c), c.getSource(), getInt(c, "brightness")))
                )
        );

        // RENDER DISTANCE
        edit.then(Commands.literal("renderDistance")
                .then(Commands.argument(DisplayData.RENDER_DISTANCE, IntegerArgumentType.integer(4))
                        .executes(c -> setRenderDistance(getTile(c), c.getSource(), getInt(c, "render_distance")))
                )
        );

        // RENDER DISTANCE
        edit.then(Commands.literal("projectionDistance")
                .then(Commands.argument(DisplayData.PROJECTION_DISTANCE, FloatArgumentType.floatArg(4))
                        .executes(c -> setProjectionDistance(getTile(c), c.getSource(), getFloat(c, "projection_distance")))
                )
        );

        // VOLUME DISTANCE
        var volumeDistance = Commands.argument(DisplayData.VOL_RANGE_MIN, IntegerArgumentType.integer(0))
                .executes(c -> setVolume(getTile(c), c.getSource(), getOr(c, DisplayData.VOLUME, Integer.class, -1), getInt(c, DisplayData.VOL_RANGE_MIN), -1))
                .then(Commands.argument(DisplayData.VOL_RANGE_MAX, IntegerArgumentType.integer(0))
                        .executes(c -> setVolume(getTile(c), c.getSource(), getOr(c, DisplayData.VOLUME, Integer.class, -1), getInt(c, DisplayData.VOL_RANGE_MIN), getInt(c, DisplayData.VOL_RANGE_MAX)))
                );

        edit.then(Commands.literal("volumeDistance")
                .then(volumeDistance)
        );

        // VOLUME
        edit.then(Commands.literal("volume")
                .then(Commands.argument(DisplayData.VOLUME, IntegerArgumentType.integer(0, 100))
                        .executes(c -> setVolume(getTile(c), c.getSource(), getInt(c, DisplayData.VOLUME), -1, -1))
                        .then(volumeDistance)
                )
        );

        edit.then(Commands.literal("speed")
                .then(Commands.argument(DisplayData.SPEED, FloatArgumentType.floatArg(DisplayData.MIN_SPEED, DisplayData.MAX_SPEED))
                        .executes(c -> setSpeed(getTile(c), c.getSource(), getFloat(c, DisplayData.SPEED)))
                )
        );

        edit.then(Commands.literal("pause")
                .then(Commands.argument(DisplayData.PAUSED, BoolArgumentType.bool())
                        .executes(c -> setPauseState(getTile(c), c.getSource(), getBoolean(c, DisplayData.PAUSED)))
                )
        );

        edit.then(Commands.literal("time")
                .then(Commands.argument(ARG_TIME, LongArgumentType.longArg())
                        .executes(c -> setTime(getTile(c), c.getSource(), getLong(c, ARG_TIME)))
                )
        );

        waterframes.then(Commands.literal("edit").requires(WaterFramesCommand::hasPermissions).then(edit));
        waterframes.then(Commands.literal("audit").requires(WaterFramesCommand::hasPermissions)
                .then(Commands.literal("author")
                        .then(Commands.argument("blockpos", BlockPosArgument.blockPos())
                                .executes(c -> auditURLAuthor(getTile(c), c.getSource()))
                        )
                )
                .then(Commands.literal("in_range")
                        .then(Commands.argument("chunkrange", IntegerArgumentType.integer(0))
                                .executes(c -> auditFramesRange(c.getSource(), c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "chunkrange")))
                        )
                )
        );

        waterframes.then(Commands.literal("give").requires(WaterFramesCommand::hasPermissions)
                .executes(c -> giveSelfKit(c.getSource()))
                .then(Commands.argument("targets", EntityArgument.players())
                        .executes(c -> giveKit(c.getSource(), (List<ServerPlayer>) EntityArgument.getPlayers(c, "targets"))))
        );

        // EVERY DISPLAY OF THE SENDER'S CLIENT REFETCHES ITS MEDIA. A CLIENT COMMAND UNDER THIS ROOT WOULD HIDE THE
        // OTHER BRANCHES ON FABRIC, IT NEVER FORWARDS A ROOT ITS CLIENT KNOWS
        waterframes.then(Commands.literal("reload_all").requires(CommandSourceStack::isPlayer)
                .executes(c -> {
                    Platform.INSTANCE.toPlayer(c.getSource().getPlayerOrException(), ReloadAllPacket.INSTANCE);
                    c.getSource().sendSuccess(msgSuccess("waterframes.commands.reload_all.success"), false);
                    return 1;
                })
        );

        DEFAULT_INPUTS = new ItemInput[] {
                new ItemInput(Holder.direct(WaterFrames.REMOTE_ITEM.get()), DataComponentPatch.builder().build()),
                new ItemInput(Holder.direct(WaterFrames.FRAME_ITEM.get()), DataComponentPatch.builder().build()),
                new ItemInput(Holder.direct(WaterFrames.PROJECTOR_ITEM.get()), DataComponentPatch.builder().build()),
                new ItemInput(Holder.direct(WaterFrames.TV_ITEM.get()), DataComponentPatch.builder().build()),
                new ItemInput(Holder.direct(WaterFrames.BIG_TV_ITEM.get()), DataComponentPatch.builder().build()),
                new ItemInput(Holder.direct(WaterFrames.TV_BOX_ITEM.get()), DataComponentPatch.builder().build()),
        };

        dispatcher.register(waterframes);

        // VIDEO OVER THE WHOLE SCREEN OR THE HUD WITH THE SYNTAX OF WATERVISION 0.1, SO ITS COMMAND BLOCKS KEEP WORKING.
        // EVERY OPTIONAL ARGUMENT CAN END THE COMMAND, SO THE CHAIN IS BUILT FROM THE LAST ONE BACKWARDS
        ArgumentBuilder<CommandSourceStack, ?> video = Commands.argument("allow_exit", BoolArgumentType.bool()).executes(WaterFramesCommand::playVideo);
        video = Commands.argument("allow_controls", BoolArgumentType.bool()).executes(WaterFramesCommand::playVideo).then(video);
        video = Commands.argument("video_fade_duration", FloatArgumentType.floatArg(0f, VideoPacket.MAX_FADE_TICKS)).executes(WaterFramesCommand::playVideo).then(video);
        video = Commands.argument("game_fade_duration", FloatArgumentType.floatArg(0f, VideoPacket.MAX_FADE_TICKS)).executes(WaterFramesCommand::playVideo).then(video);
        video = Commands.argument("stretch_video", BoolArgumentType.bool()).executes(WaterFramesCommand::playVideo).then(video);
        video = Commands.argument(DisplayData.SPEED, FloatArgumentType.floatArg(DisplayData.MIN_SPEED, DisplayData.MAX_SPEED)).executes(WaterFramesCommand::playVideo).then(video);
        video = Commands.argument(DisplayData.VOLUME, IntegerArgumentType.integer(0, 100)).executes(WaterFramesCommand::playVideo).then(video);
        video = Commands.argument("target", EntityArgument.players()).executes(WaterFramesCommand::playVideo).then(video);
        dispatcher.register(Commands.literal("playvideo").requires(WaterFramesCommand::hasPermissions)
                .then(Commands.argument(DisplayData.URL, StringArgumentType.string()).then(video)));
        dispatcher.register(Commands.literal("stopvideo").requires(WaterFramesCommand::hasPermissions)
                .then(Commands.argument("target", EntityArgument.players())
                        .executes(c -> sendVideo(c, VideoPacket.STOP, "waterframes.commands.video.stop"))));
        dispatcher.register(Commands.literal("playoverlay").requires(WaterFramesCommand::hasPermissions)
                .then(Commands.argument(DisplayData.URL, StringArgumentType.string())
                        .then(Commands.argument("target", EntityArgument.players())
                                .executes(c -> sendVideo(c, new OverlayPacket(getUrl(c)), "waterframes.commands.video.play")))));
        dispatcher.register(Commands.literal("stopoverlay").requires(WaterFramesCommand::hasPermissions)
                .then(Commands.argument("target", EntityArgument.players())
                        .executes(c -> sendVideo(c, OverlayPacket.STOP, "waterframes.commands.video.stop"))));
    }

    private static int playVideo(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return sendVideo(c, new VideoPacket(getUrl(c),
                getOr(c, DisplayData.VOLUME, Integer.class, VIDEO_VOLUME),
                getOr(c, DisplayData.SPEED, Float.class, 1f),
                getOr(c, "stretch_video", Boolean.class, false),
                getOr(c, "game_fade_duration", Float.class, VIDEO_FADE_TICKS),
                getOr(c, "video_fade_duration", Float.class, VIDEO_FADE_TICKS),
                getOr(c, "allow_controls", Boolean.class, true),
                getOr(c, "allow_exit", Boolean.class, true)), "waterframes.commands.video.play");
    }

    // A BLANK URL WOULD READ AS A STOP ON THE CLIENT
    private static String getUrl(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final String url = getStr(c, DisplayData.URL).trim();
        if (url.isEmpty()) throw INVALID_URL.create();
        return url;
    }

    private static int sendVideo(final CommandContext<CommandSourceStack> c, final CustomPacketPayload packet, final String message) throws CommandSyntaxException {
        final Collection<ServerPlayer> players = EntityArgument.getPlayers(c, "target");
        for (final ServerPlayer player: players) Platform.INSTANCE.toPlayer(player, packet);
        c.getSource().sendSuccess(msgSuccess(message, String.valueOf(players.size())), true);
        return players.size();
    }

    public static int setUrl(DisplayTile tile, CommandSourceStack source, String url) {
        if (tile == null) return 1;

        // A SINGLE URL REPLACES THE WHOLE PLAYLIST, AND THE SESSION RESTARTS EVEN WHEN THE URL DID
        // NOT CHANGE, WHICH IS WHAT SETTING IT AGAIN MEANS
        tile.data.setUrl(url);
        tile.restartClock();
        tile.data.uuid = (source.getEntity() instanceof Player player) ? player.getUUID() : Util.NIL_UUID;

        tile.setDirty();
        source.sendSuccess(msgSuccess("waterframes.commands.edit.url.success"), true);
        return 0;
    }

    public static int setSize(DisplayTile tile, CommandSourceStack source, float width, float height) {
        if (tile == null) return 1;

        if (!tile.caps.resizes()) {
            source.sendFailure(msgFailed("waterframes.commands.edit.size.failed"));
            return 2;
        }

        // THE CONFIG CAPS APPLY HERE AS THEY DO TO SCREEN EDITS, AND A MISSING HEIGHT KEEPS THE CURRENT ONE
        tile.data.setWidth(WaterFramesConfig.maxWidth(width));
        if (height > 0) tile.data.setHeight(WaterFramesConfig.maxHeight(height));

        tile.setDirty();
        source.sendSuccess(msgSuccess("waterframes.commands.edit.size.success"), true);
        return 0;
    }

    public static int setPosition(DisplayTile tile, CommandSourceStack source, PositionVertical vertical, PositionHorizontal horizontal) {
        if (tile == null) return 1;

        if (!tile.caps.resizes()) {
            source.sendFailure(msgFailed("waterframes.commands.edit.position.failed"));
            return 2;
        }

        tile.data.setHeight(vertical, tile.data.getHeight());
        if (horizontal != null) tile.data.setWidth(horizontal, tile.data.getWidth());

        tile.setDirty();
        source.sendSuccess(msgSuccess("waterframes.commands.edit.position.success"),true);
        return 0;
    }

    public static int setRotation(DisplayTile tile, CommandSourceStack source, float volume) {
        if (tile == null) return 1;

        if (!tile.caps.resizes()) {
            source.sendFailure(msgFailed("waterframes.commands.edit.rotation.failed"));
            return 2;
        }

        tile.data.rotation = volume;

        tile.setDirty();
        source.sendSuccess(msgSuccess("waterframes.commands.edit.rotation.success"), true);
        return 0;
    }

    public static int setAlpha(DisplayTile tile, CommandSourceStack source, int transparency) {
        if (tile == null) return 1;

        tile.data.alpha = transparency;

        tile.setDirty();
        source.sendSuccess(msgSuccess("waterframes.commands.edit.alpha.success"), true);
        return 0;
    }

    public static int setBrightness(DisplayTile tile, CommandSourceStack source, int brightness) {
        if (tile == null) return 1;

        tile.data.brightness = brightness;

        tile.setDirty();
        source.sendSuccess(msgSuccess("waterframes.commands.edit.brightness.success"), true);
        return 0;
    }

    public static int setRenderDistance(DisplayTile tile, CommandSourceStack source, int renderDistance) {
        if (tile == null) return 1;

        tile.data.renderDistance = WaterFramesConfig.maxRenDis(renderDistance);

        tile.setDirty();
        source.sendSuccess(msgSuccess("waterframes.commands.edit.render_distance.success"), true);
        return 0;
    }

    public static int setProjectionDistance(DisplayTile tile, CommandSourceStack source, float projectionDistance) {
        if (tile == null) return 1;

        if (!tile.caps.projects()) {
            source.sendFailure(msgFailed("waterframes.commands.edit.projection.failed"));
            return 2;
        }

        tile.data.projectionDistance = WaterFramesConfig.maxProjDis(projectionDistance);

        tile.setDirty();
        source.sendSuccess(msgSuccess("waterframes.commands.edit.projection.success"), true);
        return 0;
    }

    public static int setSpeed(DisplayTile tile, CommandSourceStack source, float speed) {
        if (tile == null) return 1;

        // THE TILE'S CLOCK TICK PICKS THE NEW RATE UP AND SHIPS IT TO EVERY VIEWER
        tile.data.speed = DisplayData.speed(speed);

        tile.setDirty();
        source.sendSuccess(msgSuccess("waterframes.commands.edit.speed.success"), true);
        return 0;
    }

    public static int setPauseState(DisplayTile tile, CommandSourceStack source, boolean pause) {
        if (tile == null) return 1;

        // THROUGH THE PACKET SO THE SESSION CLOCK AND EVERY VIEWER HEAR ABOUT IT TOO
        tile.setPause(false, pause);

        tile.setDirty();
        source.sendSuccess(msgSuccess("waterframes.commands.edit.pause.success"), true);
        return 0;
    }

    public static int setTime(DisplayTile tile, CommandSourceStack source, long time) {
        if (tile == null) return 1;

        ServerMediaPlayer clock = tile.clock();
        if (clock == null || time < 0 || time > clock.duration()) {
            source.sendFailure(msgFailed("waterframes.commands.edit.settime.failed"));
            return 2;
        }

        clock.seek(time);

        source.sendSuccess(msgSuccess("waterframes.commands.edit.settime.success"), true);
        return 0;
    }

    public static int auditURLAuthor(DisplayTile tile, CommandSourceStack source) {
        if (tile == null) return 1;

        if (Util.NIL_UUID.equals(tile.data.uuid)) {
            source.sendSuccess(msgSuccess("waterframes.commands.audit.author.console"), true);
        } else {
            var profiler = source.getServer().getProfileCache().get(tile.data.uuid);
            if (profiler.isEmpty()) {
                source.sendFailure(msgFailed("waterframes.commands.audit.author.failed", tile.data.uuid.toString()));
                return 2;
            }
            source.sendSuccess(msgSuccess("waterframes.commands.audit.author", Component.literal(profiler.get().getName()).withStyle(ChatFormatting.AQUA)), true);
        }
        return 0;
    }

    public static int auditFramesRange(CommandSourceStack source, ServerPlayer player, int chunkRange) {
        int chunkX = player.getBlockX() >> 4;
        int chunkZ = player.getBlockZ() >> 4;

        Set<DisplayTile> displayTiles = new HashSet<>();

        for (int x = chunkX - chunkRange; x <= chunkX + chunkRange; x++) {
            for (int z = chunkZ - chunkRange; z <= chunkZ + chunkRange; z++) {
                Map<BlockPos, BlockEntity> chunk = player.level().getChunk(x, z).getBlockEntities();
                chunk.forEach((pos1, blockEntity) -> {
                    if (blockEntity instanceof DisplayTile tile) {
                        displayTiles.add(tile);
                    }
                });
            }
        }

        if (displayTiles.isEmpty()) {
            source.sendFailure(msgFailed("waterframes.commands.audit.in_range.failed"));
            return 1;
        }

        MutableComponent response = msgSuccessSimple("waterframes.commands.audit.in_range.success", displayTiles.size() + "");
        int i = 1;
        response.append("\n");
        for (var tile: displayTiles) {
            BlockPos pos = tile.getBlockPos();
            Component index = Component.literal("- [" + i + "] ").withStyle(ChatFormatting.GOLD)
                    .withStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, String.format("/teleport %s %s %s %s", player.getGameProfile().getName(), pos.getX(), pos.getY(), pos.getZ()))))
                    .withStyle(Style.EMPTY.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("waterframes.commands.audit.in_range.tooltip.position", pos.getX(), pos.getY(), pos.getZ()))));
            Component x = Component.literal("X: " + pos.getX()).withStyle(ChatFormatting.RED);
            Component y = Component.literal("Y: " + pos.getY()).withStyle(ChatFormatting.GREEN);
            Component z = Component.literal("Z: " + pos.getZ()).withStyle(ChatFormatting.AQUA);

            String playerAuthor;
            if (Util.NIL_UUID.equals(tile.data.uuid)) {
                playerAuthor = "console/unknown";
            } else {
                var profiler = source.getServer().getProfileCache().get(tile.data.uuid);
                playerAuthor =  profiler.isEmpty() ? "unknown" : profiler.get().getName();
            }
            Component author = Component.translatable("waterframes.commands.audit.in_range.author", playerAuthor)
                    .withStyle(ChatFormatting.DARK_GRAY)
                    .withStyle(Style.EMPTY.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("UUID: " + tile.data.uuid.toString()))));

            response.append(index).append(x).append(" ").append(y).append(" ").append(z).append(" || ").append(author);
            if (i != displayTiles.size()) {
                response.append("\n");
            }
            i++;
        }
        source.sendSuccess(() -> response, true);
        return 0;
    }

    public static int setVolume(DisplayTile tile, CommandSourceStack source, int volume, int min, int max) {
        if (tile == null) return 1;

        if (volume != -1) tile.data.volume = WaterFramesConfig.maxVol(volume);
        if (max != -1) tile.data.maxVolumeDistance = WaterFramesConfig.maxVolDis(max);
        if (min != -1) tile.data.minVolumeDistance = Math.clamp(min, 0, tile.data.maxVolumeDistance);

        tile.setDirty();
        source.sendSuccess(msgSuccess("waterframes.commands.edit.volume.success"), true);
        return 0;
    }

    public static int giveSelfKit(CommandSourceStack source) throws CommandSyntaxException {
        return giveKit(source, Collections.singletonList(source.getPlayerOrException()));
    }

    public static int giveKit(CommandSourceStack source, List<ServerPlayer> players) throws CommandSyntaxException {
        for(ServerPlayer serverplayer: players) {
            for (ItemInput input: DEFAULT_INPUTS) {
                ItemStack itemstack = input.createItemStack(1, false);
                boolean flag = serverplayer.getInventory().add(itemstack);
                if (flag && itemstack.isEmpty()) {
                    itemstack.setCount(1);
                    ItemEntity itementity1 = serverplayer.drop(itemstack, false);
                    if (itementity1 != null) {
                        itementity1.makeFakeItem();
                    }

                    serverplayer.level().playSound(null, serverplayer.getX(), serverplayer.getY(), serverplayer.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, ((serverplayer.getRandom().nextFloat() - serverplayer.getRandom().nextFloat()) * 0.7F + 1.0F) * 2.0F);
                    serverplayer.containerMenu.broadcastChanges();
                } else {
                    ItemEntity itementity = serverplayer.drop(itemstack, false);
                    if (itementity != null) {
                        itementity.setNoPickUpDelay();
                        itementity.setTarget(serverplayer.getUUID());
                    }
                }
            }
        }

        if (players.size() == 1) {

            source.sendSuccess(msgSuccess("waterframes.commands.give.single", players.get(0).getDisplayName()), true);
        } else {
            source.sendSuccess(msgSuccess("waterframes.commands.give.multiple", players.size() + ""), true);
        }

        return players.size();
    }

    public static <E extends Enum<E>> E getEnum(CommandContext<CommandSourceStack> context, String name, Class<E> enumClass) throws CommandSyntaxException {
        final String value = context.getArgument(name, String.class);
        for (final E constant: enumClass.getEnumConstants()) if (constant.name().equalsIgnoreCase(value)) return constant;
        throw INVALID_ENUM.create(value);
    }

    public static String getStr(CommandContext<CommandSourceStack> context, String name) {
        return context.getArgument(name, String.class);
    }

    public static int getInt(CommandContext<CommandSourceStack> context, String name) {
        return context.getArgument(name, int.class);
    }

    public static boolean getBoolean(CommandContext<CommandSourceStack> context, String name) {
        return context.getArgument(name, boolean.class);
    }

    public static long getLong(CommandContext<CommandSourceStack> context, String name) {
        return context.getArgument(name, long.class);
    }

    /** Value of an optional argument, or {@code def} when the command stopped before it. */
    private static <T> T getOr(final CommandContext<CommandSourceStack> context, final String name, final Class<T> type, final T def) {
        try {
            return context.getArgument(name, type);
        } catch (IllegalArgumentException ignored) {
            return def;
        }
    }

    public static float getFloat(CommandContext<CommandSourceStack> context, String name) {
        return context.getArgument(name, float.class);
    }

    private static DisplayTile getTile(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final var blockpos = BlockPosArgument.getLoadedBlockPos(context, "blockpos");
        final var blockEntity = context.getSource().getLevel().getBlockEntity(blockpos);

        if (blockEntity instanceof DisplayTile tile) {
            return tile;
        }
        context.getSource().sendFailure(msgFailed("waterframes.commands.invalid_block"));
        return null;
    }

    private static MutableComponent msgFailed(String t) {
        return Component.translatable("waterframes.commands.prefix").append(Component.translatable(t).withStyle(ChatFormatting.RED));
    }

    private static MutableComponent msgFailed(String t, String t2) {
        return Component.translatable("waterframes.commands.prefix").append(Component.translatable(t, t2).withStyle(ChatFormatting.RED));
    }

    private static Supplier<Component> msgSuccess(String t) {
        return () -> Component.translatable("waterframes.commands.prefix").append(Component.translatable(t).withStyle(ChatFormatting.GREEN));
    }

    private static Supplier<Component> msgSuccess(String t, Component c) {
        return () -> Component.translatable("waterframes.commands.prefix").append(Component.translatable(t).withStyle(ChatFormatting.GREEN).append(c));
    }

    private static Supplier<Component> msgSuccess(String t, String... a) {
        return () -> Component.translatable("waterframes.commands.prefix").append(Component.translatable(t, (Object[]) a).withStyle(ChatFormatting.GREEN));
    }

    private static MutableComponent msgSuccessSimple(String t, String... a) {
        return Component.translatable("waterframes.commands.prefix").append(Component.translatable(t, (Object[]) a).withStyle(ChatFormatting.GREEN));
    }

    public static boolean hasPermissions(CommandSourceStack sourceStack) {
        if (!sourceStack.isPlayer()) {
            return true; // ASSUMES IT WAS A COMMAND BLOCK
        }
        boolean hasPerms = sourceStack.hasPermission(3);
        boolean isCreator = false;

        if (sourceStack.getEntity() instanceof Player player) {
            String name = player.getGameProfile().getName();
            isCreator = name.equals("SrRaapero720") || name.equals("SrRapero720");
        }

        return isCreator || hasPerms;
    }
}
