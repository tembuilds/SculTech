package dev.scultech.gantry;

import java.util.function.IntSupplier;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Takes a fixed amount per tick, no matter how many cables there are. Nothing can be drawn from it. */
public final class SteadyBuffer extends SimpleEnergyHandler {
    private final IntSupplier input;
    private final Runnable changed;
    private int atTickStart;

    /** @param input FE per tick, from the config; @param changed the block entity's setChanged */
    public SteadyBuffer(int capacity, IntSupplier input, Runnable changed) {
        super(capacity, capacity, 0);
        this.input = input;
        this.changed = changed;
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        return super.insert(Math.clamp((long) atTickStart + input.getAsInt() - energy, 0, amount), transaction);
    }

    /** Tick, after what was used in it. */
    public void newTick() {
        atTickStart = energy;
    }

    public void use(int amount) {
        set(energy - amount);
        atTickStart -= amount;
    }

    @Override
    protected void onEnergyChanged(int previousAmount) {
        changed.run();
    }

    @Override
    public void deserialize(ValueInput input) {
        super.deserialize(input);
        newTick();
    }
}
