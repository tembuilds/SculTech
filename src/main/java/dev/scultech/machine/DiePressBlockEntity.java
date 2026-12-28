package dev.scultech.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.RangedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** The ram falls so that it hits {@link #AFTER_HIT} ticks before the plate is done. */
public class DiePressBlockEntity extends MachineBlockEntity {
    public static final int INPUT = 0, OUTPUT = 1;
    public static final int CAPACITY = 20_000, MAX_INSERT = 2_000, AFTER_HIT = 10;
    /** With an empty buffer it waits for this many ticks of energy instead of stuttering. */
    private static final int RESERVE = 10;

    private final ResourceHandler<ItemResource> input = RangedResourceHandler.ofSingleIndex(items, INPUT);
    private final ResourceHandler<ItemResource> output = RangedResourceHandler.ofSingleIndex(items, OUTPUT);
    private final RecipeManager.CachedCheck<SingleRecipeInput, PressingRecipe> check = RecipeManager.createCheck(Machines.PRESSING.get());

    // Sent to the client, which counts on by itself while the press works.
    private int progress, total = 60;
    private boolean working, starved;
    private ItemStack result = ItemStack.EMPTY;

    private int cost = 40;
    private @Nullable ResourceKey<Recipe<?>> recipe;
    private ItemResource shownInput = ItemResource.EMPTY, shownOutput = ItemResource.EMPTY;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return switch (id) {
                case DiePressMenu.ENERGY -> energy.getAmountAsInt();
                case DiePressMenu.PROGRESS -> progress;
                case DiePressMenu.TOTAL -> total;
                case DiePressMenu.USE -> working ? cost : starved ? -1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int id, int value) {}

        @Override
        public int getCount() {
            return DiePressMenu.DATA_COUNT;
        }
    };

    public DiePressBlockEntity(BlockPos pos, BlockState state) {
        super(Machines.DIE_PRESS_ENTITY.get(), pos, state, 2, CAPACITY, MAX_INSERT, 0);
    }

    public static boolean isPressable(Level level, ItemStack stack) {
        return level.recipeAccess().propertySet(Machines.PRESSABLE).test(stack);
    }

    @Override
    protected boolean accepts(Level level, int slot, ItemResource resource) {
        return slot == INPUT && isPressable(level, resource.toStack());
    }

    @Override
    public ResourceHandler<ItemResource> itemsFor(@Nullable Direction side) {
        return side == null ? items : side == Direction.DOWN ? output : input;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        ItemStack in = stack(INPUT);
        SingleRecipeInput wanted = new SingleRecipeInput(in);
        RecipeHolder<PressingRecipe> found = in.isEmpty() ? null : check.getRecipeFor(wanted, level).orElse(null);
        ItemStack made = found == null ? ItemStack.EMPTY : found.value().assemble(wanted);
        boolean wasWorking = working, changed = false;
        if (found == null || !fits(made)) {
            working = false;
            changed = progress > 0;
            progress = 0;
            recipe = null;
        } else {
            if (!found.id().equals(recipe)) {
                changed = progress > 0;
                progress = 0;
                recipe = found.id();
            }
            total = found.value().ticks();
            cost = found.value().energyPerTick();
            int needed = cost * (working ? 1 : Math.min(RESERVE, total - progress));
            working = energy.getAmountAsInt() >= needed;
            if (working) {
                if (progress == 0) {
                    result = made;
                    changed = true;
                }
                energy.set(energy.getAmountAsInt() - cost);
                if (++progress >= total) {
                    progress = 0;
                    in.shrink(1);
                    put(INPUT, in);
                    put(OUTPUT, made.copyWithCount(stack(OUTPUT).getCount() + made.getCount()));
                }
            }
        }
        starved = !working && found != null && fits(made);
        setLit(working);
        ItemResource nowIn = items.getResource(INPUT), nowOut = items.getResource(OUTPUT);
        if (changed || working != wasWorking || !nowIn.equals(shownInput) || !nowOut.equals(shownOutput)) {
            shownInput = nowIn;
            shownOutput = nowOut;
            sendToClients();
        }
    }

    private boolean fits(ItemStack made) {
        ItemStack there = stack(OUTPUT);
        return there.isEmpty() || ItemStack.isSameItemSameComponents(there, made) && there.getCount() + made.getCount() <= there.getMaxStackSize();
    }

    @Override
    public int signal() {
        return ResourceHandlerUtil.getRedstoneSignalFromResourceHandler(items);
    }

    // ---- looks ----

    /** Ticks since the cycle began. */
    public float cycle(float partialTicks) {
        return working ? Math.min(progress + partialTicks, total) : progress;
    }

    public int total() {
        return total;
    }

    public int hitTick() {
        return Math.max(1, total - AFTER_HIT);
    }

    /** What lies under the ram. */
    public ItemStack shownItem() {
        if (progress >= hitTick()) return result;
        ItemStack in = stack(INPUT);
        return in.isEmpty() ? stack(OUTPUT) : in;
    }

    @Override
    public void clientTick(Level level) {
        if (!working || progress >= total) return;
        progress++;
        if (progress == 2) level.playLocalSound(worldPosition, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.12F, 0.6F, false);
        if (progress == hitTick()) hit(level);
    }

    private void hit(Level level) {
        level.playLocalSound(worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.22F, 0.75F, false);
        level.playLocalSound(worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.35F, 0.55F, false);
        RandomSource random = level.getRandom();
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 5.3 / 16, z = worldPosition.getZ() + 0.5;
        for (int i = 0; i < 17; i++) {
            double angle = random.nextDouble() * Math.PI * 2, dx = Math.cos(angle), dz = Math.sin(angle), up = 0.08 + random.nextDouble() * 0.14;
            double speed = i < 3 ? 0.6 : i < 14 ? 0.08 + random.nextDouble() * 0.12 : 0.03;
            ParticleOptions kind = i < 3 ? ParticleTypes.ELECTRIC_SPARK : i < 14 ? new ItemParticleOption(ParticleTypes.ITEM, Items.BLAZE_POWDER) : ParticleTypes.SMOKE;
            level.addParticle(kind, x + dx * 0.3, y, z + dz * 0.3, dx * speed, up, dz * speed);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", progress);
        output.putInt("total", total);
        output.putBoolean("working", working);
        output.storeNullable("recipe", Recipe.KEY_CODEC, recipe);
        output.store("result", ItemStack.OPTIONAL_CODEC, result);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        progress = input.getIntOr("progress", 0);
        total = Math.max(1, input.getIntOr("total", 60));
        working = input.getBooleanOr("working", false);
        recipe = input.read("recipe", Recipe.KEY_CODEC).orElse(null);
        result = input.read("result", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new DiePressMenu(id, inventory, data, this);
    }
}
