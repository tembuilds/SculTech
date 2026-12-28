package dev.scultech.silt;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A table of two blocks to lie on, placed like a bed: the foot first, the head beyond it. FACING points from the foot to the head. */
public final class FabricatorBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** The foot has the block entity and drops the item. */
    public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;
    /** 0 dark, 1 has power, 2 at work. */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 2);
    /** Where one lies. The rims are as high, so nobody stands in the hollow between them. */
    public static final double HEIGHT = 11 / 16.0;
    private static final VoxelShape FOOT = Block.box(0, 0, 0, 16, 11, 16);
    /** With the rail behind the head, on which the drones sit. */
    private static final Map<Direction, VoxelShape> HEADS = Map.of(
            Direction.NORTH, Shapes.or(FOOT, Block.box(0, 11, 0, 16, 19, 2.4)), Direction.SOUTH, Shapes.or(FOOT, Block.box(0, 11, 13.6, 16, 19, 16)),
            Direction.WEST, Shapes.or(FOOT, Block.box(0, 11, 0, 2.4, 19, 16)), Direction.EAST, Shapes.or(FOOT, Block.box(13.6, 11, 0, 16, 19, 16)));

    public FabricatorBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, BedPart.FOOT).setValue(LIGHT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, LIGHT);
    }

    /** Where the other half is. */
    private static Direction toOther(BlockState state) {
        return state.getValue(PART) == BedPart.FOOT ? state.getValue(FACING) : state.getValue(FACING).getOpposite();
    }

    static BlockPos foot(BlockPos pos, BlockState state) {
        return state.getValue(PART) == BedPart.FOOT ? pos : pos.relative(toOther(state));
    }

    /** The machine that this half belongs to. Loads nothing. */
    static @Nullable FabricatorBlockEntity table(Level level, BlockPos pos, BlockState state) {
        BlockPos foot = foot(pos, state);
        return level.isLoaded(foot) && level.getBlockEntity(foot) instanceof FabricatorBlockEntity table ? table : null;
    }

    // ---- placing and breaking: both halves as one

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        Direction facing = context.getHorizontalDirection();
        BlockPos head = context.getClickedPos().relative(facing);
        BlockState state = defaultBlockState().setValue(FACING, facing);
        return level.getBlockState(head).canBeReplaced(context) && level.getWorldBorder().isWithinBounds(head)
                && level.isUnobstructed(state.setValue(PART, BedPart.HEAD), head, CollisionContext.placementContext(context.getPlayer())) ? state : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (level.isClientSide()) return;
        level.setBlock(pos.relative(state.getValue(FACING)), state.setValue(PART, BedPart.HEAD), Block.UPDATE_ALL);
        level.updateNeighborsAt(pos, Blocks.AIR);
        state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos,
            BlockState neighbour, RandomSource random) {
        boolean broken = direction == toOther(state) && !(neighbour.is(this) && neighbour.getValue(PART) != state.getValue(PART) && neighbour.getValue(FACING) == state.getValue(FACING));
        return broken ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
    }

    /** The head was hit in a way that gives no item: then the foot must not give one either. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(PART) == BedPart.HEAD && (player.preventsBlockDrops() || !player.hasCorrectToolForDrops(state, level, pos))) {
            BlockPos foot = foot(pos, state);
            if (level.getBlockState(foot).is(this)) level.setBlock(foot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Two halves, one item, whatever the loot table says about them. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == BedPart.FOOT ? super.getDrops(state, params) : List.of();
    }

    // ---- the rest

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        FabricatorBlockEntity table = table(level, pos, state);
        if (table == null) return InteractionResult.PASS;
        if (!level.isClientSide()) player.openMenu(table);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == BedPart.FOOT ? new FabricatorBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, Silt.FABRICATOR_ENTITY.get(), level instanceof ServerLevel serverLevel
                ? (l, pos, s, table) -> table.serverTick(serverLevel) : (l, pos, s, table) -> table.clientTick());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PART) == BedPart.FOOT ? FOOT : HEADS.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
