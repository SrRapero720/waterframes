package me.srrapero720.waterui.screen;

import com.mojang.datafixers.util.Pair;
import me.srrapero720.waterui.core.Element;
import me.srrapero720.waterui.widget.ItemIcon;
import me.srrapero720.waterui.widget.ItemSlot;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * A {@link WaterScreen} over a vanilla menu, the container screen type: its {@link ItemSlot}s are real slots of
 * {@link #getMenu()} and every click on them goes to the server the vanilla way (pick up, split, shift move, drag
 * spread, double click collect, number key swap, drop, creative clone). The host registers its constructor in
 * {@code MenuScreens} for its {@code MenuType}, so the screen opens when the server opens the menu.
 */
public abstract class WaterContainerScreen<M extends AbstractContainerMenu> extends WaterScreen implements MenuAccess<M> {
    // VANILLA'S WINDOW FOR A DOUBLE CLICK THAT COLLECTS EVERY STACK OF THE SAME ITEM
    private static final long DOUBLE_CLICK_MS = 250;
    // SLOT ID OF A CLICK ON NO SLOT, AND OF ONE OUTSIDE THE SCREEN, WHICH THROWS THE CARRIED STACK
    private static final int NO_SLOT = -1;
    private static final int OUTSIDE = -999;
    private static final int OFFHAND_BUTTON = 40;
    private static final int HOTBAR_SIZE = 9;
    private static final int QUICK_CRAFT_COVER = 0x80_FF_FF_FF;

    protected final M menu;
    protected final Inventory inventory;
    // SLOT UNDER THE CURSOR THIS FRAME, READ BY THE KEYS
    private Slot hoveredSlot;
    // BUTTON OF THE PRESS THE SLOTS TOOK: ITS DRAG AND ITS RELEASE STAY THEIRS, -1 WHILE THE WIDGETS OWN THE POINTER
    private int slotButton = -1;

    // QUICK CRAFT: DRAGGING A CARRIED STACK SPREADS IT OVER EVERY SLOT THE CURSOR CROSSES
    private final Set<Slot> quickCraftSlots = new LinkedHashSet<>();
    private boolean quickCrafting;
    private int quickCraftType;
    private int quickCraftButton;
    private int quickCraftRemainder;
    private boolean skipNextRelease;
    private Slot lastClickSlot;
    private long lastClickTime;
    private int lastClickButton;
    private boolean doubleClick;
    private ItemStack lastQuickMoved = ItemStack.EMPTY;

    protected WaterContainerScreen(final ResourceLocation id, final int width, final int height, final M menu, final Inventory inventory, final Component title) {
        super(id, title, width, height);
        this.menu = menu;
        this.inventory = inventory;
    }

    @Override
    public M getMenu() {
        return this.menu;
    }

    /** Sends a click on a slot to the server, which applies it and syncs the menu back; {@code slot} null uses {@code id}. */
    protected void slotClicked(final Slot slot, final int id, final int button, final ClickType type) {
        this.minecraft.gameMode.handleInventoryMouseClick(this.menu.containerId, slot != null ? slot.index : id, button, type, this.minecraft.player);
    }

