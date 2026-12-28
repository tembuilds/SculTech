package dev.scultech.client.logistics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;

/** A list in a dark window, with a thin scrollbar of bone. */
abstract class SculkList<E extends ObjectSelectionList.Entry<E>> extends ObjectSelectionList<E> {
    SculkList(Minecraft minecraft, int x, int y, int width, int height, int row) {
        super(minecraft, width, height, y, row);
        setX(x);
    }

    @Override public int getRowWidth() { return getWidth() - 6; }
    @Override public int getRowLeft() { return getX() + 1; }
    @Override public int scrollbarWidth() { return 3; }
    @Override protected int scrollBarX() { return getRight() - 4; }
    @Override protected int scrollerHeight() { return Math.clamp(getHeight() * getHeight() / contentHeight(), 10, getHeight()); }
    @Override protected void extractListBackground(GuiGraphicsExtractor graphics) {}
    @Override protected void extractListSeparators(GuiGraphicsExtractor graphics) {}
    @Override protected void extractSelection(GuiGraphicsExtractor graphics, E row, int outline) {}

    @Override
    protected void extractScrollbar(GuiGraphicsExtractor graphics) {
        if (!scrollable()) return;
        int x = scrollBarX(), y = scrollBarY();
        graphics.fill(x, getY() + 1, x + 3, getBottom() - 1, 0xFF020405);
        graphics.fill(x, y, x + 3, y + scrollerHeight(), 0xFF7E735A);
        graphics.fill(x, y, x + 2, y + scrollerHeight() - 1, 0xFFC0B596);
    }
}
