package dev.scultech.gantry;

import dev.scultech.form.Calling;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModComponents;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import org.jspecify.annotations.Nullable;

/** From a bare core to the finished suit, always the same single item. */
public final class SuitItem extends Item {
    private static final int RIVET = 0xFFB23E, RIVET_DONE = 0xEBA673, RIVET_CORE = 0xB0603A;
    private static final int STARLING = 0xB79CFF, STARLING_DONE = 0xD8CCF5, STARLING_CORE = 0x6A5A9A;
    private static final int MISSING = 0x76828D;

    public final FormType kind;

    public SuitItem(Properties properties, FormType kind) {
        super(properties);
        this.kind = kind;
    }

    private boolean starling() {
        return kind == FormType.STARLING;
    }

    /** Only reached while sneaking: otherwise the pad opens its screen first. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        GantryPadBlockEntity pad = GantryPadBlockEntity.servedAt(context.getLevel(), context.getClickedPos());
        if (pad == null) return InteractionResult.PASS;
        if (context.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!pad.dock(context.getItemInHand())) return InteractionResult.FAIL;
        context.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS;
    }

    /** Whoever holds it can make it theirs: only a suit that is worn, waiting or docked has an owner. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity holder, @Nullable EquipmentSlot slot) {
        SuitData data = Gantry.data(stack);
        if (data.owner().isEmpty()) return;
        stack.set(ModComponents.SUIT, data.withOwner(Optional.empty()));
        Calling.taken(level, data);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Gantry.data(stack).finished() ? super.getName(stack) : Component.translatable(getDescriptionId() + ".core");
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return Gantry.data(stack).sections() > 0;
    }

    /** Charge once finished, sections before that. */
    @Override
    public int getBarWidth(ItemStack stack) {
        SuitData data = Gantry.data(stack);
        float part = data.finished() ? (float) data.energy() / data.capacity() : (float) data.sections() / SuitSection.of(kind).size();
        return Math.clamp(Math.round(part * MAX_BAR_WIDTH), 0, MAX_BAR_WIDTH);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Gantry.data(stack).finished() ? starling() ? STARLING : RIVET : starling() ? STARLING_CORE : RIVET_CORE;
    }

    @SuppressWarnings("deprecation") // still the simplest hook for one item
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        SuitData data = Gantry.data(stack);
        String text = "tooltip.scultech." + kind.getSerializedName() + "_suit.";
        int done = starling() ? STARLING_DONE : RIVET_DONE;
        if (data.finished()) {
            out.accept(Component.translatable("tooltip.scultech.rivet_suit.energy", String.format("%,d", data.energy()), String.format("%,d", data.capacity()))
                    .withColor(starling() ? STARLING : RIVET));
            out.accept(Component.translatable(text + "finished").withStyle(ChatFormatting.GRAY));
            for (SuitModule module : data.modules()) out.accept(Component.literal("■ ").append(new ItemStack(Gantry.MODULES.get(module).get()).getHoverName()).withColor(done));
            return;
        }
        for (SuitSection section : SuitSection.of(kind)) {
            boolean built = data.sections() > section.index();
            out.accept(Component.literal(built ? "■ " : "□ ").append(section.title()).withColor(built ? done : MISSING));
        }
        out.accept(Component.translatable(text + "core").withStyle(ChatFormatting.GRAY));
    }
}
