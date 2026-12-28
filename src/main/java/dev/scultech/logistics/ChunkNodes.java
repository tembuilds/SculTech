package dev.scultech.logistics;

import com.mojang.serialization.MapCodec;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Util;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/** All nodes in one chunk. Changed only by {@link Nodes}. Clients get the looks and nothing about networks, channels or filters. */
public final class ChunkNodes {
    private record Place(BlockPos pos, Direction face) {}

    private final Map<Place, Node> nodes = new LinkedHashMap<>();

    public static final MapCodec<ChunkNodes> CODEC = Lenient.list(Node.CODEC).fieldOf("nodes").xmap(ChunkNodes::of, chunk -> List.copyOf(chunk.nodes.values()));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChunkNodes> LOOKS = StreamCodec.of((buf, chunk) -> {
        buf.writeVarInt(chunk.nodes.size());
        for (Node node : chunk.nodes.values()) {
            buf.writeBlockPos(node.pos());
            buf.writeByte(node.face().ordinal() | node.colour().getId() << 3 | (node.active() ? 128 : 0));
        }
    }, buf -> {
        ChunkNodes chunk = new ChunkNodes();
        for (int i = buf.readVarInt(); i > 0; i--) {
            BlockPos pos = buf.readBlockPos();
            int look = buf.readUnsignedByte();
            // "active" travels as one link that means nothing else
            chunk.put(new Node(pos, Direction.values()[(look & 7) % 6], Blocks.AIR, DyeColor.byId(look >> 3 & 15), Util.NIL_UUID,
                    look < 128 ? Map.of() : Map.of(0, Link.OFF.withMode(Mode.BOTH))));
        }
        return chunk;
    });

    private static ChunkNodes of(List<Node> nodes) {
        ChunkNodes chunk = new ChunkNodes();
        nodes.forEach(chunk::put);
        return chunk;
    }

    public Collection<Node> all() {
        return nodes.values();
    }

    public @Nullable Node get(BlockPos pos, Direction face) {
        return nodes.get(new Place(pos, face));
    }

    @Nullable Node put(Node node) {
        return nodes.put(new Place(node.pos(), node.face()), node);
    }

    @Nullable Node remove(BlockPos pos, Direction face) {
        return nodes.remove(new Place(pos, face));
    }
}
