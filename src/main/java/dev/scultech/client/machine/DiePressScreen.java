package dev.scultech.client.machine;

import dev.scultech.machine.DiePressBlockEntity;
import dev.scultech.machine.DiePressMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/** A small press between the slots that moves like the real one. */
final class DiePressScreen extends MachineScreen<DiePressMenu> {
    /** Ram (22 x 9) in its lowest position, and how far it goes up. */
    private static final int RAM_X = 79, RAM_Y = 48, RAM_TRAVEL = 15;

    DiePressScreen(DiePressMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "die_press");
    }

    @Override
    int energy() {
        return menu.energy();
    }

    @Override
    int capacity() {
        return DiePressBlockEntity.CAPACITY;
    }

    @Override
    void drawMachine(GuiGraphicsExtractor graphics, int x, int y) {
        int total = menu.total();
        float tick = menu.progress() + (menu.use() > 0 ? graphics.partialTicks() : 0);
        int up = Math.round(RAM_TRAVEL * DiePressRenderer.height(Math.min(tick, total), Math.max(1, total - DiePressBlockEntity.AFTER_HIT), total));
        graphics.fill(x + RAM_X + 9, y + 31, x + RAM_X + 13, y + RAM_Y - up, 0xFF9AA6AF);
        graphics.fill(x + RAM_X + 12, y + 31, x + RAM_X + 13, y + RAM_Y - up, 0xFF5C6671);
        part(graphics, RAM_X, RAM_Y - up, 200, 0, 22, 9);

        graphics.fill(x + 73, y + 69, x + 107, y + 72, 0xFF0A0B0E);
        int bar = Mth.ceil(32 * tick / total);
        if (tick > 0) graphics.fill(x + 74, y + 70, x + 74 + Math.min(32, bar), y + 71, AMBER);

        boolean waiting = menu.getSlot(0).hasItem();
        Component text = menu.use() > 0 ? Component.translatable("gui.scultech.rate", menu.use())
                : !waiting ? Component.translatable("gui.scultech.press.idle")
                : Component.translatable(menu.use() < 0 ? "gui.scultech.press.no_power" : "gui.scultech.press.full");
        graphics.text(font, text, x + 145 - font.width(text), y + 73, menu.use() > 0 ? AMBER : DIM, false);
    }
}
