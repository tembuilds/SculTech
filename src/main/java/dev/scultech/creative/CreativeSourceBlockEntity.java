package dev.scultech.creative;

import dev.scultech.logistics.Ichor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil;
import net.neoforged.neoforge.transfer.energy.InfiniteEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.jspecify.annotations.Nullable;

/** Fills whatever touches it, every tick. Has nothing to save. */
public class CreativeSourceBlockEntity extends BlockEntity {
    /** What touches it. Empty for the ichor source. */
    private final List<BlockCapabilityCache<EnergyHandler, @Nullable Direction>> machines = new ArrayList<>(6);
    /** The same for the ichor source. Empty for the energy source. */
    private final List<BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction>> tanks = new ArrayList<>(6);
    final ResourceHandler<FluidResource> ichor = Ichor.endless();

    public CreativeSourceBlockEntity(BlockPos pos, BlockState state) {
        super(CreativeSources.ENTITY.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        machines.clear();
        tanks.clear();
        if (!(level instanceof ServerLevel server)) return;
        boolean energy = getBlockState().is(CreativeSources.ENERGY);
        for (Direction side : Direction.values()) {
            BlockPos pos = worldPosition.relative(side);
            if (energy) machines.add(BlockCapabilityCache.create(Capabilities.Energy.BLOCK, server, pos, side.getOpposite(), () -> !isRemoved(), () -> {}));
            else tanks.add(BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, server, pos, side.getOpposite(), () -> !isRemoved(), () -> {}));
        }
    }

    void serverTick(ServerLevel level) {
        for (var machine : machines) EnergyHandlerUtil.move(InfiniteEnergyHandler.INSTANCE, machine.getCapability(), Integer.MAX_VALUE, null);
        for (var tank : tanks) ResourceHandlerUtil.move(ichor, tank.getCapability(), resource -> true, Integer.MAX_VALUE, null);
    }
}
