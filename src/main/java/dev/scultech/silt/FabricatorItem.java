package dev.scultech.silt;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** Says what FE it still holds. */
public final class FabricatorItem extends BlockItem {
    private final int capacity;

    public FabricatorItem(Block block, int capacity, Properties properties) {
        super(block, properties);
        this.capacity = capacity;
    }

    @SuppressWarnings("deprecation") // still the simplest hook for one item
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        int stored = stack.getOrDefault(Silt.STORED, 0);
        if (stored > 0) out.accept(Component.translatable("tooltip.scultech.rivet_suit.energy", String.format("%,d", stored), String.format("%,d", capacity)).withStyle(ChatFormatting.GRAY));
    }
}
