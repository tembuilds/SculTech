package dev.scultech.silt;

import dev.scultech.ModConfig;
import dev.scultech.form.Forms;
import dev.scultech.form.ImplantTable;
import dev.scultech.form.Implanting;
import dev.scultech.form.Nanobots;
import dev.scultech.form.Scene;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.SteadyBuffer;
import dev.scultech.machine.Components;
import dev.scultech.machine.SlotItems;
import dev.scultech.mixin.ChunkMapAccess;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.RangedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * The machine: keeps parts and FE, charges, and hands the implant over. In the foot of the table. Who lies on it and since when is known from
 * the scene of that player; how the drones fly is decided by the clients.
 */
public final class FabricatorBlockEntity extends BlockEntity implements MenuProvider, ImplantTable {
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

    private final SteadyBuffer buffer = new SteadyBuffer(CAPACITY, () -> ModConfig.SYNCED.fabricatorInput.get(), this::setChanged);
    public final SimpleEnergyHandler energy = buffer;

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

    private int lastHost = -1;
    private View view = View.NONE;

    public FabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(Silt.FABRICATOR_ENTITY.get(), pos, state);
    }

    public ItemStack implant() {
        return ItemUtil.getStack(items, IMPLANT);
    }

    /** Client. */
    public View view() {
        return view;
    }

    private BlockPos head() {
        return worldPosition.relative(getBlockState().getValue(FabricatorBlock.FACING));
    }

    /** Whoever lies here, or null. Both sides. */
    public @Nullable Player occupant() {
        if (level == null) return null;
        for (Player player : level.players()) {
            Scene scene = ModAttachments.form(player).scene().orElse(null);
            if (scene != null && scene.type().surgical() && scene.machine().equals(Optional.of(worldPosition))) return player;
        }
        return null;
    }

    // ---- every tick

    void serverTick(ServerLevel level) {
        dropCopy(level);
        boolean busy = occupant() != null;
        if (!busy) charge(level);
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

    /** The implant that lies here, and those that live in players nearby. */
    private void charge(ServerLevel level) {
        int rate = ModConfig.SYNCED.fabricatorCharge.get();
        ItemStack implant = implant();
        if (!implant.isEmpty()) {
            SuitData data = Gantry.data(implant);
            int amount = Math.min(rate, Math.min(data.capacity() - data.energy(), energy.getAmountAsInt()));
            if (amount > 0) {
                buffer.use(amount);
                implant.set(ModComponents.SUIT, data.withEnergy(data.energy() + amount));
                items.set(IMPLANT, ItemResource.of(implant), 1);
            }
        }
        if (level.getGameTime() % 5 != 0) return;
        double range = ModConfig.SYNCED.fabricatorRange.get();
        Vec3 middle = Vec3.atCenterOf(worldPosition).add(Vec3.atCenterOf(head())).scale(0.5);
        for (ServerPlayer player : level.players()) {
            if (!Implanting.hosts(player) || !player.isAlive() || player.isSpectator() || !player.position().closerThan(middle, range + 1)) continue; // from its edge
            int amount = (int) Math.min(5L * rate, Math.min(Forms.room(player), energy.getAmountAsInt()));
            if (amount <= 0) continue;
            buffer.use(amount);
            Forms.charge(player, amount);
        }
    }

    /** Chunks and players are saved at different times, so after a crash an implant can be here and in a player. Theirs is the real one. */
    private void dropCopy(ServerLevel level) {
        Optional<UUID> here = Gantry.data(implant()).id();
        if (implant().isEmpty() || here.isEmpty()) return;
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (!Implanting.hosts(player) || !Gantry.data(ModAttachments.implant(player).item()).id().equals(here)) continue;
            items.set(IMPLANT, ItemResource.EMPTY, 0);
            return;
        }
    }

    // ---- what the screen changes: theirs if one lives in them, else the one in the table

    /** Not to be changed. Empty: neither. */
    ItemStack shown(ServerPlayer player) {
        return Implanting.hosts(player) ? Implanting.current(player) : implant();
    }

    void change(ServerPlayer player, ItemStack implant) {
        if (occupant() != null || implant.isEmpty()) return;
        if (Implanting.hosts(player)) Implanting.change(player, implant);
        else if (!implant().isEmpty()) {
            Nanobots.pack(implant, Nanobots.in(implant())); // a Spare Swarm comes without nanobots
            items.set(IMPLANT, ItemResource.of(implant), 1);
        }
    }

    /** 0 = as it was built. False without an implant. */
    public boolean paint(ServerPlayer player, SuitPaint.Channel channel, int colour) {
        ItemStack implant = shown(player).copy();
        if (implant.isEmpty() || occupant() != null) return false;
        Gantry.paint(implant, channel, colour);
        change(player, implant);
        return true;
    }

    /** Client: what was fitted last, and at which game time. */
    public @Nullable SuitModule fitted;
    public long fittedAt;
    private static final int FITTED = 1;

    /** Everybody near sees and hears it. */
    public void fitted(ServerPlayer player, SuitModule module) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        lastHost = Implanting.hosts(player) ? player.getId() : -1;
        publish(serverLevel);
        level.blockEvent(worldPosition, getBlockState().getBlock(), FITTED, module.ordinal());
    }

    @Override
    public boolean triggerEvent(int id, int value) {
        if (id != FITTED || value < 0 || value >= SuitModule.values().length) return super.triggerEvent(id, value);
        if (level != null && level.isClientSide()) {
            fitted = SuitModule.values()[value];
            fittedAt = level.getGameTime();
            onFitted.accept(this, fitted);
        }
        return true;
    }

    // ---- ImplantTable

    @Override
    public boolean holdsImplant() {
        return items.getAmountAsInt(IMPLANT) > 0;
    }

    @Override
    public boolean stocked() {
        return items.complete();
    }

    @Override
    public boolean powered(ServerPlayer player) {
        return player.hasInfiniteMaterials() || energy.getAmountAsInt() >= Implanting.price(holdsImplant());
    }

    @Override
    public boolean taken(ServerPlayer player) {
        Player occupant = occupant();
        return occupant != null && occupant != player;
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
    public boolean receive(ItemStack implant) {
        if (isRemoved() || holdsImplant() || !implant.is(Silt.IMPLANT.get())) return false;
        items.set(IMPLANT, ItemResource.of(implant), 1);
        return true;
    }

    @Override
    public void save() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        setChanged();
        ((ChunkMapAccess) serverLevel.getChunkSource().chunkMap).scultech$save(serverLevel.getChunkAt(worldPosition));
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

    /** The implant whose nanobots one sees here: of whoever lies here, else of whoever changed theirs last, else the one in the table. */
    private ItemStack seen(ServerLevel level) {
        Player player = occupant();
        if (player == null && lastHost >= 0 && level.getEntity(lastHost) instanceof Player last) player = last;
        return player != null && Implanting.hosts(player) ? ModAttachments.implant(player).item() : implant();
    }

    private static SuitPaint paint(ValueInput input, String name) {
        return new SuitPaint(input.getIntOr(name, 0), input.getIntOr(name + "_secondary", 0), input.getIntOr(name + "_glow", 0));
    }

    private static void paint(CompoundTag tag, String name, SuitPaint paint) {
        tag.putInt(name, paint.primary());
        tag.putInt(name + "_secondary", paint.secondary());
        tag.putInt(name + "_glow", paint.glow());
    }

    private void publish(ServerLevel level) {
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

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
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
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        if (player instanceof ServerPlayer owner && !Gantry.data(implant()).returns().isEmpty()) {
            ItemStack implant = implant().copy();
            Implanting.giveBack(owner, implant);
            items.set(IMPLANT, ItemResource.of(implant), 1);
        }
        return new FabricatorMenu(containerId, inventory, items, this);
    }
}
