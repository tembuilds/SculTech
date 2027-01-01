package dev.scultech.silt;

import dev.scultech.ModConfig;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.ImplantTable;
import dev.scultech.form.Implanting;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.Gantry;
import dev.scultech.machine.Components;
import dev.scultech.machine.SlotItems;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.RangedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The machine: keeps parts and FE, charges, and hands the implant over. In the foot of the table. Who lies on it and since when is known from
 * the scene of that player; how the drones fly is decided by the clients.
 */
public final class FabricatorBlockEntity extends ImplantStation {
    /** What a SILT is made of, each with a slot of its own that takes no more than is needed. */
    public enum Part {
        CORE(1), CANISTER(4), PLATE(8), THRUSTER(4);

        public final int count;

        Part(int count) {
            this.count = count;
        }

        public Item item() {
            return switch (this) {
                case CORE -> Silt.CORE.get();
                case CANISTER -> Silt.CANISTER.get();
                case PLATE -> Components.CINDERSTEEL_PLATE.get();
                case THRUSTER -> Components.THRUSTER.get();
            };
        }
    }

    /** The slot after those of the parts. */
    public static final int IMPLANT = Part.values().length, SLOTS = IMPLANT + 1;
    public static final int CAPACITY = 4_000_000;

    /**
     * What clients know.
     *
     * @param canisters 0..4
     * @param implant   one lies in it
     * @param charge    0..16, how full it is with FE
     * @param colours   of the implant whose nanobots one sees
     * @param paint     of the implant that lies in it, or else the same
     * @param host      entity id of the player whose implant got a module last, -1: the one in the table did
     */
    public record View(boolean core, int canisters, boolean implant, int charge, SuitPaint colours, SuitPaint paint, int host) {
        static final View NONE = new View(false, 0, false, 0, SuitPaint.NONE, SuitPaint.NONE, -1);
    }

    private static Consumer<FabricatorBlockEntity> clientTicker = table -> {};
    private static BiConsumer<FabricatorBlockEntity, SuitModule> onFitted = (table, module) -> {};

    /** For the client half of the mod: sounds and grains. */
    public static void onClient(Consumer<FabricatorBlockEntity> ticker, BiConsumer<FabricatorBlockEntity, SuitModule> fitted) {
        clientTicker = ticker;
        onFitted = fitted;
    }

    /** Also used, without a block entity, by the client side menu. */
    public static class Items extends SlotItems {
        Items() {
            super(SLOTS);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return index == IMPLANT ? resource.is(Silt.IMPLANT.get()) : resource.is(Part.values()[index].item());
        }

        @Override
        protected int getCapacity(int index, ItemResource resource) {
            return index == IMPLANT ? 1 : Part.values()[index].count;
        }

        public boolean complete() {
            for (Part part : Part.values()) if (getAmountAsInt(part.ordinal()) < part.count) return false;
            return true;
        }
    }

    public final Items items = new Items() {
        /** While somebody lies here nothing goes in, and nothing comes out: neither by hand nor by pipe. */
        @Override
        public boolean isValid(int index, ItemResource resource) {
            return super.isValid(index, resource) && occupant() == null;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return occupant() == null ? super.extract(index, resource, amount, transaction) : 0;
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previous) {
            setChanged();
        }
    };

    /** For hoppers and pipes: parts in, nothing out. */
    public final ResourceHandler<ItemResource> supply = new RangedResourceHandler<>(items, 0, IMPLANT) {
        @Override
        public int extract(ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    };

    private View view = View.NONE;

    public FabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(Silt.FABRICATOR_ENTITY.get(), pos, state, IMPLANT, CAPACITY, () -> ModConfig.SYNCED.fabricatorInput.get());
    }

    @Override
    public FormType kind() {
        return FormType.SILT;
    }

    @Override
    public String key() {
        return "fabricator";
    }

    @Override
    public Items items() {
        return items;
    }

    @Override
    protected void fits(SuitModule module) {
        onFitted.accept(this, module);
    }

    /** Client. */
    public View view() {
        return view;
    }

    private BlockPos head() {
        return worldPosition.relative(getBlockState().getValue(FabricatorBlock.FACING));
    }

    // ---- every tick

