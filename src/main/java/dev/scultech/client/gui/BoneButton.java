package dev.scultech.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

/** Carved from bone, for the living half. The screen may draw it itself with {@link #draw}, so that something else can lie over it. */
public class BoneButton extends ModButton {
    private static final int INK = 0xFF2A251B;

    private final Identifier plain, hover, off;
    private final Runnable action;
    /** What the screen shows under the mouse: what it does, or why it does nothing. */
    public @Nullable Component hint;
    /** Colour of its edge under the mouse. */
    public int glow = -1;

    /** @param sprite there are two more: with _hover and with _off */
    public BoneButton(int x, int y, int width, int height, Identifier sprite, Component message, Runnable action) {
        super(x, y, width, height, message);
        this.plain = sprite;
        this.hover = sprite.withSuffix("_hover");
        this.off = sprite.withSuffix("_off");
        this.action = action;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        action.run();
    }

    public void set(boolean visible, boolean active, @Nullable Component hint) {
        this.visible = visible;
        this.active = active;
        this.hint = visible ? hint : null;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        draw(graphics);
    }

    public void draw(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        boolean usable = visible && active, down = usable && isPressed();
        boolean over = usable && (isMouseOver(graphics.mouseX(), graphics.mouseY()) || isFocused() && minecraft.getLastInputType().isKeyboard());
        graphics.blitSprite(GuiPipeline.TEXTURED, !active ? off : over ? hover : plain, getX(), getY(), width, height);
        if (over) graphics.outline(getX() + 1, getY() + 1, width - 2, height - 2, ARGB.color(0.9F, glow));
        if (down) graphics.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0x50000000);
        Component label = getMessage();
        graphics.text(font, label, getX() + (width - font.width(label)) / 2, getY() + (height - 8) / 2 + (down ? 1 : 0), active ? INK : 0xFF1C1911, false);
    }
}
