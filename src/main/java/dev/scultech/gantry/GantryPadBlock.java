package dev.scultech.gantry;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The low plate you stand on. Whoever is dressed here looks where its front points: towards the player who placed it. */
public final class GantryPadBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** The ring: 0 dark, 1 has power, 2 at work. */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 2);
    /** From the middle of the pad to the middle of an arm's column. */
    public static final int REACH = 2;
    public static final double HEIGHT = 4 / 16.0;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 4, 16);
    /** With the monitor on the front edge. It can be clicked but not bumped into, so the way onto the pad stays free. */
    private static final Map<Direction, VoxelShape> OUTLINES = Map.of(
            Direction.NORTH, Shapes.or(SHAPE, Block.box(1.5, 4, 0, 14.5, 11, 4)), Direction.SOUTH, Shapes.or(SHAPE, Block.box(1.5, 4, 12, 14.5, 11, 16)),
            Direction.WEST, Shapes.or(SHAPE, Block.box(0, 4, 1.5, 4, 11, 14.5)), Direction.EAST, Shapes.or(SHAPE, Block.box(12, 4, 1.5, 16, 11, 14.5)));

    public GantryPadBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIGHT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIGHT);
    }

    /** The bottom of the arm on the left or right hand side of someone who stands on the pad. */
    public static BlockPos armPos(BlockPos pad, BlockState state, boolean left) {
        Direction facing = state.getValue(FACING);
        return pad.relative(left ? facing.getCounterClockWise() : facing.getClockWise(), REACH);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** Screen; sneaking with an empty hand takes the suit off its hooks. */
    static InteractionResult use(GantryPadBlockEntity pad, Player player) {
        if (player.level().isClientSide()) return InteractionResult.SUCCESS;
        if (player.isSecondaryUseActive() && player.getMainHandItem().isEmpty()) {
            ItemStack suit = pad.undock();
            if (!suit.isEmpty()) player.getInventory().placeItemBackInInventory(suit, Prediction.SERVER_ONLY);
        } else {
            player.openMenu(pad);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return level.getBlockEntity(pos) instanceof GantryPadBlockEntity pad ? use(pad, player) : InteractionResult.PASS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GantryPadBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, Gantry.PAD_ENTITY.get(), level instanceof ServerLevel serverLevel
                ? (l, pos, s, pad) -> pad.serverTick(serverLevel) : (l, pos, s, pad) -> pad.clientTick());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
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
