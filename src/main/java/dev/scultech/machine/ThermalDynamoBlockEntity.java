package dev.scultech.machine;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.SlotProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/** Burns furnace fuel. Cooling multiplies the output, never the fuel use. */
public class ThermalDynamoBlockEntity extends MachineBlockEntity {
    public static final int OUTPUT = 40, CAPACITY = 50_000, PUSH = 2_000;
    /** After running full, it waits until this many ticks of output fit again, so that it does not flicker. */
    private static final int REST = 40;

    private final List<BlockCapabilityCache<EnergyHandler, @Nullable Direction>> neighbours = new ArrayList<>(6);
    private int firstNeighbour;
    private boolean lookAround = true;
    private Cooling cooling = Cooling.NONE;
    private int burnLeft, burnTotal;
    private boolean full;
    private float heat;

    // client only
    private float speed, angle, lastAngle;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return switch (id) {
                case ThermalDynamoMenu.ENERGY -> energy.getAmountAsInt();
                case ThermalDynamoMenu.BURN_LEFT -> burnLeft;
                case ThermalDynamoMenu.BURN_TOTAL -> burnTotal;
                case ThermalDynamoMenu.COOLING -> cooling.ordinal();
                case ThermalDynamoMenu.HEAT -> Math.round(heat * 10);
                case ThermalDynamoMenu.RUNNING -> isRunning() ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int id, int value) {}

