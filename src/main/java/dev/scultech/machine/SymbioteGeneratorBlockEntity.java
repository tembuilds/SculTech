package dev.scultech.machine;

import dev.scultech.ModConfig;
import dev.scultech.cradle.Cradle;
import dev.scultech.form.SymbioteData;
import dev.scultech.registry.ModComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** A symbiote runs in a wheel. It is kept as the item it was, so it comes out as it went in. */
public class SymbioteGeneratorBlockEntity extends MachineBlockEntity {
    public static final int CAPACITY = 50_000, TANK = 8_000;
    /** After running full, it waits until this many ticks of output fit again, so that it does not flicker. */
    private static final int REST = 40;

    public final FluidStore ichor = new FluidStore(this, true, false, () -> TANK, this::markUnsaved);
    private @Nullable BlockCapabilityCache<EnergyHandler, @Nullable Direction> port;
    private Direction portSide = Direction.NORTH;
    private boolean full;
    private int rate;
    private ItemResource shown = ItemResource.EMPTY;

    // client only
    private float speed, angle, lastAngle;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return switch (id) {
                case SymbioteGeneratorMenu.ENERGY -> energy.getAmountAsInt();
                case SymbioteGeneratorMenu.ICHOR -> ichor.amount();
                case SymbioteGeneratorMenu.RATE -> rate;
                default -> 0;
            };
        }

        @Override
        public void set(int id, int value) {}

        @Override
        public int getCount() {
            return SymbioteGeneratorMenu.DATA_COUNT;
        }
    };

    public SymbioteGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(Machines.SYMBIOTE_GENERATOR_ENTITY.get(), pos, state, 1, CAPACITY, 0, CAPACITY);
    }

    public static boolean isSymbiote(ItemStack stack) {
        return stack.is(Cradle.SYMBIOTE) && stack.has(ModComponents.SYMBIOTE);
    }

    /** FE per tick this symbiote makes while it has ichor. */
    public static int fedRate(@Nullable SymbioteData symbiote) {
        int learned = symbiote == null ? 0 : symbiote.genome().growth().learned().size();
        return (int) Math.round(ModConfig.SYNCED.generatorFed.get() * Math.min(ModConfig.SYNCED.generatorMost.get(), 1 + learned * ModConfig.SYNCED.generatorBonus.get()));
    }

    @Override
    protected boolean accepts(Level level, int slot, ItemResource resource) {
        return isSymbiote(resource.toStack());
    }

    /** Not registered: no pipe takes a symbiote away. */
    @Override
    public ResourceHandler<ItemResource> itemsFor(@Nullable Direction side) {
        return items;
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> fluid() {
        return ichor;
    }

    /** The marked face at the back. */
    private Direction portSide() {
        return getBlockState().getValue(MachineBlock.FACING).getOpposite();
    }

    /** Whoever remembers what a face gives has to ask again when it is turned. */
    @Override
    public void setBlockState(BlockState state) {
        Direction before = portSide();
        super.setBlockState(state);
        if (before != portSide()) invalidateCapabilities();
    }

    /** Energy leaves through the port alone. Without a side somebody only wants to look. */
    @Nullable EnergyHandler energyAt(@Nullable Direction side) {
        return side == null || side == portSide() ? energy : null;
    }

    @Nullable ResourceHandler<FluidResource> ichorAt(@Nullable Direction side) {
        return side == portSide() ? null : ichor;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        ItemStack symbiote = stack(0);
        int mb = ModConfig.SYNCED.generatorIchor.get();
        boolean fed = ichor.amount() >= mb;
        int make = symbiote.isEmpty() ? 0 : fed ? fedRate(symbiote.get(ModComponents.SYMBIOTE)) : ModConfig.SYNCED.generatorIdle.get();
        int space = CAPACITY - energy.getAmountAsInt();
        full = space < (full ? Math.min(CAPACITY / 2, make * REST) : make); // it uses no ichor for energy that has no room
        int now = full ? 0 : make;
        if (now > 0) {
            energy.set(energy.getAmountAsInt() + now);
            if (fed) ichor.use(mb);
        }
        setLit(now > 0);
        ItemResource inside = items.getResource(0);
        if (now != rate || !inside.equals(shown)) {
            rate = now;
            shown = inside;
            sendToClients();
        }
        push(level);
    }

    private void push(ServerLevel level) {
        if (port == null || portSide != portSide()) {
            portSide = portSide();
            port = BlockCapabilityCache.create(Capabilities.Energy.BLOCK, level, worldPosition.relative(portSide), portSide.getOpposite(), () -> !isRemoved(), () -> {});
        }
        if (energy.getAmountAsInt() > 0) EnergyHandlerUtil.move(energy, port.getCapability(), CAPACITY, null);
    }

    @Override
    public int signal() {
        return EnergyHandlerUtil.getRedstoneSignalFromEnergyHandler(energy);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) Cradle.spill(server, pos, ichor.amount());
    }

    // ---- looks ----

    /** FE per tick it makes right now. */
    public int rate() {
        return rate;
    }

    public ItemStack symbiote() {
        return stack(0);
    }

    /** Degrees. */
    public float wheelAngle(float partialTicks) {
        return Mth.lerp(partialTicks, lastAngle, angle);
    }

    @Override
    public void clientTick(Level level) {
        float target = rate == 0 ? 0 : 4 + 14F * Math.min(1, rate / 480F);
        speed += (target - speed) * 0.05F;
        if (target == 0 && speed < 0.05F) speed = 0;
        if (angle >= 360) angle -= 360;
        lastAngle = angle;
        angle += speed;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ichor.serialize(output.child("ichor"));
        output.putInt("rate", rate);
        output.putBoolean("full", full);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        ichor.deserialize(input.childOrEmpty("ichor"));
        rate = input.getIntOr("rate", 0);
        full = input.getBooleanOr("full", false);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SymbioteGeneratorMenu(id, inventory, data, this);
    }
}
