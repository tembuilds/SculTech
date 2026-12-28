package dev.scultech.silt;

import dev.scultech.form.Nanobots;
import dev.scultech.form.Implanting;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.gantry.Gantry;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

/** A SILT that was taken out, with everything it had. No SuitItem: a gantry has no use for it. */
public final class ImplantItem extends Item {
    public static final int LIME = 0xB8FF3C, PALE = 0xDCF5A8;

    ImplantItem(Properties properties) {
        super(properties);
    }

    /** From a chest that was packed before an update. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (owner instanceof ServerPlayer player) Implanting.giveBack(player, stack);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return Gantry.data(stack).energy() > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        SuitData data = Gantry.data(stack);
        return Math.clamp(Math.round((float) data.energy() / data.capacity() * MAX_BAR_WIDTH), 0, MAX_BAR_WIDTH);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return LIME;
    }

    @SuppressWarnings("deprecation") // still the simplest hook for one item
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        SuitData data = Gantry.data(stack);
        out.accept(Component.translatable("tooltip.scultech.rivet_suit.energy", String.format("%,d", data.energy()), String.format("%,d", data.capacity())).withColor(LIME));
        int left = Nanobots.in(stack), most = Nanobots.most(stack);
        if (left < most) out.accept(Component.translatable("tooltip.scultech.nanobots", String.format("%,d", left), String.format("%,d", most)).withColor(PALE));
        out.accept(Component.translatable("tooltip.scultech.silt_implant").withStyle(ChatFormatting.GRAY));
        for (SuitModule module : data.modules()) out.accept(Component.literal("■ ").append(new ItemStack(Gantry.MODULES.get(module).get()).getHoverName()).withColor(PALE));
    }
}
