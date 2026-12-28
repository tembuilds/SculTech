package dev.scultech.client.machine;

import dev.scultech.SculTech;
import dev.scultech.client.gui.ModContainerScreen;
import dev.scultech.machine.MachineMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** Dark iron panel (painted by tools/MachinePanel) with an amber energy tube on the right. Moving parts lie in the same picture from x = 176 on. */
abstract class MachineScreen<T extends MachineMenu> extends ModContainerScreen<T> {
    static final int COPPER = 0xFFEBA673, GREY = 0xFF9AA6AF, AMBER = 0xFFFFB23E, DIM = 0xFF5C6671;
    private static final int TUBE_X = 153, TUBE_Y = 24, TUBE_W = 10, TUBE_H = 52;

    /** Of the title and of the plain text. */
    int titleColour = COPPER, plainColour = GREY;
    private final Identifier background;

    MachineScreen(T menu, Inventory inventory, Component title, String name) {
        super(menu, inventory, title, 176, 176);
        background = SculTech.id("textures/gui/container/" + name + ".png");
    }

    abstract int energy();

    abstract int capacity();

    /** What the tube on the right says under the mouse. */
    Component[] tubeTip() {
        return new Component[] {Component.translatable("gui.scultech.energy", number(energy()), number(capacity()))};
    }

    /** Everything between background and slots. x and y are the panel's corner. */
    abstract void drawMachine(GuiGraphicsExtractor graphics, int x, int y);

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        part(graphics, 0, 0, 0, 0, imageWidth, imageHeight);
        tube(graphics, TUBE_X, TUBE_Y, 176, 16, TUBE_W, TUBE_H, (float) energy() / capacity());
        drawMachine(graphics, leftPos, topPos);
    }

    /** A piece of the picture at u, v, drawn at x, y of the panel. */
    final void part(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height) {
        graphics.blit(GuiPipeline.TEXTURED, background, leftPos + x, topPos + y, u, v, width, height, 256, 256);
    }

    /** Fills from below. */
    final void tube(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height, float share) {
        int filled = share <= 0 ? 0 : Math.clamp(Math.round(height * share), 1, height);
        if (filled > 0) part(graphics, x, y + height - filled, u, v + height - filled, width, filled);
    }

    /** Lines appear while the mouse is over this part of the panel. */
    final void tip(GuiGraphicsExtractor graphics, int x, int y, int width, int height, Component... lines) {
        if (isHovering(x, y, width, height, graphics.mouseX(), graphics.mouseY())) {
            graphics.setComponentTooltipForNextFrame(font, List.of(lines), graphics.mouseX(), graphics.mouseY());
        }
    }

    static String number(int value) {
        return String.format(java.util.Locale.ROOT, "%,d", value);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        tip(graphics, TUBE_X, TUBE_Y, TUBE_W, TUBE_H, tubeTip());
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, title, 10, 6, titleColour, true);
        graphics.text(font, playerInventoryTitle, inventoryLabelX, MachineMenu.INVENTORY_Y - 10, plainColour, true);
    }
}
