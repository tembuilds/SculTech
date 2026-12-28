package dev.scultech.logistics;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import org.jspecify.annotations.Nullable;

/** One loaded node in the ready lists of one channel. Thrown away with the lists when anything about the node changes. */
final class FlowEnd<H, R> {
    final ServerLevel level;
    final Node node;
    final Link link;
    final Predicate<R> filter;
    /** Something in it threw an exception. Left alone until the node changes. */
    boolean broken;

    /** @param id stands for it during one turn of one channel. Items are slow to hash. */
    record Good<R>(R what, int id) {}

    private final FlowCargo<H, R> cargo;
    private @Nullable BlockCapabilityCache<H, @Nullable Direction> cache;

    // ---- what happened in this turn
    private int turn = -1;
    int given, taken;
    /** When the last wave ran from here, see {@link NodeSigns}. */
    long waved = Long.MIN_VALUE / 2;
    /** What it did not take, and in which amount. By {@link Good#id}. */
    private final Int2IntOpenHashMap refused = new Int2IntOpenHashMap();

    FlowEnd(FlowCargo<H, R> cargo, ServerLevel level, Node node, Link link, Predicate<R> filter) {
        this.cargo = cargo;
        this.level = level;
        this.node = node;
        this.link = link;
        this.filter = filter;
    }

    void inTurn(int now) {
        if (turn == now) return;
        turn = now;
        given = taken = 0;
        refused.clear();
    }

    boolean wants(Good<R> good, int amount) {
        return amount > refused.get(good.id) && filter.test(good.what);
    }

    void refuse(Good<R> good, int amount) {
        refused.put(good.id, cargo.allAmountsAlike() ? Integer.MAX_VALUE : amount);
    }

    /**
     * What the host offers right now, null if there is nothing to do here. Never loads a chunk: only chunks whose blocks tick take part, because
     * a double chest looks at its neighbour, and only around those all neighbours are loaded.
     */
    @Nullable H handler() {
        if (broken || !level.shouldTickBlocksAt(node.pos())) return null;
        if (Nodes.at(level, node.pos(), node.face()) != node && !(level.getBlockEntity(node.pos()) instanceof SculkCoilBlockEntity coil && coil.joined() == node)) { // gone, changed or unloaded since the lists were made
            Flow.changed(node.owner());
            return null;
        }
        if (!Nodes.check(level, node)) return null;
        // Half of a double chest hands out both halves, but nobody tells its cache when only the other one is loaded again or replaced without a block update.
        BlockState state = level.getBlockState(node.pos());
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) return level.getCapability(cargo.capability, node.pos(), node.face());
        if (cache == null) cache = BlockCapabilityCache.create(cargo.capability, level, node.pos(), node.face());
        return cache.getCapability();
    }

    /** Would things only go round in a circle? Two nodes on one block, or on the halves of a double chest. */
    boolean sameHost(FlowEnd<H, R> other) {
        BlockPos pos = node.pos(), there = other.node.pos();
        if (pos.equals(there)) return true;
        if (pos.distManhattan(there) != 1) return false;
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE && ChestBlock.getConnectedBlockPos(pos, state).equals(there);
    }

    /**
     * The rule against shuffling for ever: a node that gives and takes fills only nodes that never give, or nodes on BOTH with a higher priority.
     * So inside one channel things only ever move up, and come to rest.
     */
    boolean mayFill(FlowEnd<H, R> target) {
        return link.mode() != Mode.BOTH || target.link.mode() == Mode.INSERT || target.link.priority() > link.priority();
    }
}
