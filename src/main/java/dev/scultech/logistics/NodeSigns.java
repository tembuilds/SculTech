package dev.scultech.logistics;

import dev.scultech.SculTech;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** What players see of a network in the world. Waves while something moves: for everybody near. Channels, lines and names: only for whoever holds a resonator and may use the network. */
public final class NodeSigns {
    /** One node sends a wave this often at most, and one player gets this many per tick at most, however large the network is. */
    static final int WAVE_REST = 40, WAVES = 2;
    private static final double WAVE_RANGE = 48;
    /** A channel is shown if one of its nodes is this near, then with the nearest ones of it up to FAR. */
    private static final double NEAR = 64, FAR = 256;
    private static final int NODES = 48, CHANNELS = 24, LOOK = 10;

    /** Things have moved from one node to another. */
    public record Wave(BlockPos from, Direction fromFace, BlockPos to, Direction toFace) implements CustomPacketPayload {
        public static final Type<Wave> TYPE = new Type<>(SculTech.id("node_wave"));
        public static final StreamCodec<ByteBuf, Wave> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Wave::from, Direction.STREAM_CODEC, Wave::fromFace,
                BlockPos.STREAM_CODEC, Wave::to, Direction.STREAM_CODEC, Wave::toFace, Wave::new);

        @Override public Type<Wave> type() { return TYPE; }
    }

    public record Shown(String name, DyeColor colour) {
        static final StreamCodec<ByteBuf, Shown> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Shown::name, DyeColor.STREAM_CODEC, Shown::colour, Shown::new);
    }

    /** @param channels places in the list of the view */
    public record Spot(BlockPos pos, Direction face, List<Integer> channels) {
        static final StreamCodec<ByteBuf, Spot> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Spot::pos, Direction.STREAM_CODEC, Spot::face,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Spot::channels, Spot::new);
    }

    /** All that a player with a resonator may see now. */
    public record View(List<Shown> channels, List<Spot> nodes) implements CustomPacketPayload {
        public static final View NOTHING = new View(List.of(), List.of());
        public static final Type<View> TYPE = new Type<>(SculTech.id("node_view"));
        public static final StreamCodec<ByteBuf, View> CODEC = StreamCodec.composite(Shown.CODEC.apply(ByteBufCodecs.list()), View::channels, Spot.CODEC.apply(ByteBufCodecs.list()), View::nodes, View::new);

        @Override public Type<View> type() { return TYPE; }
    }

    private static final Map<UUID, Integer> WAVES_NOW = new HashMap<>();
    /** What those who hold a resonator know. */
    private static final Map<UUID, View> KNOWN = new HashMap<>();

    static void register(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> {
            var registrar = event.registrar("1");
            registrar.playToClient(Wave.TYPE, Wave.CODEC); // handlers: client.logistics.ResonatorView
            registrar.playToClient(View.TYPE, View.CODEC);
        });
        NeoForge.EVENT_BUS.addListener(NodeSigns::tick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> KNOWN.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            KNOWN.clear();
            WAVES_NOW.clear();
        });
    }

    /** Called after every transfer. Does nothing most of the time. */
    static void moved(FlowEnd<?, ?> from, FlowEnd<?, ?> to) {
        long now = from.level.getGameTime();
        if (now - from.waved < WAVE_REST) return;
        from.waved = now;
        Wave wave = null;
        for (ServerPlayer player : from.level.players()) {
            if (!from.node.pos().closerToCenterThan(player.position(), WAVE_RANGE) && !to.node.pos().closerToCenterThan(player.position(), WAVE_RANGE)) continue;
            if (!player.connection.hasChannel(Wave.TYPE) || WAVES_NOW.merge(player.getUUID(), 1, Integer::sum) > WAVES) continue;
            if (wave == null) wave = new Wave(from.node.pos(), from.node.face(), to.node.pos(), to.node.face());
            PacketDistributor.sendToPlayer(player, wave);
        }
    }

    private static void tick(ServerTickEvent.Post event) {
        WAVES_NOW.clear();
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            View known = KNOWN.get(player.getUUID());
            boolean holds = holds(player);
            if (!holds && known == null || holds && known != null && (player.tickCount + player.getId()) % LOOK != 0) continue;
            View now = holds ? view(player) : View.NOTHING;
            if (holds) KNOWN.put(player.getUUID(), now);
            else KNOWN.remove(player.getUUID());
            if (!now.equals(known) && player.connection.hasChannel(View.TYPE)) PacketDistributor.sendToPlayer(player, now);
        }
    }

    public static boolean holds(net.minecraft.world.entity.player.Player player) {
        return NodeThings.isWrench(player.getMainHandItem()) || NodeThings.isWrench(player.getOffhandItem());
    }

    /** Only channels this player may use, and only nodes that are connected. */
    public static View view(ServerPlayer player) {
        ServerLevel level = player.level();
        List<Shown> channels = new ArrayList<>();
        Map<NodePos, List<Integer>> spots = new HashMap<>();
        for (Network network : Networks.of(level.getServer()).usable(player)) {
            Map<Integer, Set<NodePos>> members = new TreeMap<>();
            network.nodes().forEach((at, on) -> {
                if (at.dimension() == level.dimension()) for (int id : on) members.computeIfAbsent(id, var -> new HashSet<>()).add(at);
            });
            for (SculkCoilBlockEntity coil : Flow.COILS) { // these take part without a node
                if (coil.joined() != null && coil.joined().owner().equals(network.owner) && coil.getLevel() == level)
                    coil.joined().links().keySet().forEach(id -> members.computeIfAbsent(id, var -> new HashSet<>()).add(NodePos.of(level, coil.getBlockPos(), Direction.UP)));
            }
            for (Map.Entry<Integer, Set<NodePos>> entry : members.entrySet()) {
                Channel channel = network.channel(entry.getKey());
                if (channel == null || channels.size() >= CHANNELS || entry.getValue().stream().noneMatch(at -> away(player, at) <= NEAR * NEAR)) continue;
                int number = channels.size();
                channels.add(new Shown(channel.name(), channel.colour()));
                entry.getValue().stream().filter(at -> away(player, at) <= FAR * FAR).sorted(Comparator.comparingDouble(at -> away(player, at))).limit(NODES)
                        .forEach(at -> spots.computeIfAbsent(at, var -> new ArrayList<>()).add(number));
            }
        }
        // In an order that does not depend on where the player stands, or it would be sent again with every step.
        return new View(channels, spots.entrySet().stream().sorted(Comparator.comparing((Map.Entry<NodePos, List<Integer>> spot) -> spot.getKey().pos()).thenComparing(spot -> spot.getKey().face()))
                .map(spot -> new Spot(spot.getKey().pos(), spot.getKey().face(), List.copyOf(spot.getValue()))).toList());
    }

    private static double away(ServerPlayer player, NodePos at) {
        return at.pos().distToCenterSqr(player.position());
    }

    private NodeSigns() {}
}
