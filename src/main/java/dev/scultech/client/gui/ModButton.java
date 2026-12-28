package dev.scultech.client.gui;

import dev.scultech.SculTech;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jspecify.annotations.Nullable;

/** A button that shows that it was pressed, at once and whatever the server says later. Clicks sound like all buttons of the game. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public abstract class ModButton extends AbstractButton {
    /** So long at least, or nobody would see a quick click. */
    private static final long SHOWN = 120;
    /** The place and not the button: many screens make new buttons after a click. */
    private static @Nullable ScreenRectangle place;
    private static long since;
    private static boolean held;

    /** Not onRelease: the button may be gone by then. */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    static void released(ScreenEvent.MouseButtonReleased.Pre event) {
        held = false;
    }

    protected ModButton(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    private void pressed() {
        place = getRectangle();
        since = Util.getMillis();
    }

    /** Held down, or clicked a moment ago. */
    protected final boolean isPressed() {
        if (place == null || !place.equals(getRectangle())) return false;
        Minecraft minecraft = Minecraft.getInstance();
        if (Util.getMillis() - since < SHOWN) return true;
        if (!held) place = null;
        return place != null && isMouseOver(minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()), minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()));
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        pressed();
        held = true;
        super.onClick(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (isActive() && event.isSelection()) {
            pressed();
            held = false;
        }
        return super.keyPressed(event);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
