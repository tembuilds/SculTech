package dev.scultech.research;

import dev.scultech.cradle.SymbioteItem;
import dev.scultech.form.Strain;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Finished research. Wakes its strand in a cradle and is used up when the culture becomes a symbiote. */
public class SampleItem extends Item {
    public SampleItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Strain strain = stack.get(Researcher.STRAND);
        return strain == null ? super.getName(stack) : Component.translatable("item.scultech.dna_sample.of", SymbioteItem.name(strain));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= 2; i++) lines.accept(Component.translatable("tooltip.scultech.dna_sample." + i).withStyle(ChatFormatting.GRAY));
    }
}
