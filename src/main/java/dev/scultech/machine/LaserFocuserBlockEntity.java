package dev.scultech.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.transfer.RangedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Melts up to three kinds of items into one, in the point where its lasers meet. */
public class LaserFocuserBlockEntity extends WorkBlockEntity {
    public static final int INPUTS = 3, OUTPUT = 3, CAPACITY = 100_000, MAX_INSERT = 20_000;
    /** With an empty buffer it waits for this many ticks of energy instead of stuttering. */
    static final int RESERVE = 10;

    private final ResourceHandler<ItemResource> input = RangedResourceHandler.of(items, 0, INPUTS), output = RangedResourceHandler.ofSingleIndex(items, OUTPUT);
    private @Nullable FocusingRecipe current;
    /** What the clients have seen in the slots. */
    private int shown;

    private final ContainerData data = new WorkMenu.Data(this) {
        @Override
        int own(int id) {
            return id == WorkMenu.STORED ? energy.getAmountAsInt() : current == null ? 0 : current.cost();
        }
    };

    public LaserFocuserBlockEntity(BlockPos pos, BlockState state) {
        super(Machines.LASER_FOCUSER_ENTITY.get(), pos, state, INPUTS, 1, CAPACITY, MAX_INSERT);
    }

    public static boolean isFocusable(Level level, ItemStack stack) {
        return level.recipeAccess().propertySet(Machines.FOCUSABLE).test(stack);
    }

    /** One slot for each kind, so that pipes cannot fill all of them with the same. */
    @Override
    protected boolean accepts(Level level, int slot, ItemResource resource) {
        if (slot >= INPUTS || !isFocusable(level, resource.toStack())) return false;
        for (int other = 0; other < INPUTS; other++) if (other != slot && items.getResource(other).equals(resource)) return false;
        return true;
    }

    @Override
    public ResourceHandler<ItemResource> itemsFor(@Nullable Direction side) {
        return side == null ? items : side == Direction.DOWN ? output : input;
    }

    @Override
    protected @Nullable Job job(ServerLevel level) {
        current = null;
        if (items.getResource(0).isEmpty() && items.getResource(1).isEmpty() && items.getResource(2).isEmpty()) return null;
        for (RecipeHolder<FocusingRecipe> recipe : level.recipeAccess().recipeMap().byType(Machines.FOCUSING.get())) {
            if (!recipe.value().ingredients().stream().allMatch(needed -> slotOf(needed) >= 0)) continue;
            current = recipe.value();
            return new Job(recipe.id(), current.result().create(), current.ticks());
        }
        return null;
    }

    private int slotOf(SizedIngredient needed) {
        for (int slot = 0; slot < INPUTS; slot++) if (needed.test(stack(slot))) return slot;
        return -1;
    }

    @Override
    protected boolean pay(Job job) {
        int cost = current.cost();
        if (energy.getAmountAsInt() < cost * (status() == Status.WORKING ? 1 : Math.min(RESERVE, job.ticks() - progress))) return false;
        energy.set(energy.getAmountAsInt() - cost);
        return true;
    }

    @Override
    protected void finished(ServerLevel level, Job job) {
        for (SizedIngredient needed : current.ingredients()) {
            int slot = slotOf(needed);
            if (slot < 0) continue; // two of its ingredients were the same item
            ItemStack left = stack(slot);
            left.shrink(needed.count());
            put(slot, left);
        }
    }

    /** Everybody sees what lies in it. */
    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        int now = 0;
        for (int slot = 0; slot < items.size(); slot++) now = now * 31 + 31 * items.getResource(slot).hashCode() + Math.min(4, items.getAmountAsInt(slot));
        if (now == shown) return;
        shown = now;
        sendToClients();
    }

    public ItemStack shown(int slot) {
        return stack(slot);
    }

    @Override
    public void clientTick(Level level) {
        super.clientTick(level);
        if (status() != Status.WORKING) return;
        RandomSource random = level.getRandom();
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 8.2 / 16, z = worldPosition.getZ() + 0.5;
        boolean last = progress() == total() - 1;
        for (int i = last ? 14 : random.nextInt(4) == 0 ? 1 : 0; i > 0; i--) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, random.triangle(0, 0.6), random.triangle(0.2, 0.5), random.triangle(0, 0.6));
        }
        if (last) level.playLocalSound(worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1F, 0.8F, false);
        long beat = level.getGameTime() + worldPosition.hashCode();
        if (Math.floorMod(beat, 60) == 0) level.playLocalSound(worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.3F, 1.4F + 0.5F * done(0), false);
        if (random.nextInt(30) == 0) level.playLocalSound(worldPosition, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.12F, 1.8F, false);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new LaserFocuserMenu(id, inventory, data, this);
    }
}
