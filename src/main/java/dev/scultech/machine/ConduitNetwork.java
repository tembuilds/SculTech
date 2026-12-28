package dev.scultech.machine;

import dev.scultech.ModConfig;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/** A line of flux conduits. Its limit is for the whole line, and it glows. */
final class ConduitNetwork extends PipeLine<EnergyHandler> {
    /** The glow is judged this often, by the average since the last time. */
    private static final int GLOW_TICKS = 10, PLENTY = 400;

    private long sinceGlow;
    private int shownFlow = -1, dark;
    private final long born;

    ConduitNetwork(ServerLevel level) {
        super(level);
        born = level.getGameTime();
        glows(); // to put its glow right
    }

    int insert(@Nullable Outlet<EnergyHandler> from, int amount, TransactionContext transaction) {
        if (busy) return 0;
        int left = Math.min(amount, room());
        if (left <= 0) return 0;
        if (from != null) from.machine.gives = true;
        int given;
        busy = true;
        try {
            given = left - share(from, left, (target, offered) -> target.insert(offered, transaction));
        } finally {
            busy = false;
        }
        if (given > 0) moved(given, null, transaction);
        return given;
    }

    /** What may still go through in this tick. */
    private int room() {
        return ModConfig.SYNCED.pipeEnergy.getAsInt() - (state.tick() == level.getGameTime() ? state.moved() : 0);
    }

    @Override
    protected int interval() {
        return 1;
    }

    @Override
    protected int pull(Outlet<EnergyHandler> source, EnergyHandler block) {
        int there = 0;
        if (room() > 0) try (Transaction look = Transaction.openRoot()) {
            there = block.extract(room(), look);
        }
        if (there <= 0) return 0;
        try (Transaction transaction = Transaction.openRoot()) {
            int given = insert(source, there, transaction);
            if (given <= 0 || block.extract(given, transaction) != given) return 0;
            transaction.commit();
        }
        return 1;
    }

    @Override
    protected void onRootCommit(State before) {
        sinceGlow += state.moved() - (before.tick() == state.tick() ? before.moved() : 0);
        glows();
    }

    // ---- the glow ----

    /** Networks that glow, or whose glow has to be put right. */
    private static final Map<ServerLevel, Set<ConduitNetwork>> GLOWING = new HashMap<>();

    private void glows() {
        GLOWING.computeIfAbsent(level, var -> new LinkedHashSet<>()).add(this);
    }

    static void afterLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % GLOW_TICKS != 0) return;
        Set<ConduitNetwork> glowing = GLOWING.get(level);
        if (glowing == null) return;
        for (ConduitNetwork network : List.copyOf(glowing)) {
            if (!network.updateGlow()) glowing.remove(network);
        }
    }

    static void levelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) GLOWING.remove(level);
    }

    /** Returns false once it is dark. */
    private boolean updateGlow() {
        boolean replaced = !isValid();
        if (!replaced && level.getGameTime() - born < GLOW_TICKS) return true; // too young to tell
        int flow = replaced || sinceGlow == 0 ? 0 : sinceGlow < PLENTY * GLOW_TICKS ? 1 : 2;
        sinceGlow = 0;
        dark = flow == 0 ? dark + 1 : 0;
        if (!replaced && shownFlow > 0 && flow == 0 && dark < 3) return true; // a short pause is no reason to flicker
        if (flow != shownFlow || replaced) {
            shownFlow = flow;
            boolean away = false;
            for (PipeBlockEntity<EnergyHandler> conduit : pipes) {
                if (conduit.isRemoved() || conduit.line != this) continue; // gone, or already part of a newer network
                if (PipeBlockEntity.at(level, conduit.getBlockPos()) != conduit) { // its chunk is on the way out, and setBlock would load it. It may come back as it is
                    away = true;
                    continue;
                }
                BlockState state = conduit.getBlockState();
                if (state.getValue(FluxConduitBlock.FLOW) != flow) {
                    level.setBlock(conduit.getBlockPos(), state.setValue(FluxConduitBlock.FLOW, flow), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
            if (away) { // again next time
                shownFlow = -1;
                return true;
            }
        }
        return flow > 0;
    }
}
