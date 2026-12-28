package dev.scultech.machine;

import dev.scultech.ModConfig;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/** A line of item pipes or of fluid pipes. The limit is for each end that takes things out of a block. */
final class ResourceLine<R extends Resource> extends PipeLine<ResourceHandler<R>> {
    static final int INTERVAL = 10;
    /** Cauldrons only give and take whole buckets. An end that could move nothing less tries one, and rests longer afterwards. */
    private static final int BUCKET = 1_000;
    /** After this many quiet ticks another fluid may use the line. */
    private static final int RINSE = 40;

    private final boolean fluid;

    ResourceLine(ServerLevel level, boolean fluid) {
        super(level);
        this.fluid = fluid;
    }

    /** What one end may move in {@link #INTERVAL} ticks. */
    static int limit(boolean fluid) {
        return (fluid ? ModConfig.SYNCED.pipeFluid : ModConfig.SYNCED.pipeItems).getAsInt();
    }

    /** What one end may move at once if it has been quiet. */
    static int most(boolean fluid) {
        return fluid ? Math.max(BUCKET, limit(true)) : limit(false);
    }

    /** Hands this on to other ends, all in this transaction. Returns how much they took. */
    int insert(@Nullable Outlet<ResourceHandler<R>> from, R what, int amount, TransactionContext transaction) {
        if (busy || amount <= 0 || outlets.isEmpty()) return 0;
        if (fluid && state.carried() != null && !what.equals(state.carried()) && level.getGameTime() - state.tick() < RINSE) return 0;
        if (from != null) from.machine.gives = true;
        Offer<ResourceHandler<R>> offer = (target, offered) -> target.insert(what, offered, transaction);
        int left;
        busy = true;
        try {
            left = share(from, amount, offer);
            if (fluid && left == amount) { // a share may have been too small for a cauldron
                for (Outlet<ResourceHandler<R>> outlet : outlets) {
                    if (left > 0 && (from == null || mayGive(from, outlet))) left -= give(outlet, left, offer);
                }
            }
        } finally {
            busy = false;
        }
        if (left < amount) moved(amount - left, what, transaction);
        return amount - left;
    }

    @Override
    protected int interval() {
        return INTERVAL;
    }

    @Override
    protected int pull(Outlet<ResourceHandler<R>> source, ResourceHandler<R> block) {
        int limit = limit(fluid), moved = move(source, block, limit);
        if (moved == 0 && most(fluid) > limit) moved = move(source, block, most(fluid));
        return moved == 0 ? 0 : Math.max(INTERVAL, Math.ceilDiv(moved * INTERVAL, limit));
    }

    /** Each kind of thing in a transaction of its own: what went in is taken out exactly, or neither happens. */
    private int move(Outlet<ResourceHandler<R>> source, ResourceHandler<R> block, int limit) {
        int left = limit;
        Set<R> tried = new HashSet<>();
        for (int slot = 0; left > 0 && isValid() && slot < block.size(); slot++) {
            R what = block.getResource(slot);
            if (what.isEmpty() || !tried.add(what)) continue;
            int there;
            try (Transaction look = Transaction.openRoot()) {
                there = block.extract(what, left, look);
            }
            if (there <= 0) continue;
            try (Transaction transaction = Transaction.openRoot()) {
                int given = insert(source, what, there, transaction);
                if (given <= 0 || block.extract(what, given, transaction) != given) continue;
                transaction.commit();
                left -= given;
            }
        }
        return limit - left;
    }
}
