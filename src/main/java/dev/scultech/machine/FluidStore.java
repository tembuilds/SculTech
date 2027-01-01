package dev.scultech.machine;

import com.mojang.serialization.Codec;
import dev.scultech.logistics.Ichor;
import java.util.function.IntSupplier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** One tank for either ichor or everything else. Whoever fills it, bucket, pipe, node or another mod, comes through here. */
public class FluidStore extends FluidStacksResourceHandler {
    private static final Codec<FluidStack> STACK = FluidStack.OPTIONAL_CODEC.orElse(FluidStack.EMPTY); // the mod of a saved fluid may be gone

    private final BlockEntity owner;
    private final boolean ichor, gives;
    private final IntSupplier size;
    private final Runnable changed;

    /** gives: others may take it out again. */
    public FluidStore(BlockEntity owner, boolean ichor, boolean gives, IntSupplier size, Runnable changed) {
        super(1, 0);
        this.owner = owner;
        this.ichor = ichor;
        this.gives = gives;
        this.size = size;
        this.changed = changed;
    }

    public FluidStack stack() {
        return stacks.getFirst();
    }

    public int amount() {
        return stack().getAmount();
    }

    public void set(FluidStack stack) {
        set(0, FluidResource.of(stack), stack.getAmount());
    }

    /** For the machine it belongs to, outside of transactions. */
    public void use(int amount) {
        if (amount > 0) set(stack().copyWithAmount(amount() - amount));
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return ichor ? resource.equals(Ichor.resource()) : !Ichor.is(resource);
    }

    @Override
    protected int getCapacity(int index, FluidResource resource) {
        return size.getAsInt();
    }

    /** Somebody may still hold the tank of a broken block: what went in there would be lost, what came out would be there twice. */
    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        return owner.isRemoved() ? 0 : super.insert(index, resource, amount, transaction);
    }

    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        return !gives || owner.isRemoved() ? 0 : super.extract(index, resource, amount, transaction);
    }

    @Override
    protected void onContentsChanged(int index, FluidStack previousContents) {
        changed.run();
    }

    @Override
    public void deserialize(ValueInput input) {
        stacks.set(0, input.read(VALUE_IO_KEY, STACK.listOf()).filter(saved -> !saved.isEmpty()).map(java.util.List::getFirst).orElse(FluidStack.EMPTY));
    }
}
