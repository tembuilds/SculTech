package dev.scultech.logistics;

import dev.scultech.ModConfig;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * What the engine has to know about one {@link Kind}.
 *
 * @param <H> how blocks offer it
 * @param <R> what can be told apart in it
 */
abstract class FlowCargo<H, R> {
    final BlockCapability<H, @Nullable Direction> capability;

    private FlowCargo(BlockCapability<H, @Nullable Direction> capability) {
        this.capability = capability;
    }

    static FlowCargo<?, ?> of(Kind kind) {
        return switch (kind) {
            case ITEM -> ITEMS;
            case FLUID -> FLUID;
            case ICHOR -> ICHOR;
            case ENERGY -> ENERGY;
        };
    }

    /** What one node without an upgrade may give, and what it may take, per turn. */
    abstract int limit();

    final int limit(int tier) {
        return (int) Math.min(Integer.MAX_VALUE, limit() * Node.factor(tier));
    }

    /** When one source feeds many targets, no share is smaller than this. */
    int smallestShare() {
        return Math.max(1, limit() / 8);
    }

    /** Refuses the same in any amount? Not so for fluids: a cauldron takes a full bucket or nothing. */
    boolean allAmountsAlike() {
        return false;
    }

    /** Everything different that is in there. Returns how many places were looked at. */
    abstract int stock(H from, Collection<R> into);

    abstract Predicate<R> filter(Link link);

    abstract int extract(H from, R what, int amount, TransactionContext transaction);

    abstract int insert(H to, R what, int amount, TransactionContext transaction);

    private abstract static class Resources<R extends Resource> extends FlowCargo<ResourceHandler<R>, R> {
        Resources(BlockCapability<ResourceHandler<R>, @Nullable Direction> capability) {
            super(capability);
        }

        boolean carries(R resource) {
            return true;
        }

        @Override
        int stock(ResourceHandler<R> from, Collection<R> into) {
            int size = from.size();
            R before = null;
            for (int i = 0; i < size; i++) {
                R resource = from.getResource(i);
                if (resource.isEmpty() || resource.equals(before) || !carries(resource)) continue; // hashing them is slow, so not all
                into.add(before = resource);
            }
            return size;
        }

        @Override
        int extract(ResourceHandler<R> from, R what, int amount, TransactionContext transaction) {
            return from.extract(what, amount, transaction);
        }

        @Override
        int insert(ResourceHandler<R> to, R what, int amount, TransactionContext transaction) {
            return to.insert(what, amount, transaction);
        }
    }

    private static final FlowCargo<?, ?> ITEMS = new Resources<>(Capabilities.Item.BLOCK) {
        @Override
        int limit() {
            return ModConfig.SYNCED.networkItems.get();
        }

        @Override
        boolean allAmountsAlike() {
            return true;
        }

        /**
         * A plain picture means every such item, however damaged or named. A picture with components of its own (an enchanted book, a renamed
         * sword) means only items that have the same in those components; what else they have does not matter.
         */
        @Override
        Predicate<ItemResource> filter(Link link) {
            List<ItemStackTemplate> pictures = link.filter().stream().flatMap(Optional::stream).toList();
            if (pictures.isEmpty()) return var -> true;
            return item -> link.only() == shown(pictures, item);
        }

        /** Asked for every kind in every source by every target, so plain loops. */
        private static boolean shown(List<ItemStackTemplate> pictures, ItemResource item) {
            next:
            for (ItemStackTemplate picture : pictures) {
                if (item.getItem() != picture.item().value()) continue;
                DataComponentPatch own = picture.components();
                for (DataComponentType<?> type : own.keySet()) if (!Objects.equals(item.get(type), own.getPatch(type))) continue next;
                return true;
            }
            return false;
        }

        @Override
        int insert(ResourceHandler<ItemResource> to, ItemResource what, int amount, TransactionContext transaction) {
            return ResourceHandlerUtil.insertStacking(to, what, amount, transaction);
        }
    };

    private abstract static class Fluids extends Resources<FluidResource> {
        Fluids() {
            super(Capabilities.Fluid.BLOCK);
        }

        @Override
        int limit() {
            return ModConfig.SYNCED.networkFluid.get();
        }

        /** A bucket, because of cauldrons. */
        @Override
        int smallestShare() {
            return Math.min(limit(), 1_000);
        }
    }

    private static final FlowCargo<?, ?> FLUID = new Fluids() {
        @Override
        boolean carries(FluidResource resource) {
            return !Ichor.is(resource);
        }

        /** A picture means the fluid that is in the pictured item. An item without any means nothing. */
        @Override
        Predicate<FluidResource> filter(Link link) {
            List<ItemStackTemplate> pictures = link.filter().stream().flatMap(Optional::stream).toList();
            if (pictures.isEmpty()) return var -> true;
            List<FluidResource> fluids = pictures.stream().map(picture -> FluidResource.of(FluidUtil.getFirstStackContained(picture.create())))
                    .filter(fluid -> !fluid.isEmpty()).toList();
            return resource -> link.only() == fluids.stream().anyMatch(fluid -> fluid.getFluid() == resource.getFluid());
        }
    };

    private static final FlowCargo<?, ?> ICHOR = new Fluids() {
        @Override
        boolean carries(FluidResource resource) {
            return Ichor.is(resource);
        }

        @Override
        Predicate<FluidResource> filter(Link link) {
            return var -> true;
        }
    };

    private static final FlowCargo<?, ?> ENERGY = new FlowCargo<EnergyHandler, Kind>(Capabilities.Energy.BLOCK) {
        /** The config counts per tick. A turn carries what belongs to all ticks until the next one. */
        @Override
        int limit() {
            return (int) Math.min(Integer.MAX_VALUE, (long) ModConfig.SYNCED.networkEnergy.get() * ModConfig.SYNCED.networkInterval.get());
        }

        @Override
        int stock(EnergyHandler from, Collection<Kind> into) {
            if (from.getAmountAsLong() > 0) into.add(Kind.ENERGY);
            return 1;
        }

        @Override
        Predicate<Kind> filter(Link link) {
            return var -> true;
        }

        @Override
        int extract(EnergyHandler from, Kind what, int amount, TransactionContext transaction) {
            return from.extract(amount, transaction);
        }

        @Override
        int insert(EnergyHandler to, Kind what, int amount, TransactionContext transaction) {
            return to instanceof SculkCoilBlockEntity.Energy coil ? coil.fromNetwork(amount, transaction) : to.insert(amount, transaction);
        }
    };
}
