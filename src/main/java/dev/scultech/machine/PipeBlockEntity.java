package dev.scultech.machine;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import org.jspecify.annotations.Nullable;

/**
 * One pipe. Stores nothing but what its ends do, and does not tick. It knows its line and finds a new one when that is no longer valid.
 *
 * @param <H> what it moves things with: the handler of the capability
 */
public abstract class PipeBlockEntity<H> extends BlockEntity {
    /** What the ends do, for the model: two bits per side, {@link PipeEnd} in the order of {@link Direction}. */
    public static final ModelProperty<Integer> ENDS = new ModelProperty<>();
    static final int SIDES = 6;

    private int ends;
    @Nullable PipeLine<H> line;
    /** The blocks around, as the line knows them. Null where there is none, and where there is another pipe. */
    @SuppressWarnings("unchecked")
    final PipeLine.@Nullable Outlet<H>[] beside = new PipeLine.Outlet[SIDES];

    protected PipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected abstract PipeLine<H> newLine(ServerLevel level);

    protected abstract BlockCapability<H, @Nullable Direction> capability();

    // ---- ends ----

    public final PipeEnd end(Direction side) {
        return end(ends, side);
    }

    public static PipeEnd end(int ends, Direction side) {
        return PipeEnd.ALL[Math.min(ends >> side.ordinal() * 2 & 3, 2)];
    }

    private static int with(int ends, Direction side, PipeEnd end) {
        return ends & ~(3 << side.ordinal() * 2) | end.ordinal() << side.ordinal() * 2;
    }

    /** The caller puts the block state right afterwards. */
    public final void setEnd(Direction side, PipeEnd end) {
        if (end(side) == end || !(level instanceof ServerLevel server)) return;
        ends = with(ends, side, end);
        setChanged();
        invalidateLine();
        invalidateCapabilities(); // a side that is off has none
        PipeLine.watch(server, this, pulls());
        server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private boolean pulls() {
        for (Direction side : Direction.values()) if (end(side) == PipeEnd.OUT) return true;
        return false;
    }

    @Override
    public void applyStructureRotation(Mirror mirror, Rotation rotation) {
        int turned = 0;
        for (Direction side : Direction.values()) turned = with(turned, rotation.rotate(mirror.mirror(side)), end(side));
        ends = turned;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("ends", ends);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        ends = input.getIntOr("ends", 0);
        if (level != null && level.isClientSide()) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL_IMMEDIATE);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public ModelData getModelData() {
        return ends == 0 ? ModelData.EMPTY : ModelData.of(ENDS, ends);
    }

    // ---- the line ----

    final boolean joins(Direction side) {
        return getBlockState().getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side));
    }

    final @Nullable PipeLine<H> line() {
        if (line != null && line.grown()) line.invalidate();
        if (line == null || !line.isValid()) line = level instanceof ServerLevel server && !isRemoved() ? PipeLine.around(server, this) : null;
        return line;
    }

    /** Never loads a chunk, and does not wait for one that is being loaded. */
    static @Nullable PipeBlockEntity<?> at(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk != null && chunk.getBlockEntity(pos) instanceof PipeBlockEntity<?> pipe ? pipe : null;
    }

    /** How many pipes hang together here. */
    public final int networkSize() {
        PipeLine<H> now = line();
        return now == null ? 0 : now.size();
    }

    private void invalidateLine() {
        if (line != null) line.invalidate();
    }

    @Override
    public void onLoad() { // comes a moment after placing or chunk loading, so looking at the neighbours is safe
        super.onLoad();
        if (!(level instanceof ServerLevel server) || !(getBlockState().getBlock() instanceof BasePipeBlock block)) return;
        BlockState right = block.connected(getBlockState(), server, worldPosition);
        if (right != getBlockState()) server.setBlock(worldPosition, right, Block.UPDATE_ALL);
        invalidateLine();
        for (Direction side : Direction.values()) {
            PipeBlockEntity<?> neighbour = at(server, worldPosition.relative(side));
            if (neighbour != null) neighbour.invalidateLine();
        }
        PipeLine.watch(server, this, pulls());
    }

    @Override
    @Deprecated
    public void setBlockState(BlockState state) {
        BlockState old = getBlockState();
        super.setBlockState(state);
        for (var side : PipeBlock.PROPERTY_BY_DIRECTION.values()) {
            if (old.getValue(side) != state.getValue(side)) {
                invalidateLine();
                return;
            }
        }
    }

    @Override
    public void setRemoved() { // broken or its chunk unloaded
        super.setRemoved();
        invalidateLine();
        Arrays.fill(beside, null);
        if (level instanceof ServerLevel server) PipeLine.watch(server, this, false);
    }

    /** Lets every end that takes things out of a block do so, if it is its turn. */
    final void pull(long now) {
        for (Direction side : Direction.values()) {
            if (end(side) != PipeEnd.OUT) continue;
            PipeLine<H> line = line(); // for each end again: what the last one moved may have changed the world
            PipeLine.Outlet<H> source = beside[side.ordinal()];
            if (line != null && source != null) line.pull(source, now);
        }
    }
}
