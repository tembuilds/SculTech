package dev.scultech.machine;

import dev.scultech.ModConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

public class FluxConduitBlockEntity extends PipeBlockEntity<EnergyHandler> {
    private final Port[] ports = new Port[SIDES + 1]; // one per side, the last for callers without a side

    public FluxConduitBlockEntity(BlockPos pos, BlockState state) {
        super(Machines.FLUX_CONDUIT_ENTITY.get(), pos, state);
        for (Direction side : Direction.values()) ports[side.ordinal()] = new Port(side);
        ports[SIDES] = new Port(null);
    }

    public @Nullable EnergyHandler port(@Nullable Direction side) {
        return side == null ? ports[SIDES] : end(side) == PipeEnd.OFF ? null : ports[side.ordinal()];
    }

    @Override
    protected PipeLine<EnergyHandler> newLine(ServerLevel level) {
        return new ConduitNetwork(level);
    }

    @Override
    protected BlockCapability<EnergyHandler, @Nullable Direction> capability() {
        return Capabilities.Energy.BLOCK;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel && getBlockState().getValue(FluxConduitBlock.FLOW) > 0) line(); // saved while it glowed: a new line puts that right
    }

    /** What a neighbour sees. Energy goes straight through to whoever wants it, in the same transaction. */
    private final class Port implements EnergyHandler {
        private final @Nullable Direction side;

        private Port(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount < 0) throw new IllegalArgumentException("negative amount " + amount);
            return amount == 0 || !(line() instanceof ConduitNetwork network) ? 0 : network.insert(side == null ? null : beside[side.ordinal()], amount, transaction);
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public long getAmountAsLong() {
            return 0;
        }

        @Override
        public long getCapacityAsLong() {
            return ModConfig.SYNCED.pipeEnergy.getAsInt(); // not 0: some would call that full
        }
    }
}
