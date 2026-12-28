package dev.scultech.logistics;

import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.jspecify.annotations.Nullable;

/** Reading and changing nodes. The only place that changes them: chunk, index, clients and transfers stay in step. Never loads a chunk. */
public final class Nodes {
    /** Clients always get all nodes of a chunk, so it is sent once per tick and not for every node. Empty after each tick. */
    private static final Set<LevelChunk> CHANGED_LOOKS = new HashSet<>();

    static void sendLooks() {
        for (LevelChunk chunk : CHANGED_LOOKS) chunk.syncData(ModAttachments.NODES);
        CHANGED_LOOKS.clear();
    }

    private static @Nullable LevelChunk chunk(Level level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
    }

    /** Null if there is none or the chunk is not loaded. On the client only its looks are known. */
    public static @Nullable Node at(Level level, BlockPos pos, Direction face) {
        LevelChunk chunk = chunk(level, pos);
        ChunkNodes nodes = chunk == null ? null : chunk.getExistingDataOrNull(ModAttachments.NODES);
        return nodes == null ? null : nodes.get(pos, face);
    }

    public static List<Node> on(Level level, BlockPos pos) {
        LevelChunk chunk = chunk(level, pos);
        ChunkNodes nodes = chunk == null ? null : chunk.getExistingDataOrNull(ModAttachments.NODES);
        if (nodes == null) return List.of();
        List<Node> found = new ArrayList<>(1);
        for (Direction face : Direction.values()) {
            Node node = nodes.get(pos, face);
            if (node != null) found.add(node);
        }
        return found;
    }

    /** Has this block anything a node could move? */
    public static boolean accepts(Level level, BlockPos pos, Direction face) {
        return level.getCapability(Capabilities.Item.BLOCK, pos, face) != null || level.getCapability(Capabilities.Fluid.BLOCK, pos, face) != null
                || level.getCapability(Capabilities.Energy.BLOCK, pos, face) != null;
    }

    /** Adds a node, or replaces the one at the same place. */
    public static void put(ServerLevel level, Node node) {
        LevelChunk chunk = chunk(level, node.pos());
        if (chunk == null) return;
        ChunkNodes nodes = chunk.getData(ModAttachments.NODES);
        Node before = nodes.put(node);
        if (node.equals(before)) return;
        chunk.markUnsaved();
        if (before == null || before.colour() != node.colour() || before.active() != node.active()) CHANGED_LOOKS.add(chunk);
        Networks.of(level.getServer()).index(NodePos.of(level, node.pos(), node.face()), node);
    }

    /** Takes it off without dropping anything. Null if there was none: then somebody else has already got the item. */
    public static @Nullable Node remove(ServerLevel level, BlockPos pos, Direction face) {
        LevelChunk chunk = chunk(level, pos);
        ChunkNodes nodes = chunk == null ? null : chunk.getExistingDataOrNull(ModAttachments.NODES);
        Node removed = nodes == null ? null : nodes.remove(pos, face);
        if (removed == null) return null;
        chunk.markUnsaved();
        if (nodes.all().isEmpty()) chunk.removeData(ModAttachments.NODES);
        else CHANGED_LOOKS.add(chunk);
        Networks.of(level.getServer()).forget(NodePos.of(level, pos, face));
        return removed;
    }

    /** The channel is deleted: loaded nodes forget it, so that they do not look connected. The others do no harm, its number is never used again. */
    static void channelGone(MinecraftServer server, Network network, int channel) {
        for (Map.Entry<NodePos, Set<Integer>> entry : List.copyOf(network.nodes().entrySet())) {
            ServerLevel level = entry.getValue().contains(channel) ? server.getLevel(entry.getKey().dimension()) : null;
            Node node = level == null ? null : at(level, entry.getKey().pos(), entry.getKey().face());
            if (node != null) put(level, node.withLink(channel, Link.OFF));
        }
    }

    /** Is its host still there? If not, the node falls off, once. A block that only turned into another one it fits on (a weathering copper chest) keeps it. */
    public static boolean check(ServerLevel level, Node node) {
        BlockState state = level.getBlockState(node.pos());
        if (state.is(node.host()) && !state.isAir() && (!state.is(Blocks.SPAWNER) || accepts(level, node.pos(), node.face()))) return true; // a spawner may have lost its harvester
        if (accepts(level, node.pos(), node.face())) {
            put(level, node.withHost(state.getBlock()));
            return true;
        }
        if (remove(level, node.pos(), node.face()) != null) {
            for (ItemStack stack : NodeThings.itemsOf(node)) Block.popResourceFromFace(level, node.pos(), node.face(), stack);
            NodeThings.cameOff(level, node);
        }
        return false;
    }

    /** Puts the index right. The hosts are looked at a little later, by NodeThings: blocks must not be touched from this event. */
    static void chunkLoaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        LevelChunk chunk = event.getChunk();
        ChunkNodes nodes = chunk.getExistingDataOrNull(ModAttachments.NODES);
        Networks networks = Networks.of(level.getServer());
        for (NodePos at : networks.expected(level.dimension(), chunk.getPos().x(), chunk.getPos().z()).keySet()) {
            if (nodes == null || nodes.get(at.pos(), at.face()) == null) networks.forget(at);
        }
        if (nodes != null) for (Node node : nodes.all()) networks.index(NodePos.of(level, node.pos(), node.face()), node);
    }

    private Nodes() {}
}
