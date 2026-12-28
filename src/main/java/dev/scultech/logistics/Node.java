package dev.scultech.logistics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.ModConfig;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * One sculk node. Saved with the chunk of its host block, see {@link Nodes}.
 *
 * @param host  the block it was put on, to notice when that is gone
 * @param owner whose network it belongs to. A player has one network
 * @param links by channel id. Channels it has nothing to do with are not in it. On the client only {@link #active} may be asked
 * @param tier  of the upgrade in it, 0 without. Not known on the client
 */
public record Node(BlockPos pos, Direction face, Block host, DyeColor colour, UUID owner, Map<Integer, Link> links, int tier) {
    public static final DyeColor DEFAULT_COLOUR = DyeColor.CYAN;
    public static final int TIERS = 3;

    public Node {
        pos = pos.immutable();
        links = Map.copyOf(links);
        tier = Math.clamp(tier, 0, TIERS);
    }

    public Node(BlockPos pos, Direction face, Block host, DyeColor colour, UUID owner, Map<Integer, Link> links) {
        this(pos, face, host, colour, owner, links, 0);
    }

    /** How many times as much a node with this upgrade moves. */
    public static double factor(int tier) {
        return switch (tier) {
            case 0 -> 1;
            case 1 -> ModConfig.SYNCED.nodeTier1.get();
            case 2 -> ModConfig.SYNCED.nodeTier2.get();
            default -> ModConfig.SYNCED.nodeTier3.get();
        };
    }

    public Link link(int channel) {
        return links.getOrDefault(channel, Link.OFF);
    }

    /** Link.OFF forgets the channel. A link that is only switched off keeps its filter. */
    public Node withLink(int channel, Link link) {
        Map<Integer, Link> changed = new HashMap<>(links);
        if (link.equals(Link.OFF)) changed.remove(channel);
        else changed.put(channel, link);
        return new Node(pos, face, host, colour, owner, changed, tier);
    }

    public Node withColour(DyeColor colour) {
        return new Node(pos, face, host, colour, owner, links, tier);
    }

    public Node withTier(int tier) {
        return new Node(pos, face, host, colour, owner, links, tier);
    }

    Node withHost(Block host) {
        return new Node(pos, face, host, colour, owner, links, tier);
    }

    /** Does it take part in any channel? */
    public boolean active() {
        return links.values().stream().anyMatch(link -> link.mode() != Mode.OFF);
    }

    private record Entry(int channel, Link link) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("channel").forGetter(Entry::channel), Link.CODEC.fieldOf("link").forGetter(Entry::link)).apply(i, Entry::new));
    }

    private static Node load(BlockPos pos, Direction face, Block host, DyeColor colour, UUID owner, List<Entry> entries, int tier) {
        Map<Integer, Link> links = new HashMap<>();
        for (Entry entry : entries) links.put(entry.channel, entry.link);
        return new Node(pos, face, host, colour, owner, links, tier);
    }

    static final Codec<Node> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(Node::pos),
            Direction.CODEC.fieldOf("face").forGetter(Node::face),
            // The block of a mod that is gone: air, so that the node falls off when it is looked at.
            BuiltInRegistries.BLOCK.byNameCodec().lenientOptionalFieldOf("host", Blocks.AIR).forGetter(Node::host),
            DyeColor.CODEC.optionalFieldOf("colour", DEFAULT_COLOUR).forGetter(Node::colour),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(Node::owner),
            Lenient.list(Entry.CODEC).optionalFieldOf("links", List.of())
                    .forGetter(node -> node.links.entrySet().stream().map(e -> new Entry(e.getKey(), e.getValue())).toList()),
            Codec.INT.lenientOptionalFieldOf("tier", 0).forGetter(Node::tier)).apply(i, Node::load));
}
