package dev.scultech.silt;

import dev.scultech.form.Forms;
import dev.scultech.form.Growth;
import dev.scultech.form.Implanting;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Upgrade;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModComponents;
import java.util.Arrays;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** The SculTech suit while it lives in nobody, with everything it had. */
public final class SculTechItem extends Item {
    public static final int AMBER = 0xFFB23E, CYAN = 0x29DFEB;

    SculTechItem(Properties properties) {
        super(properties);
    }

    /** In creative it moves in by itself, without a machine. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.hasInfiniteMaterials()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) Forms.say(server, Implanting.settle(server, player.getItemInHand(hand)) ? "scultech_in" : "scultech_busy");
        return InteractionResult.SUCCESS;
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
        return AMBER;
    }

    @SuppressWarnings("deprecation") // still the simplest hook for one item
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        SuitData data = Gantry.data(stack);
        out.accept(Component.translatable("tooltip.scultech.rivet_suit.energy", String.format("%,d", data.energy()), String.format("%,d", data.capacity())).withColor(AMBER));
        out.accept(Component.translatable("tooltip.scultech.scultech_suit").withStyle(ChatFormatting.GRAY));
        int learned = stack.getOrDefault(ModComponents.GROWTH, Growth.NONE).learned().size();
        if (learned > 0) out.accept(Component.translatable("tooltip.scultech.scultech_suit.upgrades", learned, Arrays.stream(Upgrade.values()).filter(upgrade -> upgrade.fused).count()).withColor(CYAN));
        for (SuitModule module : data.modules()) out.accept(Component.literal("■ ").append(new ItemStack(Gantry.MODULES.get(module).get()).getHoverName()).withColor(CYAN));
    }
}
