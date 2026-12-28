package dev.scultech.machine;

import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** A machine of one block with nothing special about its block. */
public class SimpleMachineBlock extends MachineBlock {
    public SimpleMachineBlock(Properties properties, Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type) {
        super(properties, type);
    }
}
