package dev.scultech.machine;

import dev.scultech.logistics.Pipes;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/** An item pipe or a fluid pipe. */
public final class ResourcePipeBlockEntity<R extends Resource> extends PipeBlockEntity<ResourceHandler<R>> {
    private final BlockCapability<ResourceHandler<R>, @Nullable Direction> capability;
    private final R nothing;
    private final boolean fluid;
    private final Port[] ports; // one per side, the last for callers without a side

    private ResourcePipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, BlockCapability<ResourceHandler<R>, @Nullable Direction> capability,
            R nothing, boolean fluid) {
        super(type, pos, state);
        this.capability = capability;
        this.nothing = nothing;
        this.fluid = fluid;
        @SuppressWarnings("unchecked")
        Port[] made = (Port[]) java.lang.reflect.Array.newInstance(Port.class, SIDES + 1);
        ports = made;
        for (Direction side : Direction.values()) ports[side.ordinal()] = new Port(side);
        ports[SIDES] = new Port(null);
    }

    public static ResourcePipeBlockEntity<ItemResource> item(BlockPos pos, BlockState state) {
        return new ResourcePipeBlockEntity<>(Pipes.ITEM_PIPE_ENTITY.get(), pos, state, Capabilities.Item.BLOCK, ItemResource.EMPTY, false);
    }

    public static ResourcePipeBlockEntity<FluidResource> fluid(BlockPos pos, BlockState state) {
        return new ResourcePipeBlockEntity<>(Pipes.FLUID_PIPE_ENTITY.get(), pos, state, Capabilities.Fluid.BLOCK, FluidResource.EMPTY, true);
    }

    public @Nullable ResourceHandler<R> port(@Nullable Direction side) {
        return side == null ? ports[SIDES] : end(side) == PipeEnd.OFF ? null : ports[side.ordinal()];
    }

    @Override
    protected PipeLine<ResourceHandler<R>> newLine(ServerLevel level) {
        return new ResourceLine<>(level, fluid);
    }

    @Override
    protected BlockCapability<ResourceHandler<R>, @Nullable Direction> capability() {
        return capability;
    }

    /** What came in, and in which stretch of {@link ResourceLine#INTERVAL} ticks. */
    private record Pushed(long time, int amount) {}

    /** What a neighbour sees: always empty. What it pushes goes straight on to other ends in the same transaction, or is refused. */
    private final class Port extends SnapshotJournal<Pushed> implements ResourceHandler<R> {
        private final @Nullable Direction side;
        private Pushed pushed = new Pushed(0, 0);

        private Port(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int insert(int index, R what, int amount, TransactionContext transaction) {
            Objects.checkIndex(index, 1);
            if (amount < 0 || what.isEmpty()) throw new IllegalArgumentException(amount + " of " + what);
            if (!(line() instanceof ResourceLine<R> line)) return 0;
            long time = level.getGameTime() / ResourceLine.INTERVAL;
            int limit = ResourceLine.limit(fluid);
            // As fast as an end that pulls. A bucket at once counts for the time after it, too.
            int used = (int) Math.max(0, pushed.amount - limit * (time - pushed.time));
            int room = used == 0 ? ResourceLine.most(fluid) : limit - used;
            int given = line.insert(side == null ? null : beside[side.ordinal()], what, Math.min(amount, room), transaction);
            if (given > 0) {
                updateSnapshots(transaction);
                pushed = new Pushed(time, used + given);
            }
            return given;
        }

        @Override
        public int extract(int index, R what, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public R getResource(int index) {
            return nothing;
        }

        @Override
        public long getAmountAsLong(int index) {
            return 0;
        }

        @Override
        public long getCapacityAsLong(int index, R what) {
            return ResourceLine.most(fluid); // not 0: some would call that full
        }

        @Override
        public boolean isValid(int index, R what) {
            return true;
        }

        @Override
        protected Pushed createSnapshot() {
            return pushed;
        }

        @Override
        protected void revertToSnapshot(Pushed before) {
            pushed = before;
        }
    }
}
