package dev.scultech.machine;

import dev.scultech.cradle.CradleBlock;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * All loaded pipes of one kind that hang together, and the blocks they touch.
 *
 * <p>Pipes hold nothing: whatever goes in reaches the blocks at other ends in the same transaction, or stays where it was. So nothing can be
 * lost, doubled, or saved in the wrong chunk. A line is never changed. When a pipe comes, goes, or joins something else it becomes invalid, and
 * the next one who needs it walks the pipes again. An unloaded chunk is simply where the walk ends.
 */
abstract class PipeLine<H> extends SnapshotJournal<PipeLine.State> {
    /** An end where nothing moves waits longer each time, up to this many ticks. */
    static final int LONGEST_WAIT = 40;

    /** One neighbouring block, however many sides of it are connected. Both halves of a double chest or of a cradle are one. */
    static final class Machine {
        /** Has given us something, has taken something from us. Both together make it a battery. */
        boolean gives, takes;
    }

    /** One end of the line at one side of a block. */
    static final class Outlet<H> {
        final Machine machine;
        /** Place in {@link #outlets}. */
        private int index;
        final BlockCapabilityCache<H, @Nullable Direction> target;
        private final BlockCapability<H, @Nullable Direction> capability;
        /** Only for ends that take things out of the block. */
        private long nextPull;
        private int wait;

        private Outlet(Machine machine, BlockCapability<H, @Nullable Direction> capability, BlockCapabilityCache<H, @Nullable Direction> target) {
            this.capability = capability;
            this.machine = machine;
            this.target = target;
        }
    }

    /** What a rollback has to undo. moved: in this tick. first: who is served first next time. carried: what went through last. */
    record State(long tick, int moved, int first, @Nullable Object carried) {}

    interface Offer<H> {
        /** Returns how much was taken. */
        int insert(H target, int amount);
    }

    protected final ServerLevel level;
    protected final List<PipeBlockEntity<H>> pipes = new ArrayList<>();
    /** Where things can go. */
    protected final List<Outlet<H>> outlets = new ArrayList<>();
    private boolean valid = true, pulls;
    /** Where the walk ended at an unloaded chunk. Such a chunk may only have been out of range for a while, and then comes back without onLoad. */
    private final List<BlockPos> cut = new ArrayList<>();
    private long nextLook;
    /** True while things are being handed on. Then nothing more is taken in: another mod's pipe leads back into us. */
    protected boolean busy;
    /** What is being emptied right now. A block of another mod may show the same storage at another place: then things would only go round. */
    private @Nullable H emptied;
    protected State state = new State(-1, 0, 0, null);

    protected PipeLine(ServerLevel level) {
        this.level = level;
    }

    static <H> PipeLine<H> around(ServerLevel level, PipeBlockEntity<H> start) {
        PipeLine<H> line = start.newLine(level);
        Long2ObjectOpenHashMap<Machine> machines = new Long2ObjectOpenHashMap<>();
        ArrayDeque<PipeBlockEntity<H>> open = new ArrayDeque<>();
        start.line = line;
        open.add(start);
        while (!open.isEmpty()) {
            PipeBlockEntity<H> pipe = open.remove();
            line.pipes.add(pipe);
            for (Direction side : Direction.values()) {
                pipe.beside[side.ordinal()] = null;
                if (!pipe.joins(side)) continue;
                BlockPos there = pipe.getBlockPos().relative(side);
                if (!loaded(level, there)) {
                    line.cut.add(there);
                    continue;
                }
                PipeBlockEntity<?> neighbour = PipeBlockEntity.at(level, there);
                if (neighbour == null || neighbour.getType() != pipe.getType()) {
                    Outlet<H> outlet = new Outlet<>(machines.computeIfAbsent(whole(level, there).asLong(), var -> new Machine()), pipe.capability(),
                            BlockCapabilityCache.create(pipe.capability(), level, there, side.getOpposite(), () -> line.valid, () -> {}));
                    pipe.beside[side.ordinal()] = outlet;
                    if (pipe.end(side) == PipeEnd.OUT) {
                        line.pulls = true;
                        outlet.wait = line.interval();
                        outlet.nextPull = level.getGameTime() + outlet.wait + Math.floorMod(there.hashCode(), outlet.wait); // not all lines in one tick
                    } else {
                        outlet.index = line.outlets.size();
                        line.outlets.add(outlet);
                    }
                    continue;
                }
                @SuppressWarnings("unchecked") // the same type of block entity
                PipeBlockEntity<H> next = (PipeBlockEntity<H>) neighbour;
                if (next.line != line) {
                    next.line = line;
                    open.add(next);
                }
            }
        }
        return line;
    }

