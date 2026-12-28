package dev.scultech.machine;

import dev.scultech.logistics.SculkCoil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.neoforge.capabilities.Capabilities;

/** The energy pipe. See {@link ConduitNetwork}. */
public class FluxConduitBlock extends BasePipeBlock {
    /** 0 = dark, 1 = a trickle, 2 = plenty. */
    public static final IntegerProperty FLOW = IntegerProperty.create("flow", 0, 2);

    public FluxConduitBlock(Properties properties) {
        super("energy", properties);
        registerDefaultState(defaultBlockState().setValue(FLOW, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FLOW);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluxConduitBlockEntity(pos, state);
    }

    @Override
    protected boolean fits(Level level, BlockPos pos, Direction side) {
        return level.getCapability(Capabilities.Energy.BLOCK, pos, side) != null && !level.getBlockState(pos).is(SculkCoil.BLOCK); // only nodes feed that one
    }
}
