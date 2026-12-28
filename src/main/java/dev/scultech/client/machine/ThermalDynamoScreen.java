package dev.scultech.client.machine;

import dev.scultech.machine.Cooling;
import dev.scultech.machine.ThermalDynamoBlockEntity;
import dev.scultech.machine.ThermalDynamoMenu;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Heat on the left, output in the middle, and four windows that show which cooling counts and what others there are. */
final class ThermalDynamoScreen extends MachineScreen<ThermalDynamoMenu> {
    private static final int FLAME_X = 49, FLAME_Y = 35, WINDOWS_X = 74, WINDOWS_Y = 60;
    private static final Map<Cooling, Item> ICONS = Map.of(Cooling.WATER, Items.WATER_BUCKET, Cooling.PACKED_ICE, Items.PACKED_ICE, Cooling.BLUE_ICE, Items.BLUE_ICE);

    ThermalDynamoScreen(ThermalDynamoMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "thermal_dynamo");
    }

    @Override
    int energy() {
        return menu.energy();
    }

    @Override
    int capacity() {
        return ThermalDynamoBlockEntity.CAPACITY;
    }

    private static String times(Cooling cooling) {
        return "x" + cooling.tenths / 10 + (cooling.tenths % 10 == 0 ? "" : "." + cooling.tenths % 10);
    }

    @Override
    void drawMachine(GuiGraphicsExtractor graphics, int x, int y) {
        tube(graphics, 14, 24, 188, 16, 8, 52, menu.heat() / 100);
        int flame = Math.round(14 * menu.burn());
        if (flame > 0) part(graphics, FLAME_X, FLAME_Y + 14 - flame, 176, 14 - flame, 14, flame);

        boolean full = !menu.running() && menu.burn() > 0;
        Component output = menu.running() ? Component.translatable("gui.scultech.rate", menu.output())
                : Component.translatable(full ? "gui.scultech.dynamo.full" : "gui.scultech.dynamo.idle");
        graphics.centeredText(font, output, x + 110, y + 25, menu.running() ? AMBER : DIM);
        Cooling now = menu.cooling();
        graphics.centeredText(font, ThermalDynamoBlockEntity.OUTPUT + " " + times(now), x + 110, y + 35, GREY);
        graphics.text(font, Component.translatable("gui.scultech.cooling"), x + WINDOWS_X, y + 49, COPPER, true);

        for (Cooling cooling : Cooling.values()) {
            int wx = x + WINDOWS_X + cooling.ordinal() * 18, wy = y + WINDOWS_Y;
            Item icon = ICONS.get(cooling);
            if (icon != null) graphics.fakeItem(new ItemStack(icon), wx + 1, wy + 1);
            else graphics.centeredText(font, "-", wx + 9, wy + 5, GREY);
            if (cooling == now) graphics.outline(wx, wy, 18, 18, AMBER);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        // The windows that do not count are in the shade, above the items.
        for (Cooling cooling : Cooling.values()) {
            int wx = WINDOWS_X + cooling.ordinal() * 18;
            if (cooling != menu.cooling()) graphics.fill(leftPos + wx + 1, topPos + WINDOWS_Y + 1, leftPos + wx + 17, topPos + WINDOWS_Y + 17, 0xA014171B);
            tip(graphics, wx, WINDOWS_Y, 18, 18, Component.translatable(cooling.key).append(": " + times(cooling)),
                    Component.translatable("gui.scultech.cooling.hint").withColor(GREY));
        }
        tip(graphics, 14, 24, 8, 52, Component.translatable("gui.scultech.dynamo.heat", Math.round(menu.heat())),
                Component.translatable("gui.scultech.dynamo.heat.hint").withColor(GREY));
        if (menu.burn() > 0) tip(graphics, FLAME_X, FLAME_Y, 14, 14, Component.translatable("gui.scultech.dynamo.burn", menu.burnSeconds()));
    }
}
