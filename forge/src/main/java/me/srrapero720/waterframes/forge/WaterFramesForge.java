package me.srrapero720.waterframes.forge;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.commands.WaterFramesCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Forge entry of WaterFrames on both sides: boots the common code and wires its hooks to the Forge events. */
@Mod(WaterFrames.ID)
public final class WaterFramesForge {

    public WaterFramesForge(final FMLJavaModLoadingContext context) {
        WaterFrames.init();
        MinecraftForge.EVENT_BUS.addListener((final RegisterCommandsEvent event) -> WaterFramesCommand.register(event.getDispatcher()));
        // A SERVER LEVEL GOING AWAY TAKES ITS MEDIA SESSIONS WITH IT; THE TILES THEMSELVES MAY NEVER HEAR ABOUT IT
        MinecraftForge.EVENT_BUS.addListener((final LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof final Level level && !level.isClientSide) DisplayTile.close(level);
        });
        MinecraftForge.EVENT_BUS.addListener((final PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof final ServerPlayer player) WaterFramesConfig.sync(player);
        });

        // FORGE HAS NO CLIENT-ONLY @Mod ENTRY ON THIS VERSION: THE DIST IS ASKED ONCE, RIGHT HERE, AND THE CLIENT WIRING
        // LIVES IN ITS OWN CLASS, WHICH A DEDICATED SERVER THEREFORE NEVER LOADS
        if (FMLEnvironment.dist == Dist.CLIENT) WaterFramesForgeClient.init(context.getModEventBus());
    }
}
