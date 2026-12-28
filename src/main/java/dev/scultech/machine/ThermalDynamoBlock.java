package dev.scultech.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

public class ThermalDynamoBlock extends MachineBlock {
    public ThermalDynamoBlock(Properties properties) {
        super(properties, Machines.THERMAL_DYNAMO_ENTITY);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (level.getBlockEntity(pos) instanceof ThermalDynamoBlockEntity dynamo) dynamo.neighboursChanged();
    }
}
