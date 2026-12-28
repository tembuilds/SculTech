package dev.scultech.logistics;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * Moves things between the nodes. Here: which channel works when, and with how much of the budget. The work itself is in {@link FlowChannel}.
 * Nothing in here is saved, all of it can be made again from {@link Networks} and the loaded chunks. Server thread only.
 */
public final class Flow {
    /** A channel does this many pairs before the next one gets a chance. */
    private static final int SLICE = 64;

    private record Key(int channel, ResourceKey<Level> dimension) {}

    private static final Map<UUID, Map<Key, FlowChannel<?, ?>>> CHANNELS = new HashMap<>();
    private static final Set<UUID> CHANGED = new HashSet<>();
    /**
     * Making the lists of this many ends takes about a millisecond, and a turn that is not finished starts again. So a large network waits a little
     * before it does that again, however quickly somebody clicks or chunks load. Until then the old lists are used; nodes that changed do nothing,
     * see {@link FlowEnd#handler}.
     */
    private static final int LARGE = 1_000, REST = 20;
    private static final Map<UUID, Integer> RESTING = new HashMap<>();
    /** Channels whose turn it is. The order stays from tick to tick, so nobody starves. */
    private static final ArrayDeque<FlowChannel<?, ?>> QUEUE = new ArrayDeque<>();
    /** Nodes whose host threw an exception, as they were then. */
    private static final Map<NodePos, Node> BROKEN = new HashMap<>();
    /** Loaded coils. They need no node to be on a channel. */
    static final Set<SculkCoilBlockEntity> COILS = new HashSet<>();
    private static int now;

    /** Channels, nodes or links of this network changed. Cheap, may come many times per tick. */
    static void changed(UUID owner) {
        CHANGED.add(owner);
    }