    void serverTick(ServerLevel level) {
        dropCopy(level);
        boolean busy = occupant() != null;
        if (!busy) charge(level, ModConfig.SYNCED.fabricatorCharge.get(), ModConfig.SYNCED.fabricatorRange.get(), Vec3.atCenterOf(worldPosition).add(Vec3.atCenterOf(head())).scale(0.5));
        buffer.newTick();
        int light = busy ? 2 : energy.getAmountAsInt() > 0 ? 1 : 0;
        if (getBlockState().getValue(FabricatorBlock.LIGHT) != light) {
            for (BlockPos pos : new BlockPos[] {worldPosition, head()}) {
                if (level.isLoaded(pos) && level.getBlockState(pos).is(getBlockState().getBlock())) {
                    level.setBlock(pos, level.getBlockState(pos).setValue(FabricatorBlock.LIGHT, light), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
        publish(level);
    }

    void clientTick() {
        clientTicker.accept(this);
    }

    // ---- ImplantTable

    @Override
    public boolean stocked() {
        return items.complete();
    }

    @Override
    public boolean powered(ServerPlayer player) {
        return player.hasInfiniteMaterials() || energy.getAmountAsInt() >= Implanting.price(holdsImplant());
    }

    @Override
    public ItemStack assemble(ServerPlayer player) {
        boolean again = holdsImplant();
        if (!again && !stocked() || !powered(player)) return ItemStack.EMPTY;
        ItemStack implant = again ? implant() : new ItemStack(Silt.IMPLANT.get());
        if (!player.hasInfiniteMaterials()) buffer.use(Implanting.price(again));
        if (again) items.set(IMPLANT, ItemResource.EMPTY, 0);
        else for (Part part : Part.values()) items.set(part.ordinal(), ItemResource.EMPTY, 0); // a slot never holds more than one needs
        return implant;
    }

    @Override
    public boolean intact() {
        return !isRemoved() && level != null && level.getBlockState(head()).is(getBlockState().getBlock());
    }

    @Override
    public Vec3 anchor() {
        return Vec3.atBottomCenterOf(head()).add(0, FabricatorBlock.HEIGHT, 0);
    }

    @Override
    public float yaw() {
        return getBlockState().getValue(FabricatorBlock.FACING).getOpposite().toYRot();
    }

    /** Which way the head points. */
    public Direction facing() {
        return getBlockState().getValue(FabricatorBlock.FACING);
    }

    // ---- saving, clients

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        items.serialize(output.child("items"));
        energy.serialize(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        if (input.getBooleanOr("view", false)) { // the small tag for clients
            view = new View(input.getBooleanOr("core", false), input.getIntOr("canisters", 0), input.getBooleanOr("implant", false), input.getIntOr("charge", 0),
                    paint(input, "paint"), paint(input, "item"), input.getIntOr("host", -1));
            return;
        }
        items.deserialize(input.childOrEmpty("items"));
        energy.deserialize(input);
    }

    @Override
    protected void publish(ServerLevel level) {
        SuitPaint colours = Gantry.colours(seen(level));
        View now = new View(items.getAmountAsInt(Part.CORE.ordinal()) > 0, items.getAmountAsInt(Part.CANISTER.ordinal()), holdsImplant(),
                (int) (energy.getAmountAsInt() * 16L / CAPACITY), colours, holdsImplant() ? Gantry.colours(implant()) : colours, lastHost);
        if (now.equals(view)) return;
        view = now;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("view", true);
        tag.putBoolean("core", view.core);
        tag.putInt("canisters", view.canisters);
        tag.putBoolean("implant", view.implant);
        tag.putInt("charge", view.charge);
        paint(tag, "paint", view.colours);
        paint(tag, "item", view.paint);
        tag.putInt("host", view.host);
        return tag;
    }

    // The item keeps the FE, together with copy_components in the loot table.

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        energy.set(Math.clamp(components.getOrDefault(Silt.STORED.get(), 0), 0, CAPACITY));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (energy.getAmountAsInt() > 0) components.set(Silt.STORED.get(), energy.getAmountAsInt());
    }

    @Override
    @Deprecated
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("energy");
    }

    /** Pipes at the head ask for this machine too, and must hear when it comes or goes. */
    private void tellHead() {
        if (level != null && !level.isClientSide() && getBlockState().getValue(FabricatorBlock.PART) == BedPart.FOOT) level.invalidateCapabilities(head());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        tellHead();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        tellHead();
    }

    /** Server, when the block is really gone. Whoever lies here gets up unchanged, and what was in it falls out. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!(level instanceof ServerLevel)) return;
        if (occupant() instanceof ServerPlayer player) Forms.interrupt(player);
        Containers.dropContents(level, pos, items.copyToList());
        for (int i = 0; i < SLOTS; i++) items.set(i, ItemResource.EMPTY, 0);
    }

    // ---- menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        giveBack(player);
        return new FabricatorMenu(containerId, inventory, items, this);
    }
}
