package dev.scultech.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The Ichor Tank and the Fluid Tank: the same block, only what they hold differs. */
public class TankBlock extends BaseEntityBlock {
    private static final int BOTTLE = 250;

    public final boolean ichor;

    public TankBlock(Properties properties, boolean ichor) {
        super(properties);
        this.ichor = ichor;
    }

    @Override
    public TankBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TankBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TankBlockEntity tank)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        boolean empty = stack.is(Items.GLASS_BOTTLE), water = stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
        if (empty || water) return level.isClientSide() || bottle(tank, stack, player, hand, empty) ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        if (stack.isEmpty() || ItemAccess.forStack(stack).getCapability(Capabilities.Fluid.ITEM) == null) return InteractionResult.TRY_WITH_EMPTY_HAND;
        // Also if nothing moved: a bucket must not be emptied beside the tank that refused it.
        if (!level.isClientSide()) FluidUtil.interactWithFluidHandler(player, hand, pos, tank.fluid, null);
        return InteractionResult.SUCCESS;
    }

    private static boolean bottle(TankBlockEntity tank, ItemStack stack, Player player, InteractionHand hand, boolean fill) {
        FluidResource water = FluidResource.of(Fluids.WATER);
        try (Transaction transaction = Transaction.openRoot()) {
            if ((fill ? tank.fluid.extract(0, water, BOTTLE, transaction) : tank.fluid.insert(0, water, BOTTLE, transaction)) != BOTTLE) return false;
            transaction.commit();
        }
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, fill ? PotionContents.createItemStack(Items.POTION, Potions.WATER) : new ItemStack(Items.GLASS_BOTTLE)));
        player.level().playSound(null, tank.getBlockPos(), fill ? SoundEvents.BOTTLE_FILL : SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1F, 1F);
        return true;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        level.updateNeighbourForOutputSignal(pos, this);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof TankBlockEntity tank ? tank.signal() : 0;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1F;
    }
}