    static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(Flow::tick);
        NeoForge.EVENT_BUS.addListener(Flow::chunkUnloaded); // loading comes through Nodes.chunkLoaded
        NeoForge.EVENT_BUS.addListener(Flow::levelUnloaded);
        NeoForge.EVENT_BUS.addListener(Flow::stopped);
    }

    static int interval() {
        return ModConfig.SYNCED.networkInterval.get();
    }

    private static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        // An open transaction would be the bug of somebody else. Every transfer would fail, and we would blame the nodes.
        if (!server.tickRateManager().runsNormally() || Transaction.getLifecycle() != Transaction.Lifecycle.NONE) return;
        now++;
        if (!CHANGED.isEmpty()) {
            for (UUID owner : List.copyOf(CHANGED)) {
                if (RESTING.getOrDefault(owner, now) > now) continue;
                CHANGED.remove(owner);
                int size = rebuild(server, owner);
                if (size < LARGE) RESTING.remove(owner);
                else RESTING.put(owner, now + Math.clamp(size / LARGE, REST, 2 * REST));
            }
        }
        for (Map<Key, FlowChannel<?, ?>> network : CHANNELS.values()) {
            for (FlowChannel<?, ?> channel : network.values()) {
                if (channel.queued || channel.due > now) continue;
                channel.queued = true;
                QUEUE.add(channel);
            }
        }
        int left = ModConfig.SYNCED.networkBudget.get() * FlowChannel.PAIR;
        while (left > 0 && !QUEUE.isEmpty()) {
            FlowChannel<?, ?> channel = QUEUE.remove();
            if (channel.due > now) { // changed while it waited
                channel.queued = false;
                continue;
            }
            left -= Math.max(1, channel.run(now, Math.min(left, SLICE * FlowChannel.PAIR)));
            if (channel.finished()) channel.queued = false;
            else QUEUE.add(channel);
        }
    }

    /** Returns how many ends it had to make. */
    private static int rebuild(MinecraftServer server, UUID owner) {
        // A node that is not the one that failed may try again, also one that was put in its place.
        BROKEN.entrySet().removeIf(old -> {
            ServerLevel level = old.getValue().owner().equals(owner) ? server.getLevel(old.getKey().dimension()) : null;
            return level != null && !old.getValue().equals(Nodes.at(level, old.getKey().pos(), old.getKey().face()));
        });
        Network network = Networks.of(server).get(owner);
        Map<Key, List<Map.Entry<Node, ServerLevel>>> members = new HashMap<>();
        if (network != null) {
            BiConsumer<Node, ServerLevel> add = (node, level) -> node.links().forEach((id, link) -> {
                if (link.mode() != Mode.OFF && network.channel(id) != null)
                    members.computeIfAbsent(new Key(id, level.dimension()), var -> new ArrayList<>()).add(Map.entry(node, level));
            });
            for (SculkCoilBlockEntity coil : COILS) {
                if (coil.joined() != null && coil.joined().owner().equals(owner)) add.accept(coil.joined(), (ServerLevel) coil.getLevel());
            }
            network.nodes().forEach((at, channels) -> {
                ServerLevel level = channels.isEmpty() ? null : server.getLevel(at.dimension());
                Node node = level == null ? null : Nodes.at(level, at.pos(), at.face());
                if (node != null) add.accept(node, level);
            });
        }
        Map<Key, FlowChannel<?, ?>> channels = CHANNELS.computeIfAbsent(owner, var -> new HashMap<>());
        channels.entrySet().removeIf(old -> !members.containsKey(old.getKey()) && forget(old.getValue()));
        members.forEach((key, nodes) -> {
            FlowCargo<?, ?> cargo = FlowCargo.of(network.channel(key.channel).kind());
            FlowChannel<?, ?> channel = channels.get(key);
            if (channel == null || channel.cargo != cargo) {
                if (channel != null) forget(channel);
                channel = new FlowChannel<>(cargo, owner.hashCode() + key.channel, now);
                channels.put(key, channel);
            }
            fill(channel, key.channel, nodes);
            if (!channel.hasWork()) channel.due = Integer.MAX_VALUE;
        });
        if (channels.isEmpty()) CHANNELS.remove(owner);
        return members.values().stream().mapToInt(List::size).sum();
    }

    private static boolean forget(FlowChannel<?, ?> channel) {
        if (channel.queued) QUEUE.remove(channel);
        return true;
    }

    private static <H, R> void fill(FlowChannel<H, R> channel, int id, List<Map.Entry<Node, ServerLevel>> nodes) {
        List<FlowEnd<H, R>> ends = new ArrayList<>(nodes.size());
        for (Map.Entry<Node, ServerLevel> entry : nodes) {
            Node node = entry.getKey();
            Link link = node.link(id);
            FlowEnd<H, R> end;
            try {
                end = new FlowEnd<>(channel.cargo, entry.getValue(), node, link, channel.cargo.filter(link));
            } catch (RuntimeException | LinkageError problem) { // a pictured item that cannot say what fluid it holds
                end = new FlowEnd<>(channel.cargo, entry.getValue(), node, link, var -> false);
                broke(end, problem);
            }
            if (BROKEN.containsKey(NodePos.of(end.level, node.pos(), node.face()))) end.broken = true;
            ends.add(end);
        }
        channel.accept(ends);
    }

    /** Somebody's block threw an exception at us. It must not do that in every tick for ever. */
    static void broke(FlowEnd<?, ?> end, Throwable problem) {
        end.broken = true;
        if (BROKEN.put(NodePos.of(end.level, end.node.pos(), end.node.face()), end.node) == null)
            SculTech.LOGGER.error("The sculk node on {} at {} in {} is left alone until it is changed, because its block failed",
                    end.node.host(), end.node.pos().toShortString(), end.level.dimension().identifier(), problem);
    }

    private static void chunkUnloaded(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel)) return;
        ChunkNodes nodes = event.getChunk().getExistingDataOrNull(ModAttachments.NODES);
        if (nodes != null) for (Node node : nodes.all()) changed(node.owner());
    }

    private static void levelUnloaded(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (Map<Key, FlowChannel<?, ?>> network : CHANNELS.values())
            network.entrySet().removeIf(entry -> entry.getKey().dimension == level.dimension() && forget(entry.getValue()));
        BROKEN.keySet().removeIf(at -> at.dimension() == level.dimension());
    }

    private static void stopped(ServerStoppedEvent event) {
        CHANNELS.clear();
        CHANGED.clear();
        RESTING.clear();
        QUEUE.clear();
        BROKEN.clear();
        COILS.clear();
        now = 0;
    }

    /** Since its lists were first made: finished turns, amount moved, time spent. */
    public record Report(long turns, long moved, long nanos) {}

    public static @Nullable Report report(UUID owner, int channel, ResourceKey<Level> dimension) {
        FlowChannel<?, ?> found = CHANNELS.getOrDefault(owner, Map.of()).get(new Key(channel, dimension));
        return found == null ? null : new Report(found.turns, found.moved, found.nanos);
    }

    private Flow() {}
}
