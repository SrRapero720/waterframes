package me.srrapero720.waterframes.neoforge;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.commands.WaterFramesCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** NeoForge entry of WaterFrames on both sides: boots the common code and wires its hooks to the NeoForge events. */
@Mod(WaterFrames.ID)
public final class WaterFramesNeoForge {

    public WaterFramesNeoForge() {
        WaterFrames.init();
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event -> WaterFramesCommand.register(event.getDispatcher()));
        // A SERVER LEVEL GOING AWAY TAKES ITS MEDIA SESSIONS WITH IT; THE TILES THEMSELVES MAY NEVER HEAR ABOUT IT
        NeoForge.EVENT_BUS.addListener(LevelEvent.Unload.class, event -> {
            if (event.getLevel() instanceof final Level level && !level.isClientSide) DisplayTile.close(level);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof final ServerPlayer player) WaterFramesConfig.sync(player);
        });
    }
}
