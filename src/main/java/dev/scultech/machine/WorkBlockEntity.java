package dev.scultech.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import org.jspecify.annotations.Nullable;

/** A machine that works on one thing for a while and then puts it into its output. It pauses, and keeps what it did, while something is missing or the output is full. */
public abstract class WorkBlockEntity extends MachineBlockEntity {
    public enum Status { IDLE, WORKING, STARVED, FULL }

    /** ticks: how long it takes in all. */
    protected record Job(ResourceKey<Recipe<?>> recipe, ItemStack result, int ticks) {}

    // Sent to the client, which counts on by itself while the machine works.
    protected int progress;
    private int total = 1;
    private Status status = Status.IDLE;
    private ItemStack result = ItemStack.EMPTY;
    private @Nullable ResourceKey<Recipe<?>> recipe;

    /** The slots from here on are the output. */
    private final int firstOutput;

    protected WorkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int inputs, int outputs, int capacity, int maxInsert) {
        super(type, pos, state, inputs + outputs, capacity, maxInsert, 0);
        firstOutput = inputs;
    }

    /** What it should work on now. Null: nothing. */
    protected abstract @Nullable Job job(ServerLevel level);

    /** Takes what this tick costs. False, and nothing taken, if there is not enough. */
    protected abstract boolean pay(Job job);

    /** The result is in the output: use up what it was made from. */
    protected void finished(ServerLevel level, Job job) {}

    @Override
    protected void serverTick(ServerLevel level) {
        Job job = job(level);
        Status before = status;
        boolean changed = false;
        if (!(job == null ? recipe == null : job.recipe.equals(recipe))) {
            progress = 0;
            recipe = job == null ? null : job.recipe;
            result = job == null ? ItemStack.EMPTY : job.result;
            changed = true;
        }
        if (job == null) status = Status.IDLE;
        else {
            if (total != job.ticks) {
                total = job.ticks;
                changed = true;
            }
            status = roomFor(job.result) < 0 ? Status.FULL : pay(job) ? Status.WORKING : Status.STARVED;
            if (status == Status.WORKING) markUnsaved(); // work may be set to cost nothing
            if (status == Status.WORKING && ++progress >= total) {
                int slot = roomFor(job.result);
                put(slot, job.result.copyWithCount(stack(slot).getCount() + job.result.getCount()));
                finished(level, job);
                progress = 0;
                recipe = null; // the next one is a new one, even if it is the same
                changed = true;
            }
        }
        setLit(status == Status.WORKING);
        // Every 5 seconds too: the client counts on where the server rests, far away or when it lags.
        if (changed || status != before || status == Status.WORKING && progress % 100 == 0) sendToClients();
    }

    /** The output slot that takes all of it, or -1. */
    private int roomFor(ItemStack made) {
        int empty = -1;
        for (int slot = firstOutput; slot < items.size(); slot++) {
            ItemStack there = stack(slot);
            if (there.isEmpty()) empty = empty < 0 ? slot : empty;
            else if (ItemStack.isSameItemSameComponents(there, made) && there.getCount() + made.getCount() <= there.getMaxStackSize()) return slot;
        }
        return empty;
    }

    @Override
    public int signal() {
        return ResourceHandlerUtil.getRedstoneSignalFromResourceHandler(items);
    }

    public Status status() {
        return status;
    }

    /** What it works on, by name. */
    protected final @Nullable ResourceKey<Recipe<?>> recipe() {
        return recipe;
    }

    /** What it works on. */
    public ItemStack result() {
        return result;
    }

    /** 0 to 1. */
    public float done(float partialTicks) {
        return Math.min(1, (progress + (status == Status.WORKING ? partialTicks : 0)) / total);
    }

    public int progress() {
        return progress;
    }

    public int total() {
        return total;
    }

    @Override
    public void clientTick(Level level) {
        if (status == Status.WORKING && progress < total) progress++;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", progress);
        output.putInt("total", total);
        output.putInt("status", status.ordinal());
        output.storeNullable("recipe", Recipe.KEY_CODEC, recipe);
        output.store("result", ItemStack.OPTIONAL_CODEC, result);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        progress = input.getIntOr("progress", 0);
        total = Math.max(1, input.getIntOr("total", 1));
        status = Status.values()[Math.clamp(input.getIntOr("status", 0), 0, Status.values().length - 1)];
        recipe = input.read("recipe", Recipe.KEY_CODEC).orElse(null);
        result = input.read("result", SlotItems.STACK).orElse(ItemStack.EMPTY);
    }
}
