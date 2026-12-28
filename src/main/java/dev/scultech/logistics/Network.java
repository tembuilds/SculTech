package dev.scultech.logistics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

/** The channels of one player, and where the nodes are. Changed only by {@link Networks}. */
public final class Network {
    public static final int MAX_CHANNELS = 64;

    public final UUID owner;
    /** Last known name of the owner, for teams and for the screen while they are away. */
    String ownerName;
    int nextId;
    final Map<Integer, Channel> channels = new LinkedHashMap<>();
    /** Every node, loaded or not, with the channels it takes part in. Only an index: the chunk is always right. */
    final Map<NodePos, Set<Integer>> nodes = new HashMap<>();

    Network(UUID owner, String ownerName) {
        // Not from 1: if the saved networks were lost, nodes that are not loaded still know the old numbers.
        this(owner, ownerName, 1 + ThreadLocalRandom.current().nextInt(1 << 30), List.of(), List.of());
    }

    private Network(UUID owner, String ownerName, int nextId, List<Channel> channels, List<Indexed> nodes) {
        this.owner = owner;
        this.ownerName = ownerName;
        this.nextId = nextId;
        for (Channel channel : channels) {
            this.channels.put(channel.id(), channel);
            this.nextId = Math.max(this.nextId, channel.id() + 1);
        }
        for (Indexed node : nodes) this.nodes.put(node.at, Set.copyOf(node.channels));
    }

    public String ownerName() {
        return ownerName;
    }

    /** In the order they were made. */
    public Collection<Channel> channels() {
        return Collections.unmodifiableCollection(channels.values());
    }

    public @Nullable Channel channel(int id) {
        return channels.get(id);
    }

    public Map<NodePos, Set<Integer>> nodes() {
        return Collections.unmodifiableMap(nodes);
    }

    private record Indexed(NodePos at, List<Integer> channels) {
        static final Codec<Indexed> CODEC = RecordCodecBuilder.create(i -> i.group(
                NodePos.CODEC.fieldOf("at").forGetter(Indexed::at), Codec.INT.listOf().fieldOf("channels").forGetter(Indexed::channels)).apply(i, Indexed::new));
    }

    static final Codec<Network> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(network -> network.owner),
            Codec.STRING.optionalFieldOf("owner_name", "").forGetter(Network::ownerName),
            Codec.INT.optionalFieldOf("next_id", 1).forGetter(network -> network.nextId),
            Lenient.list(Channel.CODEC).optionalFieldOf("channels", List.of()).forGetter(network -> List.copyOf(network.channels.values())),
            Lenient.list(Indexed.CODEC).optionalFieldOf("nodes", List.of())
                    .forGetter(network -> network.nodes.entrySet().stream().map(e -> new Indexed(e.getKey(), List.copyOf(e.getValue()))).toList()))
                    // After a crash the chunks may know channels that are newer than this file.
                    .apply(i, (owner, name, next, channels, nodes) -> new Network(owner, name, next + 1_000, channels, nodes)));
}
