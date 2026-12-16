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
 * Menu behind the display screen: the slot of the display (index 0), then the player's inventory in the vanilla order,
 * its three rows (1 to 27) before the hotbar (28 to 36). The screen shows the display slot and the hotbar, a shift click
 * still reaches the rows.
 */
public class DisplayMenu extends AbstractContainerMenu {
    private static final int ROW_SIZE = 9;
    private static final int INVENTORY_ROWS = 3;
    /** Index of the display's slot in {@link #slots}. */
    public static final int DISPLAY_SLOT = 0;

    /** The display this menu edits, on the server and on the client. */
    public final DisplayTile tile;

    /** Client copy, built from the block position the server sent. Its display slot syncs into a container of its own. */
    public DisplayMenu(final int id, final Inventory inventory, final BlockPos pos) {
        // THE SERVER ONLY OPENS IT FROM A CLICK ON A DISPLAY THIS CLIENT SEES, SO THE TILE IS ALWAYS HERE
        this(id, inventory, inventory.player.level().getBlockEntity(pos) instanceof final DisplayTile found ? found : null, new SimpleContainer(1));
    }

    /** Server menu over the slot of the display itself. */
    public DisplayMenu(final int id, final Inventory inventory, final DisplayTile tile) {
        this(id, inventory, tile, tile);
    }

    private DisplayMenu(final int id, final Inventory inventory, final DisplayTile tile, final Container container) {
        super(WaterFrames.DISPLAY_MENU.get(), id);
        this.tile = Objects.requireNonNull(tile, "No display behind the menu");
        // THE TILE'S RULE ON BOTH SIDES, SO THE CLIENT PREDICTS WHAT THE SERVER TAKES. NO SCREEN COORDINATES: THE
        // ItemSlot ELEMENTS OF THE DOCUMENT PLACE EVERY SLOT
        this.addSlot(new Slot(container, 0, 0, 0) {
            @Override
            public boolean mayPlace(final ItemStack stack) {
                return stack.is(WaterFrames.DISPLAY_ITEMS);
            }

            @Override
            public int getMaxStackSize() {
                return DisplayTile.SLOT_LIMIT;
            }
        });
        for (int row = 0; row < INVENTORY_ROWS; row++) {
            for (int column = 0; column < ROW_SIZE; column++) this.addSlot(new Slot(inventory, ROW_SIZE + row * ROW_SIZE + column, 0, 0));
        }
        for (int column = 0; column < ROW_SIZE; column++) this.addSlot(new Slot(inventory, column, 0, 0));
    }

    @Override
    public ItemStack quickMoveStack(final Player player, final int index) {
        final Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        final ItemStack stack = slot.getItem();
        final ItemStack before = stack.copy();
        // THE DISPLAY SLOT EMPTIES INTO THE INVENTORY, HOTBAR FIRST, AND THE INVENTORY FILLS THE DISPLAY SLOT
        final boolean moved = index == DISPLAY_SLOT
                ? this.moveItemStackTo(stack, DISPLAY_SLOT + 1, this.slots.size(), true)
                : this.moveItemStackTo(stack, DISPLAY_SLOT, DISPLAY_SLOT + 1, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    // THE SCREEN ALSO EDITS THE DISPLAY: IT STAYS OPEN AS FAR AS THE CONTROLS REACH, NOT THE VANILLA REACH OF A CHEST
    @Override
    public boolean stillValid(final Player player) {
        return !this.tile.isRemoved() && (!(player instanceof final ServerPlayer server) || WaterFramesConfig.canControl(server, this.tile));
    }
}
