package dev.scultech.cradle;

import dev.scultech.ModConfig;
import dev.scultech.form.Strain;
import dev.scultech.form.SymbioteData;
import dev.scultech.registry.ModComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A symbiote between two hosts. */
public class SymbioteItem extends Item {
    public SymbioteItem(Item.Properties properties) {
        super(properties);
    }

    public static MutableComponent name(Strain strain) {
        return Component.translatable("strain.scultech." + strain.getSerializedName());
    }

    /** "Reaver" says more than "Symbiote". */
    @Override
    public Component getName(ItemStack stack) {
        SymbioteData data = stack.get(ModComponents.SYMBIOTE);
        return data == null ? super.getName(stack) : Component.translatable("item.scultech.symbiote.of", name(data.genome().strain()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        SymbioteData data = stack.get(ModComponents.SYMBIOTE);
        if (data == null) return;
        Strain strain = data.genome().strain();
        lines.accept(Component.translatable("tooltip.scultech.symbiote.stage." + data.genome().stage()).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("tooltip.scultech.symbiote.glow", Component.literal("■■■").withColor(data.genome().colour()))
                .withStyle(ChatFormatting.GRAY));
        if (ModConfig.SYNCED.wornIchorCost.getAsDouble() > 0) lines.accept(Component.translatable("tooltip.scultech.symbiote.ichor", String.format(java.util.Locale.ROOT, "%,d", data.ichor()), String.format(java.util.Locale.ROOT, "%,d", strain.form().capacity))
                .withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("tooltip.scultech.symbiote.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
