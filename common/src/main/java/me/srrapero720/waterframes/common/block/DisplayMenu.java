package me.srrapero720.waterframes.common.block;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/**
 * Menu behind the display screen. Its one slot mirrors the slot of the display so the screen shows what it holds,
 * but no click moves it: items go in and out by sneaking on the block ({@link DisplayBlock#sneakUse}).
 */
public class DisplayMenu extends AbstractContainerMenu {
    /** Index of the display's slot in {@link #slots}. */
    public static final int DISPLAY_SLOT = 0;

    /** The display this menu edits, on the server and on the client. */
    public final DisplayTile tile;

    /** Client copy, built from the block position the server sent. Its slot syncs into a container of its own. */
    public DisplayMenu(final int id, final Inventory inventory, final BlockPos pos) {
        // THE SERVER ONLY OPENS IT FROM A CLICK ON A DISPLAY THIS CLIENT SEES, SO THE TILE IS ALWAYS HERE
        this(id, inventory.player.level().getBlockEntity(pos) instanceof final DisplayTile found ? found : null, new SimpleContainer(1));
    }

    /** Server menu over the slot of the display itself. */
    public DisplayMenu(final int id, final DisplayTile tile) {
        this(id, tile, tile);
    }

    private DisplayMenu(final int id, final DisplayTile tile, final Container container) {
        super(WaterFrames.DISPLAY_MENU.get(), id);
        this.tile = Objects.requireNonNull(tile, "No display behind the menu");
        // READ ONLY ON BOTH SIDES, SO NEITHER THE SERVER NOR THE CLIENT PREDICTION EVER MOVES IT. NO SCREEN COORDINATES:
        // THE ItemSlot OF THE DOCUMENT PLACES IT
        this.addSlot(new Slot(container, 0, 0, 0) {
            @Override
            public boolean mayPlace(final ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(final Player player) {
                return false;
            }

            @Override
            public boolean isHighlightable() {
                return false;
            }
        });
    }

    // NOTHING TO MOVE: THE ONLY SLOT IS READ ONLY
    @Override
    public ItemStack quickMoveStack(final Player player, final int index) {
        return ItemStack.EMPTY;
    }

    // THE SCREEN ALSO EDITS THE DISPLAY: IT STAYS OPEN AS FAR AS THE CONTROLS REACH, NOT THE VANILLA REACH OF A CHEST
    @Override
    public boolean stillValid(final Player player) {
        return !this.tile.isRemoved() && (!(player instanceof final ServerPlayer server) || WaterFramesConfig.canControl(server, this.tile));
    }
}
