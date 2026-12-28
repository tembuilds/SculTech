package dev.scultech.logistics;

import dev.scultech.SculTech;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Coils that keep their chunk loaded. The world remembers it, so after a restart they are there again without a player. */
final class CoilChunks {
    private static final TicketController TICKETS = new TicketController(SculTech.id("sculk_coil"), (level, held) -> {
        for (BlockPos pos : held.getBlockTickets().keySet()) CoilChunks.held.add(GlobalPos.of(level.dimension(), pos.immutable()));
    });
    /** From the last session. The coil may be gone since, removed without the game, and nobody would ever let go of its chunk. */
    private static final Set<GlobalPos> held = new HashSet<>();

    static void register(IEventBus modBus) {
        modBus.addListener((RegisterTicketControllersEvent event) -> event.register(TICKETS));
        NeoForge.EVENT_BUS.addListener(CoilChunks::tick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> held.clear());
    }

    static void hold(ServerLevel level, BlockPos pos, boolean hold) {
        TICKETS.forceChunk(level, pos.immutable(), pos.getX() >> 4, pos.getZ() >> 4, hold, false);
    }

    private static void tick(ServerTickEvent.Post event) {
        if (held.isEmpty()) return;
        held.removeIf(at -> {
            ServerLevel level = event.getServer().getLevel(at.dimension());
            if (level == null) return true;
            if (level.getChunkSource().getChunkNow(at.pos().getX() >> 4, at.pos().getZ() >> 4) == null) return false; // soon
            if (!(level.getBlockEntity(at.pos()) instanceof SculkCoilBlockEntity)) hold(level, at.pos(), false); // a coil decides for itself
            return true;
        });
    }

    private CoilChunks() {}
}
