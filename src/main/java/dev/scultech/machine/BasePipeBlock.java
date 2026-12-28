package dev.scultech.machine;

import dev.scultech.logistics.NodeThings;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Item pipe, fluid pipe and flux conduit. The six flags are the truth about connections: things only pass where a flag is set. What an end does
 * ({@link PipeEnd}) is kept in the block entity: as block states it would be thousands of them.
 */
public abstract class BasePipeBlock extends PipeBlock implements EntityBlock, SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** Middle part of the texts: message.scultech.pipe.(kind).in */
    private final String kind;

    protected BasePipeBlock(String kind, Properties properties) {
        super(8, properties); // as thick as the models
        this.kind = kind;
        BlockState state = stateDefinition.any().setValue(WATERLOGGED, false);
        for (BooleanProperty side : PROPERTY_BY_DIRECTION.values()) state = state.setValue(side, false);
        registerDefaultState(state);
    }

    /** Has the block at this place, seen from this side, anything for this kind of pipe? */
    protected abstract boolean fits(Level level, BlockPos pos, Direction side);

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connected(defaultBlockState(), context.getLevel(), context.getClickedPos())
                .setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).isSourceOfType(Fluids.WATER));
    }

    /** The state with all six flags as they should be. */
    final BlockState connected(BlockState state, Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos there = pos.relative(side);
            if (level.isLoaded(there)) state = state.setValue(PROPERTY_BY_DIRECTION.get(side), joins(level, pos, there, level.getBlockState(there), side));
        }
        return state;
    }

    private boolean joins(LevelReader reader, BlockPos pos, BlockPos there, BlockState neighbour, Direction side) {
        if (neighbour.isAir()) return false;
        boolean pipe = neighbour.is(this);
        if (!(reader instanceof Level level)) return pipe;
        if (isOff(level, pos, side)) return false;
        return pipe ? !isOff(level, there, side.getOpposite()) : fits(level, there, side.getOpposite());
    }

    private static boolean isOff(Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof PipeBlockEntity<?> pipe && pipe.end(side) == PipeEnd.OFF;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos there,
            BlockState neighbour, RandomSource random) {
        if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state.setValue(PROPERTY_BY_DIRECTION.get(side), joins(level, pos, there, neighbour, side));
    }

    // ---- the wrench ----

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!NodeThings.isWrench(stack) || !player.mayBuild()) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        // An arm reaches further out than the middle part is wide, so this is right for both.
        Vec3 at = hit.getLocation().subtract(Vec3.atCenterOf(pos));
        if (player instanceof ServerPlayer server) turn(level, pos, Direction.getApproximateNearest(at), server);
        return InteractionResult.SUCCESS;
    }

    /** Sets the end at this side to the next thing it can do. */
    private void turn(Level level, BlockPos pos, Direction side, ServerPlayer player) {
        BlockPos there = pos.relative(side);
        if (!level.isLoaded(there) || !(level.getBlockEntity(pos) instanceof PipeBlockEntity<?> pipe)) return;
        BlockState neighbour = level.getBlockState(there);
        String message;
        if (neighbour.is(this) && level.getBlockEntity(there) instanceof PipeBlockEntity<?> other) {
            // Between two pipes there is only on and off, and both always agree.
            boolean on = pipe.end(side) == PipeEnd.OFF || other.end(side.getOpposite()) == PipeEnd.OFF;
            pipe.setEnd(side, on ? PipeEnd.IN : PipeEnd.OFF);
            other.setEnd(side.getOpposite(), on ? PipeEnd.IN : PipeEnd.OFF);
            message = on ? "joined" : "split";
        } else if (fits(level, there, side.getOpposite())) {
            pipe.setEnd(side, pipe.end(side).next());
            message = pipe.end(side) == PipeEnd.OFF ? "off" : message(pipe.end(side));
        } else {
            pipe.setEnd(side, PipeEnd.IN);
            message = "nothing";
        }
        level.setBlockAndUpdate(pos, connected(level.getBlockState(pos), level, pos));
        level.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.6F, pipe.end(side) == PipeEnd.OFF ? 0.8F : 1.3F);
        player.sendOverlayMessage(Component.translatable("message.scultech.pipe." + message, neighbour.getBlock().getName()));
    }

    private String message(PipeEnd end) {
        return kind + "." + end.name().toLowerCase(Locale.ROOT);
    }

    /** Called when a player has put this pipe onto a block: the first one of a line empties that block, everything else gets filled. */
    final void placedOnto(Level level, BlockPos pos, Direction side, ServerPlayer player) {
        BlockPos there = pos.relative(side);
        BlockState neighbour = level.getBlockState(there);
        if (neighbour.is(this) || !fits(level, there, side.getOpposite()) || !(level.getBlockEntity(pos) instanceof PipeBlockEntity<?> pipe)) return;
        PipeLine<?> line = pipe.line();
        if (line == null || line.pulls()) return;
        pipe.setEnd(side, PipeEnd.OUT);
        player.sendOverlayMessage(Component.translatable("message.scultech.pipe." + message(PipeEnd.OUT), neighbour.getBlock().getName()));
    }

    /** The caps of ends that are off, so that the wrench finds them again. As wide as an arm: a cap wider than the middle would be hit on the wrong side. */
    private static final Map<Direction, VoxelShape> CAPS = Shapes.rotateAll(Block.boxZ(6, 3.4, 5));

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = super.getShape(state, level, pos, context);
        if (level.getBlockEntity(pos) instanceof PipeBlockEntity<?> pipe) {
            for (Direction side : Direction.values()) if (pipe.end(side) == PipeEnd.OFF) shape = Shapes.or(shape, CAPS.get(side));
        }
        return shape;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return super.getShape(state, level, pos, context);
    }

    // ---- like any other thin block ----

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(state);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return state.getFluidState().isEmpty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Map.Entry<Direction, BooleanProperty> side : PROPERTY_BY_DIRECTION.entrySet()) {
            turned = turned.setValue(PROPERTY_BY_DIRECTION.get(rotation.rotate(side.getKey())), state.getValue(side.getValue()));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state;
        for (Map.Entry<Direction, BooleanProperty> side : PROPERTY_BY_DIRECTION.entrySet()) {
            turned = turned.setValue(PROPERTY_BY_DIRECTION.get(mirror.mirror(side.getKey())), state.getValue(side.getValue()));
        }
        return turned;
    }
}