    /** Paints a slot at a screen position the vanilla way: item, count, durability, empty slot icon and drag previews. */
    public void paintSlot(final GuiGraphics graphics, final Slot slot, final int x, final int y) {
        // A SLOT UNDER A SPREAD PREVIEWS WHAT IT WILL HOLD, CAPPED (IN YELLOW) AT WHAT IT FITS
        ItemStack stack = slot.getItem();
        final ItemStack carried = this.menu.getCarried();
        String count = null;
        boolean covered = false;
        if (this.quickCrafting && this.quickCraftSlots.contains(slot) && !carried.isEmpty()) {
            // A DRAG OVER ONE SLOT ONLY IS STILL A PLAIN CLICK, THE CURSOR SHOWS THE STACK
            if (this.quickCraftSlots.size() == 1) return;
            if (AbstractContainerMenu.canItemQuickReplace(slot, carried, true) && this.menu.canDragTo(slot)) {
                covered = true;
                final int max = Math.min(carried.getMaxStackSize(), slot.getMaxStackSize(carried));
                int placed = AbstractContainerMenu.getQuickCraftPlaceCount(this.quickCraftSlots, this.quickCraftType, carried) + stack.getCount();
                if (placed > max) {
                    placed = max;
                    count = ChatFormatting.YELLOW.toString() + max;
                }
                stack = carried.copyWithCount(placed);
            } else {
                this.quickCraftSlots.remove(slot);
                this.recalculateQuickCraft();
            }
        }

        // AN EMPTY SLOT SHOWS ITS SILHOUETTE (ARMOR, OFFHAND) IN PLACE OF ANY ITEM
        if (stack.isEmpty()) {
            final Pair<ResourceLocation, ResourceLocation> icon = slot.getNoItemIcon();
            if (icon != null) {
                graphics.blit(x, y, 0, ItemIcon.ITEM_SIZE, ItemIcon.ITEM_SIZE, this.minecraft.getTextureAtlas(icon.getFirst()).apply(icon.getSecond()));
                return;
            }
        }
        if (covered) graphics.fill(x, y, x + ItemIcon.ITEM_SIZE, y + ItemIcon.ITEM_SIZE, QUICK_CRAFT_COVER);
        graphics.pose().pushPose();
        graphics.pose().translate(0f, 0f, ItemIcon.ITEM_SINK);
        if (slot.isFake()) graphics.renderFakeItem(stack, x, y, slot.index);
        else graphics.renderItem(stack, x, y, slot.index);
        graphics.renderItemDecorations(this.font, stack, x, y, count);
        graphics.pose().popPose();
    }

