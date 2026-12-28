package dev.scultech.machine;

import dev.scultech.ModConfig;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Brings up ores by chance. No block in the world is touched. */
public class CoreDrillBlockEntity extends WorkBlockEntity {
    public static final int OUTPUTS = 9, CAPACITY = 50_000, MAX_INSERT = 2_000;
    private static final int RESERVE = 10;

    /** Picked when it starts, so that a full output stops it before it wastes energy. */
    private @Nullable ResourceKey<Recipe<?>> ore;

    // Only on the client. run: 0 = at rest, 1 = at full speed.
    private float run, lastRun, angle, lastAngle;

    private final ContainerData data = new WorkMenu.Data(this) {
        @Override
        int own(int id) {
            return id == WorkMenu.STORED ? energy.getAmountAsInt() : ModConfig.SYNCED.drillEnergy.get();
        }
    };

    public CoreDrillBlockEntity(BlockPos pos, BlockState state) {
        super(Machines.CORE_DRILL_ENTITY.get(), pos, state, 0, OUTPUTS, CAPACITY, MAX_INSERT);
    }

    @Override
    protected boolean accepts(Level level, int slot, ItemResource resource) {
        return false;
    }

    @Override
    public ResourceHandler<ItemResource> itemsFor(@Nullable Direction side) {
        return items;
    }

    @Override
    protected @Nullable Job job(ServerLevel level) {
        Collection<RecipeHolder<DrillingRecipe>> ores = level.recipeAccess().recipeMap().byType(Machines.DRILLING.get());
        RecipeHolder<DrillingRecipe> found = null;
        for (RecipeHolder<DrillingRecipe> any : ores) if (any.id().equals(ore)) found = any;
        if (found == null) {
            long left = ores.stream().mapToLong(any -> any.value().weight()).sum();
            if (left == 0) return null;
            left = (long) (level.getRandom().nextDouble() * left);
            for (RecipeHolder<DrillingRecipe> any : ores) {
                found = any;
                if ((left -= any.value().weight()) < 0) break;
            }
            ore = found.id();
        }
        return new Job(ore, found.value().result().create(), ModConfig.SYNCED.drillTicks.get());
    }

    @Override
    protected boolean pay(Job job) {
        int cost = ModConfig.SYNCED.drillEnergy.get();
        if (energy.getAmountAsInt() < Math.min(CAPACITY, (long) cost * (status() == Status.WORKING ? 1 : Math.min(RESERVE, job.ticks() - progress)))) return false;
        energy.set(Math.max(0, energy.getAmountAsInt() - cost));
        return true;
    }

    @Override
    protected void finished(ServerLevel level, Job job) {
        ore = null;
    }

    // ---- looks ----

    /** Degrees. */
    public float angle(float partialTicks) {
        return Mth.lerp(partialTicks, lastAngle, angle);
    }

    /** 0 = as deep as it goes, 1 = lifted, where it rests. */
    public float height(float partialTicks) {
        float down = Mth.smoothstep(Mth.lerp(partialTicks, lastRun, run));
        return 1 - down * (0.75F + 0.25F * Mth.sin(angle(partialTicks) * Mth.DEG_TO_RAD / 2));
    }

    @Override
    public void clientTick(Level level) {
        super.clientTick(level);
        boolean running = status() == Status.WORKING;
        lastRun = run;
        run = Math.clamp(run + (running ? 0.03F : -0.02F), 0, 1);
        if (angle >= 720) angle -= 720; // two turns: one time up and down
        lastAngle = angle;
        angle += 24 * run;
        if (run < 0.6F) return;

        RandomSource random = level.getRandom();
        double side = random.nextDouble() * Math.PI * 2, dx = Math.cos(side), dz = Math.sin(side);
        double x = worldPosition.getX() + 0.5 + dx * 0.2, y = worldPosition.getY() + 0.22, z = worldPosition.getZ() + 0.5 + dz * 0.2;
        if (random.nextInt(3) == 0) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), x, y, z, dx * 0.7, 0.4, dz * 0.7);
        long beat = level.getGameTime() + worldPosition.hashCode();
        if (Math.floorMod(beat, 24) == 0) level.playLocalSound(worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.12F, 0.5F, false);
        if (Math.floorMod(beat, 7) == 0) SoundEvents.DEEPSLATE.hitSound().ifPresent(sound -> level.playLocalSound(worldPosition, sound.value(), SoundSource.BLOCKS, 0.2F, 0.6F + 0.2F * random.nextFloat(), false));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("ore", Recipe.KEY_CODEC, ore);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        ore = input.read("ore", Recipe.KEY_CODEC).orElse(null);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new CoreDrillMenu(id, inventory, data, this);
    }
}
