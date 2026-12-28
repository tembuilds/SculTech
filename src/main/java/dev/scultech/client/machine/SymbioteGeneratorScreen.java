package dev.scultech.client.machine;

import dev.scultech.ModConfig;
import dev.scultech.machine.SymbioteGeneratorBlockEntity;
import dev.scultech.machine.SymbioteGeneratorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;

/** Ichor on the left, the wheel around the symbiote, energy on the right. */
final class SymbioteGeneratorScreen extends MachineScreen<SymbioteGeneratorMenu> {
    static final int BONE = 0xFFD8CEB2, FAINT = 0xFF8C9A93, ICHOR = 0xFF7DF3FA;
    private static final int ICHOR_X = 14, ICHOR_Y = 24, WHEEL = 40, TEXT_X = 85, TEXT_W = 64;

    private double turned;
    private long lastFrame = Util.getMillis();

    SymbioteGeneratorScreen(SymbioteGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "symbiote_generator");
        titleColour = BONE;
        plainColour = FAINT;
    }

    @Override
    int energy() {
        return menu.energy();
    }

    @Override
    int capacity() {
        return SymbioteGeneratorBlockEntity.CAPACITY;
    }

    @Override
    Component[] tubeTip() {
        return new Component[] {super.tubeTip()[0], Component.translatable("gui.scultech.generator.port").withColor(FAINT)};
    }

    private String status() {
        boolean fed = menu.ichor() >= ModConfig.SYNCED.generatorIchor.get();
        return !menu.slots.getFirst().hasItem() ? "empty" : !fed && ModConfig.SYNCED.generatorIdle.get() == 0 ? "idle" : menu.rate() == 0 ? "full" : fed ? "fed" : "idle";
    }

    @Override
    void drawMachine(GuiGraphicsExtractor graphics, int x, int y) {
        tube(graphics, ICHOR_X, ICHOR_Y, 188, 16, 10, 52, (float) menu.ichor() / SymbioteGeneratorBlockEntity.TANK);
        long now = Util.getMillis();
        turned += Math.min(200, now - lastFrame) / 1000.0 * menu.rate() / 20;
        lastFrame = now;
        int frame = (int) (turned % 4);
        part(graphics, SymbioteGeneratorMenu.IN_X - 12, SymbioteGeneratorMenu.IN_Y - 12, 176 + frame % 2 * WHEEL, 72 + frame / 2 * WHEEL, WHEEL, WHEEL);
        graphics.text(font, Component.translatable("gui.scultech.rate", menu.rate()), x + TEXT_X, y + 30, menu.rate() > 0 ? AMBER : DIM, true);
        String status = status();
        graphics.textWithWordWrap(font, Component.translatable("gui.scultech.generator." + status), x + TEXT_X, y + 44, TEXT_W, status.equals("fed") ? ICHOR : BONE);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        tip(graphics, ICHOR_X, ICHOR_Y, 10, 52, Component.translatable("gui.scultech.cradle.ichor", number(menu.ichor()), number(SymbioteGeneratorBlockEntity.TANK)));
    }
}