        @Override
        public int getCount() {
            return ThermalDynamoMenu.DATA_COUNT;
        }
    };

    /** From below only what is left of the fuel comes out, such as empty buckets. */
    private final ResourceHandler<ItemResource> below = new DelegatingResourceHandler<>(items) {
        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int insert(ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return isFuel(resource.toStack()) ? 0 : super.extract(index, resource, amount, transaction);
        }

        @Override
        public int extract(ItemResource resource, int amount, TransactionContext transaction) {
            return isFuel(resource.toStack()) ? 0 : super.extract(resource, amount, transaction);
        }
    };

    public ThermalDynamoBlockEntity(BlockPos pos, BlockState state) {
        super(Machines.THERMAL_DYNAMO_ENTITY.get(), pos, state, 1, CAPACITY, 0, PUSH);
    }

    public static boolean isFuel(ItemStack stack) {
        return stack.has(DataComponents.COOKING_FUEL);
    }

    @Override
    protected boolean accepts(Level level, int slot, ItemResource resource) {
        return isFuel(resource.toStack());
    }

    @Override
    public ResourceHandler<ItemResource> itemsFor(@Nullable Direction side) {
        return side == Direction.DOWN ? below : items;
    }

    public Cooling cooling() {
        return cooling;
    }

    public boolean isRunning() {
        return getBlockState().getValue(MachineBlock.LIT);
    }

    void neighboursChanged() {
        lookAround = true;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel server)) return;
        neighbours.clear();
        for (Direction side : Direction.values()) {
            neighbours.add(BlockCapabilityCache.create(Capabilities.Energy.BLOCK, server, worldPosition.relative(side), side.getOpposite(), () -> !isRemoved(), () -> {}));
        }
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (lookAround || level.getGameTime() % 20 == 0) { // now and then as well: the neighbour may be in a chunk that loads later
            lookAround = false;
            Cooling now = Cooling.around(level, worldPosition);
            if (now != cooling) {
                cooling = now;
                sendToClients();
            }
        }
        int rate = cooling.apply(OUTPUT);
        int space = CAPACITY - energy.getAmountAsInt();
        full = space < (full ? rate * REST : rate); // it never burns fuel for energy that has no room
        if (!full && burnLeft == 0) lightNext(level);
        boolean running = !full && burnLeft > 0;
        if (running) {
            burnLeft--;
            energy.set(energy.getAmountAsInt() + rate);
        }
        setLit(running);
        heat = Mth.approach(heat, running ? 1000F / cooling.tenths : 0, running ? 0.5F : 0.25F);
        push();
    }

    private void lightNext(ServerLevel level) {
        ItemStack fuel = stack(0);
        if (fuel.isEmpty()) return;
        burnTotal = burnLeft = burnTime(level, fuel);
        if (burnLeft <= 0) return;
        ItemStackTemplate rest = fuel.getCraftingRemainder();
        fuel.shrink(1);
        put(0, fuel.isEmpty() && rest != null ? rest.create() : fuel);
    }

    /** Burn times are formulas from data packs now, and those want to know the machine that asks. */
    private int burnTime(ServerLevel level, ItemStack fuel) {
        LootContext context = new LootContext.Builder(new LootParams.Builder(level)
                .withParameter(LootContextParams.BLOCK_STATE, getBlockState())
                .withParameter(LootContextParams.BLOCK_ENTITY, this)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                .withParameter(LootContextParams.CONTAINER, (SlotProvider) slot -> null)
                .create(LootContextParamSets.CONTAINER_PROCESS)).create(Optional.empty());
        return ResolvableInt.getFromItem(fuel, DataComponents.COOKING_FUEL, CookingFuel::burnTime, context, 0);
    }

    private void push() {
        if (neighbours.isEmpty()) return;
        firstNeighbour++; // so that nobody is always served last
        for (int i = 0; i < 6 && energy.getAmountAsInt() > 0; i++) {
            EnergyHandlerUtil.move(energy, neighbours.get((firstNeighbour + i) % 6).getCapability(), PUSH, null);
        }
    }

    @Override
    public int signal() {
        return EnergyHandlerUtil.getRedstoneSignalFromEnergyHandler(energy);
    }

    // ---- looks ----

    /** Degrees. */
    public float wheelAngle(float partialTicks) {
        return Mth.lerp(partialTicks, lastAngle, angle);
    }

    @Override
    public void clientTick(Level level) {
        boolean running = isRunning();
        float target = running ? 9F * cooling.tenths / 10 : 0;
        speed += (target - speed) * (running ? 0.04F : 0.02F);
        if (Math.abs(speed) < 0.05F) speed = 0;
        if (angle >= 360) angle -= 360;
        lastAngle = angle;
        angle += speed;
        if (!running) return;

        RandomSource random = level.getRandom();
        if (random.nextInt(5) == 0) {
            Vec3 stack = at(12.3, 16.1, 8);
            level.addParticle(ParticleTypes.SMOKE, stack.x, stack.y, stack.z, 0, 0.03, 0);
        }
        if (random.nextInt(12) == 0) {
            level.playLocalSound(worldPosition, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.7F, 1F, false);
        }
        if (level.getGameTime() % 60 == Math.floorMod(worldPosition.hashCode(), 60)) {
            level.playLocalSound(worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.25F, 0.7F + speed / 27F, false);
        }
        if (cooling == Cooling.WATER && random.nextInt(3) == 0) {
            // Steam where the fins are, on the sides that touch water.
            Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            if (Cooling.of(level.getBlockState(worldPosition.relative(side))) == Cooling.WATER) {
                double along = random.nextDouble() * 0.8 - 0.4;
                level.addParticle(ParticleTypes.CLOUD, worldPosition.getX() + 0.5 + side.getStepX() * 0.52 + side.getStepZ() * along, worldPosition.getY() + 0.95,
                        worldPosition.getZ() + 0.5 + side.getStepZ() * 0.52 + side.getStepX() * along, 0, 0.05, 0);
            }
            if (random.nextInt(20) == 0) level.playLocalSound(worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.12F, 1.6F, false);
        }
    }

    /** A point of the model (in 1/16, as if it faced north) in the world. */
    private Vec3 at(double x, double y, double z) {
        double dx = x / 16 - 0.5, dz = z / 16 - 0.5;
        Vec3 turned = switch (getBlockState().getValue(MachineBlock.FACING)) {
            case EAST -> new Vec3(-dz, 0, dx);
            case SOUTH -> new Vec3(-dx, 0, -dz);
            case WEST -> new Vec3(dz, 0, -dx);
            default -> new Vec3(dx, 0, dz);
        };
        return turned.add(worldPosition.getX() + 0.5, worldPosition.getY() + y / 16, worldPosition.getZ() + 0.5);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("burn_left", burnLeft);
        output.putInt("burn_total", burnTotal);
        output.putInt("cooling", cooling.ordinal());
        output.putFloat("heat", heat);
        output.putBoolean("full", full);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        burnLeft = input.getIntOr("burn_left", 0);
        burnTotal = input.getIntOr("burn_total", 0);
        cooling = Cooling.byId(input.getIntOr("cooling", 0));
        heat = input.getFloatOr("heat", 0);
        full = input.getBooleanOr("full", false);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ThermalDynamoMenu(id, inventory, data, this);
    }
}
