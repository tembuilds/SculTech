package dev.scultech.cradle;

import dev.scultech.ModConfig;
import dev.scultech.form.Strain;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A spore. One that comes out of a broken cradle remembers its growth. */
public class SporeItem extends Item {
    public SporeItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        Culture culture = stack.get(Cradle.CULTURE);
        if (culture == null) {
            lines.accept(Component.translatable("tooltip.scultech.symbiote_spore", String.format(java.util.Locale.ROOT, "%,d", ModConfig.SYNCED.growthIchor.getAsInt())).withStyle(ChatFormatting.GRAY));
            return;
        }
        lines.accept(Component.translatable("tooltip.scultech.symbiote_spore.grown", 100 * culture.growth() / Culture.GROWN).withStyle(ChatFormatting.GRAY));
        for (Strain strain : culture.awake()) {
            lines.accept(Component.translatable("tooltip.scultech.symbiote_spore.awake", SymbioteItem.name(strain)).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