    @Override
    public void render(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partial) {
        this.hoveredSlot = this.slotAt(mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partial);

        // THE CARRIED STACK FOLLOWS THE CURSOR OVER EVERY LAYER, ELSE THE HOVERED ITEM SHOWS ITS TOOLTIP
        final ItemStack carried = this.menu.getCarried();
        if (!carried.isEmpty()) {
            ItemStack shown = carried;
            String count = null;
            if (this.quickCrafting && this.quickCraftSlots.size() > 1) {
                shown = carried.copyWithCount(this.quickCraftRemainder);
                if (shown.isEmpty()) count = ChatFormatting.YELLOW + "0";
            }
            final int half = ItemIcon.ITEM_SIZE / 2;
            graphics.pose().pushPose();
            graphics.pose().translate(0f, 0f, this.floatDepth());
            graphics.renderItem(shown, mouseX - half, mouseY - half);
            graphics.renderItemDecorations(this.font, shown, mouseX - half, mouseY - half, count);
            graphics.pose().popPose();
        } else if (this.hoveredSlot != null && this.hoveredSlot.hasItem()) {
            final ItemStack stack = this.hoveredSlot.getItem();
            graphics.renderTooltip(this.font, getTooltipFromItem(this.minecraft, stack), stack.getTooltipImage(), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(final double mouseX, final double mouseY, final int button) {
        // WIDGETS FIRST, AND A DIALOG OR POPUP KEEPS EVERY PRESS FROM THE SLOTS UNDER IT
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (this.topDialog() != null || this.popup() != null) return false;

        final boolean clone = this.minecraft.options.keyPickItem.matchesMouse(button) && this.minecraft.gameMode.hasInfiniteItems();
        final Slot slot = this.slotAt(mouseX, mouseY);
        final long now = Util.getMillis();
        this.doubleClick = this.lastClickSlot == slot && now - this.lastClickTime < DOUBLE_CLICK_MS && this.lastClickButton == button;
        this.skipNextRelease = false;
        if (button != 0 && button != 1 && !clone) {
            this.swap(mapping -> mapping.matchesMouse(button));
        } else {
            final int id = this.outside(mouseX, mouseY) ? OUTSIDE : slot != null ? slot.index : NO_SLOT;
            if (id != NO_SLOT && !this.quickCrafting) {
                if (this.menu.getCarried().isEmpty()) {
                    // AN EMPTY HAND ACTS ON PRESS: PICK UP, SHIFT MOVE, CLONE OR THROW, AND ITS RELEASE IS SKIPPED
                    if (clone) {
                        this.slotClicked(slot, id, button, ClickType.CLONE);
                    } else {
                        final boolean shift = id != OUTSIDE && hasShiftDown();
                        if (shift) this.lastQuickMoved = slot.hasItem() ? slot.getItem().copy() : ItemStack.EMPTY;
                        this.slotClicked(slot, id, button, shift ? ClickType.QUICK_MOVE : id == OUTSIDE ? ClickType.THROW : ClickType.PICKUP);
                    }
                    this.skipNextRelease = true;
                } else {
                    // A FULL HAND WAITS FOR THE RELEASE: A DRAG ON THE WAY SPREADS THE STACK
                    this.quickCrafting = true;
                    this.quickCraftButton = button;
                    this.quickCraftSlots.clear();
                    // LEFT SPLITS EVENLY, RIGHT PLACES ONE EACH, A CREATIVE PICK BUTTON FILLS EVERY SLOT
                    this.quickCraftType = button == 0 ? 0 : button == 1 ? 1 : 2;
                }
            }
        }
        this.lastClickSlot = slot;
        this.lastClickTime = now;
        this.lastClickButton = button;
        this.slotButton = button;
        return true;
    }

    @Override
    public boolean mouseDragged(final double mouseX, final double mouseY, final int button, final double dragX, final double dragY) {
        if (button != this.slotButton) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        final Slot slot = this.slotAt(mouseX, mouseY);
        final ItemStack carried = this.menu.getCarried();
        if (this.quickCrafting && slot != null && !carried.isEmpty()
                && (carried.getCount() > this.quickCraftSlots.size() || this.quickCraftType == 2)
                && AbstractContainerMenu.canItemQuickReplace(slot, carried, true)
                && slot.mayPlace(carried)
                && this.menu.canDragTo(slot)) {
            this.quickCraftSlots.add(slot);
            this.recalculateQuickCraft();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(final double mouseX, final double mouseY, final int button) {
        if (button != this.slotButton) return super.mouseReleased(mouseX, mouseY, button);
        this.slotButton = -1;
        final Slot slot = this.slotAt(mouseX, mouseY);
        final int id = this.outside(mouseX, mouseY) ? OUTSIDE : slot != null ? slot.index : NO_SLOT;

        // DOUBLE CLICK: COLLECTS EVERY STACK OF THE ITEM INTO THE HAND, OR WITH SHIFT MOVES THEM ALL ACROSS
        if (this.doubleClick && slot != null && button == 0 && this.menu.canTakeItemForPickAll(ItemStack.EMPTY, slot)) {
            if (hasShiftDown()) {
                if (!this.lastQuickMoved.isEmpty()) {
                    for (final Slot other: this.menu.slots) {
                        if (other.mayPickup(this.minecraft.player) && other.hasItem() && other.container == slot.container
                                && AbstractContainerMenu.canItemQuickReplace(other, this.lastQuickMoved, true)) this.slotClicked(other, other.index, button, ClickType.QUICK_MOVE);
                    }
                }
            } else {
                this.slotClicked(slot, id, button, ClickType.PICKUP_ALL);
            }
            this.doubleClick = false;
            this.lastClickTime = 0;
        } else {
            // ANOTHER BUTTON RELEASED MID DRAG CANCELS THE SPREAD
            if (this.quickCrafting && this.quickCraftButton != button) {
                this.quickCrafting = false;
                this.quickCraftSlots.clear();
                this.skipNextRelease = true;
                return true;
            }
            if (this.skipNextRelease) {
                this.skipNextRelease = false;
                return true;
            }
            if (this.quickCrafting && !this.quickCraftSlots.isEmpty()) {
                this.slotClicked(null, OUTSIDE, AbstractContainerMenu.getQuickcraftMask(0, this.quickCraftType), ClickType.QUICK_CRAFT);
                for (final Slot target: this.quickCraftSlots) this.slotClicked(target, target.index, AbstractContainerMenu.getQuickcraftMask(1, this.quickCraftType), ClickType.QUICK_CRAFT);
                this.slotClicked(null, OUTSIDE, AbstractContainerMenu.getQuickcraftMask(2, this.quickCraftType), ClickType.QUICK_CRAFT);
            } else if (!this.menu.getCarried().isEmpty()) {
                if (this.minecraft.options.keyPickItem.matchesMouse(button)) {
                    this.slotClicked(slot, id, button, ClickType.CLONE);
                } else {
                    final boolean shift = id != OUTSIDE && hasShiftDown();
                    if (shift) this.lastQuickMoved = slot != null && slot.hasItem() ? slot.getItem().copy() : ItemStack.EMPTY;
                    this.slotClicked(slot, id, button, shift ? ClickType.QUICK_MOVE : ClickType.PICKUP);
                }
            }
        }
        if (this.menu.getCarried().isEmpty()) this.lastClickTime = 0;
        this.quickCrafting = false;
        return true;
    }

    @Override
    public boolean keyPressed(final int key, final int scan, final int modifiers) {
        if (super.keyPressed(key, scan, modifiers)) return true;
        // A FOCUSED FIELD OWNS THE KEYBOARD, A DIALOG OR A POPUP OWNS THE SCREEN
        if (this.focused() != null || this.topDialog() != null || this.popup() != null) return false;
        if (this.minecraft.options.keyInventory.matches(key, scan)) {
            this.onClose();
            return true;
        }
        if (this.swap(mapping -> mapping.matches(key, scan))) return true;
        if (this.hoveredSlot == null || !this.hoveredSlot.hasItem()) return false;
        if (this.minecraft.options.keyPickItem.matches(key, scan)) {
            this.slotClicked(this.hoveredSlot, this.hoveredSlot.index, 0, ClickType.CLONE);
            return true;
        }
        if (this.minecraft.options.keyDrop.matches(key, scan)) {
            this.slotClicked(this.hoveredSlot, this.hoveredSlot.index, hasControlDown() ? 1 : 0, ClickType.THROW);
            return true;
        }
        return false;
    }

    // THE SERVER LEAVES THE MENU OPEN FOR A DEAD PLAYER, THE SCREEN CLOSES IT
    @Override
    public void tick() {
        super.tick();
        if (!this.minecraft.player.isAlive() || this.minecraft.player.isRemoved()) this.minecraft.player.closeContainer();
    }

    // TELLS THE SERVER THE MENU CLOSED, WHICH ALSO CLOSES THE SCREEN
    @Override
    public void onClose() {
        this.minecraft.player.closeContainer();
    }

    @Override
    public void removed() {
        if (this.minecraft.player != null) this.menu.removed(this.minecraft.player);
        super.removed();
    }

    // UTILITY

    // SLOT OF THE ItemSlot UNDER THE CURSOR ON THE LAYER THAT OWNS THE POINTER
    private Slot slotAt(final double mouseX, final double mouseY) {
        final Element hovered = this.hovered(mouseX, mouseY);
        return hovered instanceof final ItemSlot item && item.enabled ? item.slot(this.menu) : null;
    }

    // OUTSIDE THE ROOT PANEL AND EVERY ELEMENT AROUND IT, WHERE VANILLA THROWS THE CARRIED STACK
    private boolean outside(final double mouseX, final double mouseY) {
        return this.topDialog() == null && !this.root.hovered(mouseX, mouseY) && this.hovered(mouseX, mouseY) == null;
    }

    // NUMBER KEYS AND THE OFFHAND KEY SWAP THE HOVERED SLOT WITH THAT HOTBAR SLOT OR THE OFFHAND
    private boolean swap(final Predicate<KeyMapping> pressed) {
        if (!this.menu.getCarried().isEmpty() || this.hoveredSlot == null) return false;
        if (pressed.test(this.minecraft.options.keySwapOffhand)) {
            this.slotClicked(this.hoveredSlot, this.hoveredSlot.index, OFFHAND_BUTTON, ClickType.SWAP);
            return true;
        }
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            if (!pressed.test(this.minecraft.options.keyHotbarSlots[i])) continue;
            this.slotClicked(this.hoveredSlot, this.hoveredSlot.index, i, ClickType.SWAP);
            return true;
        }
        return false;
    }

    // WHAT THE CURSOR STILL CARRIES ONCE THE SPREAD FILLS EVERY DRAGGED SLOT
    private void recalculateQuickCraft() {
        final ItemStack carried = this.menu.getCarried();
        if (carried.isEmpty() || !this.quickCrafting) return;
        if (this.quickCraftType == 2) {
            this.quickCraftRemainder = carried.getMaxStackSize();
            return;
        }
        this.quickCraftRemainder = carried.getCount();
        for (final Slot slot: this.quickCraftSlots) {
            final int present = slot.getItem().getCount();
            final int max = Math.min(carried.getMaxStackSize(), slot.getMaxStackSize(carried));
            final int placed = Math.min(AbstractContainerMenu.getQuickCraftPlaceCount(this.quickCraftSlots, this.quickCraftType, carried) + present, max);
            this.quickCraftRemainder -= placed - present;
        }
    }
}
