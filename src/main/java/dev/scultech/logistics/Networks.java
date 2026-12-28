package dev.scultech.logistics;

import com.mojang.serialization.Codec;
import dev.scultech.SculTech;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.Nullable;

/** All networks of the server. The only place that changes them; whoever keeps something ready for them is told through {@link Flow#changed}. */
public final class Networks extends SavedData {
    public static final Codec<Networks> CODEC = Lenient.list(Network.CODEC).fieldOf("networks").codec().xmap(Networks::new, all -> List.copyOf(all.networks.values()));
    private static final SavedDataType<Networks> TYPE = new SavedDataType<>(SculTech.id("sculk_networks"), Networks::new, CODEC);

    private record ChunkKey(ResourceKey<Level> dimension, int x, int z) {
        static ChunkKey of(NodePos node) {
            return new ChunkKey(node.dimension(), node.pos().getX() >> 4, node.pos().getZ() >> 4);
        }
    }

    private final Map<UUID, Network> networks = new HashMap<>();
    /** Which nodes the index expects in a chunk, and whose they are. */
    private final Map<ChunkKey, Map<NodePos, UUID>> byChunk = new HashMap<>();

    private Networks() {}

    private Networks(List<Network> loaded) {
        for (Network network : loaded) {
            networks.put(network.owner, network);
            for (NodePos at : network.nodes.keySet()) byChunk.computeIfAbsent(ChunkKey.of(at), var -> new HashMap<>()).put(at, network.owner);
        }
    }

    public static Networks of(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public @Nullable Network get(UUID owner) {
        return networks.get(owner);
    }

    /** The player's own network, made the first time. */
    public Network of(Player player) {
        Network network = make(player.getUUID());
        String name = player.getScoreboardName();
        if (!network.ownerName.equals(name)) {
            network.ownerName = name;
            setDirty();
        }
        return network;
    }

    /** Teams go by names, so a new name has to be known at once. */
    static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Networks networks = of(player.level().getServer());
        if (networks.get(player.getUUID()) != null) networks.of(player);
    }

    /** The player's own first, then those of the team. Makes none. */
    List<Network> usable(Player player) {
        return networks.values().stream().filter(network -> mayUse(player, network.owner))
                .sorted(Comparator.comparing((Network network) -> !network.owner.equals(player.getUUID())).thenComparing(Network::ownerName).thenComparing(network -> network.owner)).toList();
    }

    private Network make(UUID owner) {
        return networks.computeIfAbsent(owner, id -> {
            setDirty();
            return new Network(id, "");
        });
    }

    /** The owner, and whoever is in the same team. */
    public boolean mayUse(Player player, UUID owner) {
        if (player.getUUID().equals(owner)) return true;
        Network network = networks.get(owner);
        PlayerTeam team = player.getTeam();
        return network != null && team != null && !network.ownerName.isEmpty() && team == player.level().getScoreboard().getPlayersTeam(network.ownerName);
    }

    // ---- channels. Whoever calls these has asked mayUse. Null or false: not possible, nothing changed.

    public @Nullable Channel addChannel(Network network, String name, DyeColor colour, Kind kind) {
        String clean = Channel.clean(name);
        if (clean.isEmpty() || network.channels.size() >= Network.MAX_CHANNELS) return null;
        Channel channel = new Channel(network.nextId++, clean, colour, kind);
        network.channels.put(channel.id(), channel);
        changed(network);
        return channel;
    }

    public boolean editChannel(Network network, int id, String name, DyeColor colour, Kind kind) {
        String clean = Channel.clean(name);
        if (clean.isEmpty() || !network.channels.containsKey(id)) return false;
        Channel channel = new Channel(id, clean, colour, kind);
        if (!channel.equals(network.channels.put(id, channel))) changed(network);
        return true;
    }

    public boolean removeChannel(Network network, int id) {
        if (network.channels.remove(id) == null) return false;
        changed(network);
        return true;
    }

    // ---- the index, kept by Nodes

    void index(NodePos at, Node node) {
        Network network = make(node.owner());
        // If the list of channels was lost, its numbers must not mean something else now.
        for (int channel : node.links().keySet()) network.nextId = Math.max(network.nextId, channel + 1);
        Set<Integer> channels = node.links().entrySet().stream().filter(link -> link.getValue().mode() != Mode.OFF).map(Map.Entry::getKey).collect(Collectors.toUnmodifiableSet());
        network.nodes.put(at, channels);
        UUID before = byChunk.computeIfAbsent(ChunkKey.of(at), var -> new HashMap<>()).put(at, node.owner());
        // The index was older than the chunk: nobody else may keep the node in their network.
        if (before != null && !before.equals(node.owner()) && networks.get(before) != null && networks.get(before).nodes.remove(at) != null) changed(networks.get(before));
        changed(network);
    }

    void forget(NodePos at) {
        ChunkKey key = ChunkKey.of(at);
        Map<NodePos, UUID> chunk = byChunk.get(key);
        UUID owner = chunk == null ? null : chunk.remove(at);
        if (owner == null) return;
        if (chunk.isEmpty()) byChunk.remove(key);
        Network network = networks.get(owner);
        if (network != null && network.nodes.remove(at) != null) changed(network);
    }

    Map<NodePos, UUID> expected(ResourceKey<Level> dimension, int x, int z) {
        return Map.copyOf(byChunk.getOrDefault(new ChunkKey(dimension, x, z), Map.of()));
    }

    private void changed(Network network) {
        setDirty();
        Flow.changed(network.owner);
    }
}
