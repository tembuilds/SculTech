package dev.scultech.client.machine;

import dev.scultech.machine.CoreDrillBlockEntity;
import dev.scultech.machine.CoreDrillMenu;
import dev.scultech.machine.WorkBlockEntity.Status;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;

/** A small drill beside the slots that turns while the real one does. */
final class CoreDrillScreen extends MachineScreen<CoreDrillMenu> {
    CoreDrillScreen(CoreDrillMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "core_drill");
    }

    @Override
    int energy() {
        return menu.stored();
    }

    @Override
    int capacity() {
        return CoreDrillBlockEntity.CAPACITY;
    }

    @Override
    void drawMachine(GuiGraphicsExtractor graphics, int x, int y) {
        boolean working = menu.status() == Status.WORKING;
        long time = Util.getMillis();
        int top = working ? 30 + Math.round(1.4F * Mth.sin(time % 1600 / 1600F * Mth.TWO_PI)) : 27;
        graphics.fill(x + 42, y + 26, x + 48, y + top, GREY);
        graphics.fill(x + 46, y + 26, x + 48, y + top, DIM);
        part(graphics, 28, top, working ? (int) (time / 70 % 4) * 36 : 0, 180, 34, 28);
        LaserFocuserScreen.bar(graphics, menu, x + 12, y + 69, 66);
        graphics.text(font, LaserFocuserScreen.status(menu, "gui.scultech.work.idle"), x + 12, y + 73, working ? AMBER : DIM, false);
    }
}
