package dev.scultech.cradle;

import dev.scultech.SculTech;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;

/** A spawner on its way to another place. Always made by the probe, see {@link LiftedSpawner}. */
public class LiftedSpawnerItem extends BlockItem {
    public LiftedSpawnerItem(Item.Properties properties) {
        super(Blocks.SPAWNER, properties);
    }

    /** The item of the block stays the vanilla one. */
    @Override
    public void registerBlocks(Map<Block, Item> map, Item item) {}

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        LiftedSpawner spawner = context.getItemInHand().get(Cradle.LIFTED_SPAWNER_DATA); // the stack is used up afterwards
        if (spawner != null && context.getLevel() instanceof ServerLevel level && !spawner.genuine(level.getServer())
                && (context.getPlayer() == null || !context.getPlayer().canUseGameMasterBlocks())) {
            if (context.getPlayer() instanceof ServerPlayer player) {
                player.sendOverlayMessage(Component.translatable("message.scultech.lifted_spawner.foreign"));
                player.inventoryMenu.sendAllDataToRemote(); // their client has already used it up
            }
            return InteractionResult.FAIL;
        }
        InteractionResult result = super.place(context);
        if (spawner != null && result.consumesAction() && context.getLevel() instanceof ServerLevel level) restore(level, context.getClickedPos(), spawner);
        return result;
    }

    private static void restore(ServerLevel level, BlockPos pos, LiftedSpawner spawner) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null || !level.getBlockState(pos).is(Blocks.SPAWNER)) return;
        try (var problems = new ProblemReporter.ScopedCollector(entity.problemPath(), SculTech.LOGGER)) {
            entity.loadWithComponents(TagValueInput.create(problems, level.registryAccess(), spawner.data().copy()));
        }
        entity.setChanged();
        BlockState state = level.getBlockState(pos);
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
    }

    @Override
    public Component getName(ItemStack stack) {
        LiftedSpawner spawner = stack.get(Cradle.LIFTED_SPAWNER_DATA);
        Optional<EntityType<?>> mob = spawner == null ? Optional.empty() : spawner.mob();
        return mob.<Component>map(type -> Component.translatable("item.scultech.lifted_spawner.of", type.getDescription())).orElseGet(() -> super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        LiftedSpawner spawner = stack.get(Cradle.LIFTED_SPAWNER_DATA);
        List<EntityType<?>> mobs = spawner == null ? List.of() : spawner.mobs();
        lines.accept((mobs.isEmpty() ? Component.translatable("tooltip.scultech.lifted_spawner.empty")
                : Component.translatable("tooltip.scultech.lifted_spawner", ComponentUtils.formatList(mobs, EntityType::getDescription))).withStyle(ChatFormatting.GRAY));
    }
}
