package dev.scultech.gantry;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Only there to be drawn. Sits in the lowest part. */
public final class GantryArmBlockEntity extends BlockEntity {
    public GantryArmBlockEntity(BlockPos pos, BlockState state) {
        super(Gantry.ARM_ENTITY.get(), pos, state);
    }
}
