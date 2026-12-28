package dev.scultech.machine;

import dev.scultech.cradle.Cradle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.RangedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** The Ichor Crystallarium: grows copies of the gem that lies in it out of ichor. The gem itself is never used up. Its id is older than its name. */
public class IchorGeodeBlockEntity extends WorkBlockEntity {
    public static final int CAPACITY = 8_000;

    public final FluidStore ichor = new FluidStore(this, true, false, () -> CAPACITY, this::markUnsaved);
    public static final int GEM = 0, OUTPUT = 1;

    private final ResourceHandler<ItemResource> output = RangedResourceHandler.ofSingleIndex(items, OUTPUT);
    /** From before it needed a gem: what somebody chose then and was still growing. It is finished, once. */
    private @Nullable ResourceKey<Recipe<?>> chosen;
    private @Nullable CrystalRecipe current;
    /** What the clients know of the ichor, in eighths. */
    private int shown = -1;

    private final ContainerData data = new WorkMenu.Data(this) {
        @Override
        int own(int id) {
            return id == WorkMenu.STORED ? ichor.amount() : current == null ? -1 : current.ichor();
        }
    };

    public IchorGeodeBlockEntity(BlockPos pos, BlockState state) {
        super(Machines.ICHOR_GEODE_ENTITY.get(), pos, state, 1, 1, 1, 0);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        int now = Math.ceilDiv(ichor.amount() * 8, CAPACITY);
        if (now != shown) {
            shown = now;
            sendToClients();
        }
    }

    @Override
    protected boolean accepts(Level level, int slot, ItemResource resource) {
        return slot == GEM && resource.is(CrystalRecipe.GEMS);
    }

    /** Hoppers, pipes and nodes only take the copies. The gem is for players. */
    @Override
    public ResourceHandler<ItemResource> itemsFor(@Nullable Direction side) {
        return output;
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> fluid() {
        return ichor;
    }

    @Override
    protected @Nullable Job job(ServerLevel level) {
        current = null;
        ItemStack gem = stack(GEM);
        if (!gem.isEmpty()) {
            chosen = null;
            RecipeHolder<CrystalRecipe> recipe = CrystalRecipe.of(level.recipeAccess().recipeMap(), gem);
            if (recipe == null) return null; // no longer in the tag
            current = recipe.value();
            return new Job(recipe.id(), gem.copyWithCount(Math.min(current.count(), gem.getMaxStackSize())), current.ticks());
        }
        if (progress == 0) chosen = null;
        if (chosen != null) {
            for (RecipeHolder<CrystalRecipe> recipe : level.recipeAccess().recipeMap().byType(Machines.CRYSTAL_GROWING.get())) {
                if (!recipe.id().equals(chosen)) continue;
                current = recipe.value();
                return new Job(chosen, current.result().create(), current.ticks());
            }
        }
        // Somebody took the gem out: what has grown waits for one of the same kind.
        if (progress > 0 && recipe() != null && !result().isEmpty()) return new Job(recipe(), result(), total());
        return null;
    }

    /** Spread over the whole time, so that it adds up to exactly what the crystal costs. */
    @Override
    protected boolean pay(Job job) {
        if (current == null) return false;
        long all = current.ichor();
        int cost = (int) (all * (progress + 1) / job.ticks() - all * progress / job.ticks());
        // Dry it stands still, also in a tick that happens to cost nothing.
        if (all > 0 && ichor.amount() < Math.max(1, cost)) return false;
        ichor.use(cost);
        return true;
    }

    /** Only the copies count, or a gem alone would give a signal. */
    @Override
    public int signal() {
        return ResourceHandlerUtil.getRedstoneSignalFromResourceHandler(output);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) Cradle.spill(server, pos, ichor.amount());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ichor.serialize(output.child("ichor"));
        output.putBoolean("gem_slot", true);
        output.storeNullable("chosen", Recipe.KEY_CODEC, chosen);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        ichor.deserialize(input.childOrEmpty("ichor"));
        chosen = input.read("chosen", Recipe.KEY_CODEC).orElse(null);
        // Before there was a slot for the gem, the only slot was the output.
        if (!input.getBooleanOr("gem_slot", false) && stack(OUTPUT).isEmpty()) {
            put(OUTPUT, stack(GEM));
            put(GEM, ItemStack.EMPTY);
        }
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new IchorGeodeMenu(id, inventory, data, this);
    }
}