    /** The place that stands for all of this block. */
    private static BlockPos whole(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
            return other.compareTo(pos) < 0 ? other : pos;
        }
        return state.getBlock() instanceof CradleBlock ? CradleBlock.basin(pos, state) : pos;
    }

    /** Null as well where blocks do not tick: only around ticking chunks all neighbours are loaded, and a double chest would load its other half. */
    private @Nullable H handler(Outlet<H> outlet) {
        BlockPos pos = outlet.target.pos();
        if (!valid || !level.shouldTickBlocksAt(pos)) return null;
        // Half of a double chest hands out both halves, and its cache is not told when only the other one is loaded again. See FlowEnd.handler.
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) return level.getCapability(outlet.capability, pos, outlet.target.context());
        return outlet.target.getCapability();
    }

    final boolean isValid() {
        return valid;
    }

    private static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    /** Is there more of it now than when it was walked? Looks once a second. */
    final boolean grown() {
        long now = level.getGameTime();
        if (cut.isEmpty() || now < nextLook) return false;
        nextLook = now + 20;
        for (BlockPos pos : cut) if (loaded(level, pos)) return true;
        return false;
    }

    final void invalidate() {
        valid = false;
    }

    final int size() {
        return pipes.size();
    }

    /** Has it an end that takes things out of a block? */
    final boolean pulls() {
        return pulls;
    }

    /** Equal shares for everyone who still wants some. Returns what nobody wanted. The caller puts {@link #nextFirst} into the state. */
    protected final int share(@Nullable Outlet<H> from, int left, Offer<H> offer) {
        int size = outlets.size();
        nextFirst = state.first;
        List<Outlet<H>> hungry = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            Outlet<H> outlet = outlets.get((state.first + i) % size);
            if (from == null || mayGive(from, outlet)) hungry.add(outlet);
        }
        while (left > 0 && !hungry.isEmpty()) {
            int share = Math.max(1, left / hungry.size());
            List<Outlet<H>> stillHungry = new ArrayList<>(hungry.size());
            for (Outlet<H> outlet : hungry) {
                if (left == 0) break;
                int offered = Math.min(share, left);
                int taken = give(outlet, offered, offer);
                left -= taken;
                if (taken == offered) stillHungry.add(outlet);
            }
            hungry = stillHungry;
        }
        return left;
    }

    protected int nextFirst;

    protected final int give(Outlet<H> outlet, int amount, Offer<H> offer) {
        H target = handler(outlet);
        int taken = target == null || target == emptied ? 0 : offer.insert(target, amount);
        if (taken <= 0) return 0;
        outlet.machine.takes = true;
        nextFirst = (outlet.index + 1) % outlets.size();
        return taken;
    }

    /** A battery may fill consumers, but never something that gives as well: two batteries would pass the same energy around for ever. */
    protected boolean mayGive(Outlet<H> from, Outlet<H> to) {
        return to.machine != from.machine && !(from.machine.takes && to.machine.gives);
    }

    @Override
    protected State createSnapshot() {
        return state;
    }

    @Override
    protected void revertToSnapshot(State snapshot) {
        state = snapshot;
    }

    protected final void moved(int amount, @Nullable Object what, TransactionContext transaction) {
        updateSnapshots(transaction);
        long now = level.getGameTime();
        state = new State(now, (state.tick == now ? state.moved : 0) + amount, nextFirst, what);
    }

    // ---- ends that take things out of a block ----

    /** Ticks between two turns of an end. */
    protected abstract int interval();

    /** Moves one batch out of this block. Returns after how many ticks the next one is allowed, 0 if nothing moved. */
    protected abstract int pull(Outlet<H> source, H block);

    final void pull(Outlet<H> source, long now) {
        if (now < source.nextPull) return;
        int next = 0;
        if (!outlets.isEmpty() && !busy && (emptied = handler(source)) != null) {
            try {
                next = pull(source, emptied);
            } finally {
                emptied = null;
            }
        }
        source.wait = next > 0 ? next : Math.min(LONGEST_WAIT, source.wait * 2);
        source.nextPull = now + source.wait;
    }

    /** Pipes with such an end. Only they cost anything while nobody pushes. */
    private static final Map<ServerLevel, Set<PipeBlockEntity<?>>> PULLING = new HashMap<>();

    static void watch(ServerLevel level, PipeBlockEntity<?> pipe, boolean pulls) {
        if (pulls) {
            PULLING.computeIfAbsent(level, var -> new LinkedHashSet<>()).add(pipe);
            return;
        }
        Set<PipeBlockEntity<?>> pulling = PULLING.get(level);
        if (pulling != null && pulling.remove(pipe) && pulling.isEmpty()) PULLING.remove(level);
    }

    static void afterLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) return;
        Set<PipeBlockEntity<?>> pulling = PULLING.get(level);
        if (pulling == null) return;
        for (PipeBlockEntity<?> pipe : List.copyOf(pulling)) if (!pipe.isRemoved()) pipe.pull(level.getGameTime());
    }

    static void levelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) PULLING.remove(level);
    }
}
