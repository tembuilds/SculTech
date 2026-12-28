package dev.scultech.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.client.input.InputWithModifiers;

/** Dark iron with a copper edge, for the machines. Sinks in when it is pressed. */
public class IronButton extends ModButton {
    /** Something else than the words, drawn in the space of the button. */
    public interface Picture {
        void draw(GuiGraphicsExtractor graphics, int x, int y);
    }

    private final Runnable action;
    private final @Nullable Picture picture;
    /** Chosen: the lamp behind it is on. */
    public boolean lit;

    public IronButton(int x, int y, int width, int height, Component message, @Nullable Picture picture, Runnable action) {
        super(x, y, width, height, message);
        this.picture = picture;
        this.action = action;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        action.run();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        int x = getX(), y = getY(), right = getRight(), bottom = getBottom();
        boolean down = active && isPressed(), over = active && isHighlighted();
        int face = !active ? 0xFF1B1F24 : down ? 0xFF22272D : over ? 0xFF4A5460 : lit ? 0xFF4A3418 : 0xFF343B44;
        int bright = !active ? 0xFF2A2F36 : lit ? 0xFFB8691B : 0xFF6B7682, dark = 0xFF12151A;
        graphics.fill(x, y, right, bottom, over || lit ? 0xFFEBA673 : 0xFF07080A);
        graphics.fill(x + 1, y + 1, right - 1, bottom - 1, down ? dark : bright);
        graphics.fill(x + 2, y + 2, right - 1, bottom - 1, down ? bright : dark);
        graphics.fill(x + 2, y + 2, right - 2, bottom - 2, face);
        int sink = down ? 1 : 0;
        if (picture != null) {
            picture.draw(graphics, x, y + sink);
            if (!active) graphics.fill(x + 2, y + 2, right - 2, bottom - 2, 0xA01B1F24);
            return;
        }
        Font font = Minecraft.getInstance().font;
        Component label = getMessage();
        int room = getWidth() - 4, wide = Math.min(room, font.width(label));
        graphics.text(font, font.width(label) <= room ? label.getVisualOrderText() : ComponentRenderUtils.clipText(label, font, room),
                x + (getWidth() - wide + 1) / 2, y + (getHeight() - 8) / 2 + sink, !active ? 0xFF5C6671 : lit || over ? 0xFFFFE08A : 0xFFD8DEE4, active);
    }
}
