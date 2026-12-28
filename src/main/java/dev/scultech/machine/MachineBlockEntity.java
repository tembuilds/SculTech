package dev.scultech.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import org.jspecify.annotations.Nullable;

/** Slots, an energy buffer, a menu, and one update tag for the client. */
public abstract class MachineBlockEntity extends BlockEntity implements MenuProvider {
    public final ItemStacksResourceHandler items;
    public final SimpleEnergyHandler energy;
    private int lastSignal = -1;

    protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int capacity, int maxInsert, int maxExtract) {
        super(type, pos, state);
        items = new SlotItems(slots) {
            @Override
            public boolean isValid(int index, ItemResource resource) {
                return level != null && accepts(level, index, resource);
            }

            @Override
            protected void onContentsChanged(int index, ItemStack previousContents) {
                markUnsaved();
            }
        };
        energy = new SimpleEnergyHandler(capacity, maxInsert, maxExtract) {
            @Override
            protected void onEnergyChanged(int previousAmount) {
                markUnsaved();
            }
        };
    }

    /** What players and pipes may put into a slot. The machine itself uses items.set. */
    protected abstract boolean accepts(Level level, int slot, ItemResource resource);

    /** The slots a hopper or pipe sees at this side. Always the same objects, since others keep them. */
    public abstract ResourceHandler<ItemResource> itemsFor(@Nullable Direction side);

    /** What buckets fill. Null: no tank. */
    public @Nullable ResourceHandler<FluidResource> fluid() {
        return null;
    }

    protected abstract void serverTick(ServerLevel level);

    public void clientTick(Level level) {}

    /** Comparator, 0 to 15. */
    public abstract int signal();

    final void tickOnServer(ServerLevel level) {
        serverTick(level);
        // setChanged() would wake every comparator in every tick, because the energy always changes
        int signal = signal();
        if (signal != lastSignal) {
            lastSignal = signal;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    protected final void markUnsaved() {
        if (level != null) level.blockEntityChanged(worldPosition);
    }

    protected final ItemStack stack(int slot) {
        return ItemUtil.getStack(items, slot);
    }

    protected final void put(int slot, ItemStack stack) {
        items.set(slot, ItemResource.of(stack), stack.getCount());
    }

    protected final void setLit(boolean lit) {
        BlockState state = getBlockState();
        if (level != null && state.getValue(MachineBlock.LIT) != lit) level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_ALL);
    }

    protected final void sendToClients() {
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        items.serialize(output.child("items"));
        energy.serialize(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.deserialize(input.childOrEmpty("items"));
        energy.deserialize(input);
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
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, items.copyToList());
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }
}
