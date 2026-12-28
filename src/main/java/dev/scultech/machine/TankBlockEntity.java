package dev.scultech.machine;

import dev.scultech.ModConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

public class TankBlockEntity extends BlockEntity {
    public final FluidStore fluid;

    public TankBlockEntity(BlockPos pos, BlockState state) {
        super(Machines.TANK_ENTITY.get(), pos, state);
        boolean ichor = ((TankBlock) state.getBlock()).ichor;
        fluid = new FluidStore(this, ichor, true, () -> capacity(ichor), this::changed);
    }

    public static int capacity(boolean ichor) {
        return (ichor ? ModConfig.SYNCED.ichorTank : ModConfig.SYNCED.fluidTank).get();
    }

    public int capacity() {
        return capacity(((TankBlock) getBlockState().getBlock()).ichor);
    }

    /** Many changes in one tick are still one packet: the game collects them. */
    private void changed() {
        if (level == null) return;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    int signal() {
        return fluid.amount() == 0 ? 0 : (int) Math.min(15, 1 + fluid.amount() * 14L / capacity());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        fluid.serialize(output.child("fluid"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        fluid.deserialize(input.childOrEmpty("fluid"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // The item keeps the contents, together with copy_components in the loot table.

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        fluid.set(components.getOrDefault(Machines.TANK_CONTENT.get(), SimpleFluidContent.EMPTY).copy());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (fluid.amount() > 0) components.set(Machines.TANK_CONTENT.get(), SimpleFluidContent.copyOf(fluid.stack()));
    }

    @Override
    @Deprecated
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("fluid");
    }
}
