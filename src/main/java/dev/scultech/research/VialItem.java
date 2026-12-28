package dev.scultech.research;

import dev.scultech.cradle.SymbioteItem;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Empty, or with research in progress. */
public class VialItem extends Item {
    public VialItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        Research research = stack.get(Researcher.RESEARCH);
        if (research != null) {
            lines.accept(Component.translatable("tooltip.scultech.gene_vial.progress", SymbioteItem.name(research.strain())).withStyle(ChatFormatting.GRAY));
        }
        lines.accept(Component.translatable(research == null ? "tooltip.scultech.gene_vial" : "tooltip.scultech.gene_vial.go_on").withStyle(research == null ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
    }
}
