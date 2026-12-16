package me.srrapero720.waterui.widget;

import me.srrapero720.waterui.core.Element;
import me.srrapero720.waterui.screen.WaterContainerScreen;
import me.srrapero720.waterui.theme.Face;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import java.util.List;

import static me.srrapero720.waterui.WaterUI.LOGGER;

/**
 * A real slot of the menu a {@link WaterContainerScreen} edits: the item with its count and durability, the drag
 * previews and the hover highlight, every click handled the vanilla way. In any other screen it is an empty frame.
 */
public class ItemSlot extends Element {
    private static final Marker IT = MarkerManager.getMarker(ItemSlot.class.getSimpleName());

    private int slot = -1;
    private boolean slotWarned;

    public ItemSlot() {
        this.face = Face.NESTED;
        // VANILLA'S 18px CELL: THE 16px ITEM INSIDE A ONE PIXEL FRAME
        this.padding(0);
    }

    /** Binds this element to the slot of the menu at this index of {@code menu.slots}. */
    public ItemSlot slot(final int index) {
        this.slot = index;
        return this;
    }

    /** Index of the bound slot in {@code menu.slots}, -1 when unbound. */
    public int slot() {
        return this.slot;
    }

    /** The bound slot of the menu, or null when the index points nowhere or the slot is turned off. */
    public Slot slot(final AbstractContainerMenu menu) {
        if (this.slot < 0 || this.slot >= menu.slots.size()) {
            if (!this.slotWarned) {
                this.slotWarned = true;
                LOGGER.error(IT, "ItemSlot {} points at slot {} of a menu with {} slots", this.id(), this.slot, menu.slots.size());
            }
            return null;
        }
        final Slot bound = menu.slots.get(this.slot);
        return bound.isActive() ? bound : null;
    }

    // THE SCREEN PAINTS THE TOOLTIP OF THE ITEM, SO THE ELEMENT'S OWN ONLY SHOWS OVER AN EMPTY SLOT
    @Override
    public List<Component> tooltip() {
        final Slot bound = Minecraft.getInstance().screen instanceof final WaterContainerScreen<?> screen ? this.slot(screen.getMenu()) : null;
        return bound != null && bound.hasItem() ? null : super.tooltip();
    }

    @Override
    protected int prefContentWidth(final int available) {
        return ItemIcon.ITEM_SIZE;
    }

    @Override
    protected int prefContentHeight(final int width, final int available) {
        return ItemIcon.ITEM_SIZE;
    }

    @Override
    protected void draw(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partial) {
        if (!(Minecraft.getInstance().screen instanceof final WaterContainerScreen<?> screen)) return;
        final Slot bound = this.slot(screen.getMenu());
        if (bound == null) return;
        screen.paintSlot(graphics, bound, this.contentX(), this.contentY());
        if (this.hovering && bound.isHighlightable()) AbstractContainerScreen.renderSlotHighlight(graphics, this.contentX(), this.contentY(), 0);
    }
}
