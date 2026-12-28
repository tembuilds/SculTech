package dev.scultech.machine;

import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jspecify.annotations.Nullable;

/** Item pipe and fluid pipe. See {@link ResourceLine}. */
public final class ResourcePipeBlock extends BasePipeBlock {
    private final BlockCapability<?, @Nullable Direction> capability;
    private final BiFunction<BlockPos, BlockState, BlockEntity> entity;

    public ResourcePipeBlock(String kind, BlockCapability<?, @Nullable Direction> capability, BiFunction<BlockPos, BlockState, BlockEntity> entity, Properties properties) {
        super(kind, properties);
        this.capability = capability;
        this.entity = entity;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return entity.apply(pos, state);
    }

    @Override
    protected boolean fits(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        // Half a chest at the edge of the loaded world: to answer, it would load the chunk of its other half.
        if (capability == Capabilities.Item.BLOCK && state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                && !level.isLoaded(ChestBlock.getConnectedBlockPos(pos, state))) return true;
        return level.getCapability(capability, pos, side) != null;
    }

    /** Knows which block it was put onto. */
    public static final class PipeItem extends BlockItem {
        public PipeItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void onBlockPlacedBy(BlockPlaceContext context, Level level, BlockPos pos, BlockState state, @Nullable Player placer, ItemStack stack) {
            if (placer instanceof ServerPlayer player && !context.replacingClickedOnBlock() && state.getBlock() instanceof ResourcePipeBlock pipe) {
                pipe.placedOnto(level, pos, context.getClickedFace().getOpposite(), player);
            }
        }
    }
}
