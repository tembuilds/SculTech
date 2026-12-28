package dev.scultech.logistics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Where a node is: the host block, and the face of it the node sits on. */
public record NodePos(GlobalPos at, Direction face) {
    public static final Codec<NodePos> CODEC = RecordCodecBuilder.create(i -> i.group(
            GlobalPos.MAP_CODEC.forGetter(NodePos::at), Direction.CODEC.fieldOf("face").forGetter(NodePos::face)).apply(i, NodePos::new));
    public static final StreamCodec<ByteBuf, NodePos> STREAM_CODEC =
            StreamCodec.composite(GlobalPos.STREAM_CODEC, NodePos::at, Direction.STREAM_CODEC, NodePos::face, NodePos::new);

    public static NodePos of(Level level, BlockPos pos, Direction face) {
        return new NodePos(GlobalPos.of(level.dimension(), pos.immutable()), face);
    }

    public BlockPos pos() {
        return at.pos();
    }

    public ResourceKey<Level> dimension() {
        return at.dimension();
    }
}
