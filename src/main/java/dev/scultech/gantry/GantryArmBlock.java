package dev.scultech.gantry;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A column of three parts, placed and broken as one. FACING points at the pad it serves. The robot arm itself is drawn by its renderer. */
public final class GantryArmBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** 0 = bottom, has the block entity and drops the item. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
    private static final VoxelShape FOOT = Block.box(1, 0, 1, 15, 16, 15);
    private static final VoxelShape COLUMN = Block.box(2, 0, 2, 14, 16, 14);

    public GantryArmBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    private static BlockPos bottom(BlockPos pos, BlockState state) {
        return pos.below(state.getValue(PART));
    }

    /** Where the pad is that this arm (any part of it) serves, or null. */
    public static @Nullable BlockPos padOf(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos bottom = bottom(pos, state);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos pad = bottom.relative(side, GantryPadBlock.REACH);
            BlockState there = level.getBlockState(pad);
            if (there.is(Gantry.PAD.get()) && there.getValue(GantryPadBlock.FACING).getAxis() != side.getAxis()) return pad;
        }
        return null;
    }

    // ---- placing

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos bottom = context.getClickedPos();
        for (int part = 0; part < 3; part++) {
            BlockPos pos = bottom.above(part);
            if (level.isOutsideBuildHeight(pos) || !level.getBlockState(pos).canBeReplaced(context)
                    || !level.isUnobstructed(defaultBlockState().setValue(PART, part), pos, CollisionContext.placementContext(context.getPlayer()))) return null;
        }
        BlockPos pad = padOf(level, bottom, defaultBlockState());
        Direction facing = pad == null ? context.getHorizontalDirection().getOpposite()
                : Direction.getApproximateNearest(pad.getX() - bottom.getX(), 0, pad.getZ() - bottom.getZ());
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        if (level.isClientSide()) return;
        for (int part = 1; part < 3; part++) level.setBlock(pos.above(part), state.setValue(PART, part), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        for (int part = 0; part < 3; part++) level.updateNeighborsAt(pos.above(part), this);
        if (by instanceof ServerPlayer player) {
            Component advice = advice(level, pos, state);
            if (advice != null) player.sendOverlayMessage(advice);
        }
    }

    /** For an arm that serves nothing although a pad is near: which way it has to go. */
    public static @Nullable Component advice(Level level, BlockPos arm, BlockState state) {
        if (padOf(level, arm, state) != null) return null;
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(arm.offset(-5, -2, -5), arm.offset(5, 2, 5))) {
            BlockState pad = level.getBlockState(pos);
            if (!pad.is(Gantry.PAD.get())) continue;
            for (boolean left : new boolean[] {true, false}) {
                BlockPos spot = GantryPadBlock.armPos(pos, pad, left);
                if (!level.getBlockState(spot).is(Gantry.ARM.get()) && (best == null || spot.distSqr(arm) < best.distSqr(arm))) best = spot;
            }
        }
        if (best == null) return null;
        MutableComponent way = Component.empty();
        BlockPos off = best.subtract(arm);
        for (Direction direction : Direction.values()) {
            int steps = off.getX() * direction.getStepX() + off.getY() * direction.getStepY() + off.getZ() * direction.getStepZ();
            if (steps <= 0) continue;
            if (!way.getSiblings().isEmpty()) way.append(", ");
            way.append(Component.translatable("message.scultech.gantry_arm.way." + direction.getSerializedName(), steps));
        }
        return Component.translatable("message.scultech.gantry_arm.misplaced", way);
    }

    // ---- breaking: a part whose neighbour part is gone turns to air

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos,
            BlockState neighbour, RandomSource random) {
        int expected = state.getValue(PART) + direction.getStepY();
        boolean broken = direction.getAxis().isVertical() && expected >= 0 && expected < 3 && !(neighbour.is(this) && neighbour.getValue(PART) == expected);
        return broken ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(PART) != 0 && (player.preventsBlockDrops() || !player.hasCorrectToolForDrops(state, level, pos))) {
            BlockPos bottom = bottom(pos, state);
            if (level.getBlockState(bottom).is(this)) level.setBlock(bottom, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Three parts, one item, whatever the loot table says about parts. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == 0 ? super.getDrops(state, params) : List.of();
    }

    // ---- use: as good as the pad itself

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        GantryPadBlockEntity pad = GantryPadBlockEntity.servedAt(level, pos);
        if (pad != null) return GantryPadBlock.use(pad, player);
        if (player instanceof ServerPlayer serverPlayer) {
            Component advice = advice(level, bottom(pos, state), state);
            serverPlayer.sendOverlayMessage(advice != null ? advice : Component.translatable("message.scultech.gantry_arm.no_pad"));
        }
        return InteractionResult.SUCCESS;
    }

    // ---- the rest

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PART) == 0 ? FOOT : COLUMN;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new GantryArmBlockEntity(pos, state) : null;
    }
}
