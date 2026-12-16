package me.srrapero720.waterframes.neoforge;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.common.block.DisplayBlock;
import me.srrapero720.waterframes.common.block.data.DisplayCaps;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.commands.WaterFramesCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/** NeoForge entry of WaterFrames on both sides: boots the common code and wires its hooks to the NeoForge events. */
@Mod(WaterFrames.ID)
public final class WaterFramesNeoForge {

    public WaterFramesNeoForge(final IEventBus bus) {
        WaterFrames.init();
        // PIPES OF OTHER MODS ASK FOR THE CAPABILITY, VANILLA HOPPERS TAKE THE CONTAINER OF THE TILE ITSELF
        bus.addListener(RegisterCapabilitiesEvent.class, event -> {
            for (final DisplayCaps caps: DisplayCaps.values()) event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, WaterFrames.tileType(caps), (tile, side) -> new InvWrapper(tile));
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            final InteractionResult result = DisplayBlock.sneakUse(event.getEntity(), event.getLevel(), event.getHand(), event.getHitVec());
            if (result == InteractionResult.PASS) return;
            event.setCanceled(true);
            event.setCancellationResult(result);
        });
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
