package dev.scultech.client.machine;

import dev.scultech.ModConfig;
import dev.scultech.machine.LaserFocuserBlockEntity;
import dev.scultech.machine.LaserFocuserMenu;
import dev.scultech.machine.WorkBlockEntity.Status;
import dev.scultech.machine.WorkMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;

/** The chamber between the slots: its beams burn while it works, and the core in the middle grows. */
final class LaserFocuserScreen extends MachineScreen<LaserFocuserMenu> {
    LaserFocuserScreen(LaserFocuserMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "laser_focuser");
    }

    @Override
    int energy() {
        return menu.stored();
    }

    @Override
    int capacity() {
        return LaserFocuserBlockEntity.CAPACITY;
    }

    @Override
    void drawMachine(GuiGraphicsExtractor graphics, int x, int y) {
        boolean working = menu.status() == Status.WORKING;
        if (working) part(graphics, 48, 20, ModConfig.CLIENT.lessFlashing.get() ? 0 : (int) (Util.getMillis() / 100 % 2) * 60, 180, 58, 46);
        if (menu.progress() > 0) part(graphics, 70, 36, 130 + 16 * Math.min(4, menu.progress() * 5 / menu.total()), 180, 15, 15);
        bar(graphics, menu, x + 48, y + 69, 58);
        Component text = status(menu, "gui.scultech.focuser.idle");
        graphics.text(font, text, x + 145 - font.width(text), y + 73, working ? AMBER : DIM, false);
    }

    static void bar(GuiGraphicsExtractor graphics, WorkMenu menu, int x, int y, int width) {
        graphics.fill(x, y, x + width, y + 3, 0xFF0A0B0E);
        int done = Mth.ceil((width - 2F) * menu.progress() / menu.total());
        if (done > 0) graphics.fill(x + 1, y + 1, x + 1 + Math.min(width - 2, done), y + 2, AMBER);
    }

    static Component status(WorkMenu menu, String idle) {
        return switch (menu.status()) {
            case WORKING -> Component.translatable("gui.scultech.rate", number(menu.use()));
            case IDLE -> Component.translatable(idle);
            case STARVED -> Component.translatable("gui.scultech.work.starved");
            case FULL -> Component.translatable("gui.scultech.work.full");
        };
    }
}
