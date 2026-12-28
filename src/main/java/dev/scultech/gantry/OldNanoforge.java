package dev.scultech.gantry;

import dev.scultech.form.SuitModule;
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
import net.minecraft.util.Prediction;
import org.jspecify.annotations.Nullable;

/** From before Update 7. Nobody can make one any more; as soon as a player has it, it becomes the two modules it was split into. */
final class OldNanoforge extends Item {
    OldNanoforge(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (!(owner instanceof ServerPlayer player) || stack.isEmpty()) return;
        int count = stack.getCount();
        stack.setCount(0);
        for (int i = 0; i < count; i++) for (SuitModule module : SuitModule.OF_NANOFORGE) {
            ItemStack item = new ItemStack(Gantry.MODULES.get(module).get());
            if (!player.getInventory().add(item)) player.drop(item, false, Prediction.SERVER_ONLY);
        }
    }

    @SuppressWarnings("deprecation") // still the simplest hook for one item
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("tooltip.scultech.nanoforge").withStyle(ChatFormatting.GRAY));
    }
}
