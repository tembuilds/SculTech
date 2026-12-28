package dev.scultech.gantry;

import dev.scultech.form.FormType;
import dev.scultech.form.SuitModule;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A module outside a suit. */
public final class ModuleItem extends Item {
    public final SuitModule module;

    ModuleItem(Properties properties, SuitModule module) {
        super(properties);
        this.module = module;
    }

    @SuppressWarnings("deprecation") // still the simplest hook for one item
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(module.kind.title().copy().withColor(0xEBA673));
        out.accept(module.suits().copy().withStyle(ChatFormatting.GRAY));
        out.accept(module.effect().copy().withStyle(ChatFormatting.BLUE));
        if (module.kind == SuitModule.Kind.ABILITY) out.accept(Component.translatable("tooltip.scultech.module.ability", Component.keybind("key.sneak"), Component.keybind("key.scultech.move")).withStyle(ChatFormatting.GOLD));
        boolean pad = module.fits(FormType.RIVET) || module.fits(FormType.STARLING);
        out.accept(Component.translatable("tooltip.scultech.module" + (!pad ? ".table" : module.fits(FormType.SILT) ? ".both" : "")).withStyle(ChatFormatting.DARK_GRAY));
    }
}
