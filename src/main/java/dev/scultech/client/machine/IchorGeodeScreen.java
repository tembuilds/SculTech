package dev.scultech.client.machine;

import dev.scultech.machine.IchorGeodeBlockEntity;
import dev.scultech.machine.IchorGeodeMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/** The gem on the left, its copies on the right, what the next one costs above, and ichor instead of energy. */
final class IchorGeodeScreen extends MachineScreen<IchorGeodeMenu> {
    private static final int BAR_X = 50, BAR_Y = 47, BAR_W = 56, MIDDLE = 78, TEXT_W = 128;

    IchorGeodeScreen(IchorGeodeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "ichor_geode");
        titleColour = SymbioteGeneratorScreen.BONE;
        plainColour = SymbioteGeneratorScreen.FAINT;
    }

    @Override
    int energy() {
        return menu.stored();
    }

    @Override
    int capacity() {
        return IchorGeodeBlockEntity.CAPACITY;
    }

    @Override
    Component[] tubeTip() {
        return new Component[] {Component.translatable("gui.scultech.cradle.ichor", number(energy()), number(capacity()))};
    }

    @Override
    void drawMachine(GuiGraphicsExtractor graphics, int x, int y) {
        int done = (int) ((long) BAR_W * menu.progress() / menu.total());
        if (done > 0) part(graphics, BAR_X, BAR_Y, 176, 72, done, 4);
        if (menu.use() >= 0) centred(graphics, Component.translatable("gui.scultech.geode.cost", number(menu.use()), number(Mth.positiveCeilDiv(menu.total(), 20))), x, y + 28, SymbioteGeneratorScreen.ICHOR);
        boolean gem = menu.slots.getFirst().hasItem() || menu.use() >= 0; // without one it may still finish what was chosen before there was a slot
        centred(graphics, !gem ? Component.translatable("gui.scultech.geode.choose") : switch (menu.status()) {
            case FULL -> Component.translatable("gui.scultech.geode.full");
            case STARVED -> Component.translatable("gui.scultech.geode.dry");
            case WORKING -> Component.literal(100L * menu.progress() / menu.total() + "%");
            case IDLE -> Component.empty();
        }, x, y + 63, SymbioteGeneratorScreen.BONE);
    }

    private void centred(GuiGraphicsExtractor graphics, Component text, int x, int y, int colour) {
        for (var words : font.split(text, TEXT_W)) {
            graphics.text(font, words, x + MIDDLE - font.width(words) / 2, y, colour, true);
            y += 10;
        }
    }
}
