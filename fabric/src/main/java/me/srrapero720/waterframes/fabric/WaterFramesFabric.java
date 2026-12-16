package me.srrapero720.waterframes.fabric;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.common.block.DisplayBlock;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.commands.WaterFramesCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/** Fabric entry of WaterFrames on both sides: boots the common code and wires its hooks to the Fabric events. */
public final class WaterFramesFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        WaterFrames.init();
        UseBlockCallback.EVENT.register(DisplayBlock::sneakUse);
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> WaterFramesCommand.register(dispatcher));
        // A SERVER LEVEL GOING AWAY TAKES ITS MEDIA SESSIONS WITH IT; THE TILES THEMSELVES MAY NEVER HEAR ABOUT IT
        ServerWorldEvents.UNLOAD.register((server, level) -> DisplayTile.close(level));
        ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> WaterFramesConfig.sync(listener.player));
    }
}
