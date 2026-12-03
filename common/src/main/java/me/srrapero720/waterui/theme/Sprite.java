package me.srrapero720.waterui.theme;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** A sprite of the GUI, drawn without the sprite atlas this Minecraft version does not have yet. */
public record Sprite(ResourceLocation sprite) implements Drawable {
    // THE SHEETS HOLD 200x20 FRAMES; VANILLA SLICES THEM WITH A 20x4 BORDER
    private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");
    private static final ResourceLocation SLIDER = new ResourceLocation("textures/gui/slider.png");
    private static final int FRAME_WIDTH = 200;
    private static final int FRAME_HEIGHT = 20;
    private static final int SLICE_WIDTH = 20;
    private static final int SLICE_HEIGHT = 4;
    // TEXTURE OF EVERY SPRITE THE GAME DOES NOT NAME, RESOLVED ONCE; RENDER THREAD ONLY
    private static final Map<ResourceLocation, ResourceLocation> TEXTURES = new HashMap<>();

    /** Sprite shipped by the game itself, e.g. {@code widget/button}. */
    public static Sprite vanilla(String path) {
        return new Sprite(new ResourceLocation(path));
    }

    /** Sprite from any namespace, e.g. {@code mymod:widget/button} or a bare path defaulting to minecraft. */
    public static Sprite of(String path) {
        return new Sprite(new ResourceLocation(path));
    }

    @Override
    public void draw(GuiGraphics graphics, int x, int y, int width, int height) {
        // THE SPRITES THE GAME NAMES IN LATER VERSIONS ARE CUT FROM ITS OLD WIDGET SHEETS OR PAINTED THE WAY ITS OWN WIDGETS
        // PAINT THEM; ANY OTHER ONE IS THE TEXTURE textures/gui/sprites/<path>.png OF ITS NAMESPACE, STRETCHED OVER THE BOX
        final String name = ResourceLocation.DEFAULT_NAMESPACE.equals(this.sprite.getNamespace()) ? this.sprite.getPath() : "";
        switch (name) {
            case "widget/button_disabled" -> this.frame(graphics, WIDGETS, 46, x, y, width, height);
            case "widget/button" -> this.frame(graphics, WIDGETS, 66, x, y, width, height);
            case "widget/button_highlighted" -> this.frame(graphics, WIDGETS, 86, x, y, width, height);
            case "widget/slider" -> this.frame(graphics, SLIDER, 0, x, y, width, height);
            case "widget/slider_highlighted" -> this.frame(graphics, SLIDER, 20, x, y, width, height);
            case "widget/slider_handle" -> this.frame(graphics, SLIDER, 40, x, y, width, height);
            case "widget/slider_handle_highlighted" -> this.frame(graphics, SLIDER, 60, x, y, width, height);
            // THE GAME PAINTS THESE WITH PLAIN COLOURS ON THIS VERSION: A BORDERED BLACK BOX, A BLACK TRACK, A GREY THUMB
            case "widget/text_field", "widget/text_field_highlighted" -> {
                graphics.fill(x, y, x + width, y + height, name.endsWith("highlighted") ? 0xFFFFFFFF : 0xFFA0A0A0);
                graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xFF000000);
            }
            case "widget/scroller_background" -> graphics.fill(x, y, x + width, y + height, 0xFF000000);
            case "widget/scroller" -> {
                graphics.fill(x, y, x + width, y + height, 0xFF808080);
                graphics.fill(x, y, x + width - 1, y + height - 1, 0xFFC0C0C0);
            }
            default -> graphics.blit(TEXTURES.computeIfAbsent(this.sprite, id -> new ResourceLocation(id.getNamespace(), "textures/gui/sprites/" + id.getPath() + ".png")),
                    x, y, 0, 0, width, height, width, height);
        }
    }

    // ONE NINE-SLICED FRAME OF A WIDGET SHEET, FOUND BY ITS ROW
    private void frame(final GuiGraphics graphics, final ResourceLocation sheet, final int row, final int x, final int y, final int width, final int height) {
        graphics.blitNineSliced(sheet, x, y, width, height, SLICE_WIDTH, SLICE_HEIGHT, FRAME_WIDTH, FRAME_HEIGHT, 0, row);
    }
}
