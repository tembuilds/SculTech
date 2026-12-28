package dev.scultech.machine;

import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

public class TankItem extends BlockItem {
    public TankItem(TankBlock block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        boolean ichor = ((TankBlock) getBlock()).ichor;
        lines.accept(contents(stack.getOrDefault(Machines.TANK_CONTENT.get(), SimpleFluidContent.EMPTY).copy(), TankBlockEntity.capacity(ichor)).copy().withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable(getDescriptionId() + ".tip").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** "Water: 3,000 / 16,000 mB", for the tooltip and for whoever looks at the block. */
    public static Component contents(FluidStack fluid, int capacity) {
        return fluid.isEmpty() ? Component.translatable("gui.scultech.tank.empty", number(capacity))
                : Component.translatable("gui.scultech.tank", fluid.getHoverName(), number(fluid.getAmount()), number(capacity));
    }

    private static String number(int value) {
        return String.format(Locale.ROOT, "%,d", value);
    }
}
