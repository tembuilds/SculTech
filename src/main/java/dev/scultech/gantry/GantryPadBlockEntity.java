package dev.scultech.gantry;

import dev.scultech.ModConfig;
import dev.scultech.machine.SlotItems;
import dev.scultech.form.Calling;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Scene;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitDock;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.form.Vitals;
import dev.scultech.gantry.SuitSection.Supply;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.RangedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/** The machine: stores, welds, charges, and hands the suit over. How it moves is decided by the clients, from the few facts in {@link View}. */
public final class GantryPadBlockEntity extends BlockEntity implements MenuProvider, SuitDock {
    public static final int SUIT = 0, ARMOUR = 7, SLOTS = 11;
    public static final int CAPACITY = 800_000, DRESSING = 10_000;
    /** Ticks on the pad before it takes hold, so that running across it does nothing. */
    static final int STEADY = 6;

    /** What the machine is doing or waiting for, in the order in which it is checked. */
    public enum Status { BUSY, NO_SUIT, NO_ARMS, MISSING, OCCUPIED, NO_POWER, WELDING, LOW, CHARGING, READY }

    /**
     * What clients know.
     *
     * @param kind     which suit is docked, RIVET while there is none
     * @param charge   0..16, how full the docked suit is
     * @param colours  of the docked suit
     * @param modules  in it
     * @param progress ticks welded at game time {@code since}, still counting while working
     */
    public record View(boolean suit, FormType kind, int sections, int charge, boolean working, int progress, long since, boolean leftArm, boolean rightArm, SuitPaint colours, List<SuitModule> modules) {
        static final View NONE = new View(false, FormType.RIVET, 0, 0, false, 0, 0, false, false, SuitPaint.NONE, List.of());

        View timed(int newProgress, long newSince) {
            return new View(suit, kind, sections, charge, working, newProgress, newSince, leftArm, rightArm, colours, modules);
        }

        /** The primary colour, 0 = bare metal. */
        public int paint() {
            return colours.primary();
        }

        public float weldFrame(long gameTime, float partialTick) {
            return working ? Math.clamp(progress + (gameTime - since) + partialTick, 0F, SuitSection.ticks(kind)) : progress;
        }
    }

    private static Consumer<GantryPadBlockEntity> clientTicker = pad -> {};

    /** For the client half of the mod: sounds and sparks. */
    public static void onClientTick(Consumer<GantryPadBlockEntity> ticker) {
        clientTicker = ticker;
    }

    /** Also used, without a block entity, by the client side menu. */
    public static class Items extends SlotItems {
        Items() {
            super(SLOTS);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            ItemStack stack = resource.toStack();
            if (index == SUIT) return Gantry.isSuit(stack);
            if (index >= ARMOUR) return armourSlot(stack) != null;
            Supply supply = Supply.at(kind(), index);
            return supply != null && supply.accepts(stack);
        }

        /** Which suit is being built here: it decides what goes into the slots 1 to 6. RIVET while there is none. */
        FormType kind() {
            return Gantry.data(ItemUtil.getStack(this, SUIT)).kind();
        }

        /** Only what this suit is made of. Parts of the other kind may still lie in the slots. */
        int stored(Supply supply) {
            return supply.accepts(ItemUtil.getStack(this, supply.slot)) ? getAmountAsInt(supply.slot) : 0;
        }

        /**
         * Pads from before every material had one slot may hold parts in slots that nobody sees any more, or in one that is for something else now.
         * They move to where they belong as soon as there is room, and nothing gets lost.
         */
        void tidy() {
            boolean finished = Gantry.data(ItemUtil.getStack(this, SUIT)).finished();
            for (int i = SUIT + 1; i < ARMOUR; i++) {
                ItemStack stack = ItemUtil.getStack(this, i);
                Supply here = Supply.at(kind(), i);
                if (stack.isEmpty() || here != null && here.accepts(stack)) continue;
                int to = -1;
                for (Supply supply : Supply.of(kind())) {
                    // Parts of the other suit come out of an unseen slot once nothing is being built, where they would only be in the way.
                    if (supply.slot != i && (supply.accepts(stack) || finished && here == null && getAmountAsInt(supply.slot) == 0 && Supply.of(kind()).stream().noneMatch(own -> own.accepts(stack)))) {
                        to = supply.slot;
                        break;
                    }
                }
                ItemResource what = getResource(i);
                if (to < 0 || getAmountAsInt(to) > 0 && !getResource(to).equals(what)) continue;
                int moved = Math.min(getAmountAsInt(i), stack.getMaxStackSize() - getAmountAsInt(to));
                if (moved <= 0) continue;
                int left = getAmountAsInt(i) - moved;
                set(to, what, getAmountAsInt(to) + moved);
                set(i, left == 0 ? ItemResource.EMPTY : what, left);
            }
        }
    }

    private static @Nullable EquipmentSlot armourSlot(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR ? equippable.slot() : null;
    }

    public final Items items = new Items() {
        @Override
        public boolean isValid(int index, ItemResource resource) {
            return super.isValid(index, resource) && (index != SUIT || occupant == null);
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previous) {
            setChanged();
            if (index != SUIT) return;
            ItemStack now = ItemUtil.getStack(this, SUIT);
            if (previous.isEmpty() || now.isEmpty() || Gantry.data(previous).kind() != Gantry.data(now).kind() || Gantry.data(previous).sections() != Gantry.data(now).sections()) progress = 0;
        }
    };

    private final SteadyBuffer buffer = new SteadyBuffer(CAPACITY, () -> ModConfig.SYNCED.gantryInput.get(), this::setChanged);
    public final SimpleEnergyHandler energy = buffer;

    /** For hoppers and pipes: ingredients in, nothing out. */
    public final ResourceHandler<ItemResource> supply = new RangedResourceHandler<>(items, 1, ARMOUR) {
        @Override
        public int extract(ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    };

    private int progress;
    private boolean working;
    private Status status = Status.NO_SUIT;
    private @Nullable ServerPlayer occupant; // whoever a scene is running for
    private @Nullable UUID visitor; // whoever stands on it
    private int visit; // for how many ticks already, -1 = dealt with until they step off
    private @Nullable Status told; // the last thing the visitor was told
    private boolean returned; // a Starling came home just now
    private View view = View.NONE;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return switch (id) {
                case GantryMenu.ENERGY -> energy.getAmountAsInt();
                case GantryMenu.PROGRESS -> progress;
                case GantryMenu.STATUS -> status.ordinal();
                case GantryMenu.ARMS -> (hasArm(true) ? 1 : 0) | (hasArm(false) ? 2 : 0);
                default -> 0;
            };
        }

        @Override
        public void set(int id, int value) {}

        @Override
        public int getCount() {
            return GantryMenu.DATA_COUNT;
        }
    };

    public GantryPadBlockEntity(BlockPos pos, BlockState state) {
        super(Gantry.PAD_ENTITY.get(), pos, state);
    }

    /** The pad at this block, or the one that the arm at this block belongs to. */
    public static @Nullable GantryPadBlockEntity servedAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockPos pad = state.is(Gantry.ARM.get()) ? GantryArmBlock.padOf(level, pos, state) : pos;
        return pad != null && level.getBlockEntity(pad) instanceof GantryPadBlockEntity found ? found : null;
    }

    public boolean hasArm(boolean left) {
        if (level == null) return false;
        BlockState arm = level.getBlockState(GantryPadBlock.armPos(worldPosition, getBlockState(), left));
        return arm.is(Gantry.ARM.get()) && arm.getValue(GantryArmBlock.PART) == 0;
    }

    private boolean hasArms() {
        return hasArm(true) && hasArm(false);
    }

    public ItemStack suit() {
        return ItemUtil.getStack(items, SUIT);
    }

    public Status status() {
        return status;
    }

    public int progress() {
        return progress;
    }

    /** Client. */
    public View view() {
        return view;
    }

    // ---- every tick

    void serverTick(ServerLevel level) {
        dropCopy(level);
        dropLink(level);
        items.tidy();
        occupant = findOccupant(level);
        Player standing = standing(level);
        ItemStack suit = suit();
        status = work(suit, standing);
        working = status == Status.WELDING;
        if (standing instanceof ServerPlayer player && occupant == null) chargeWorn(player);
        welcome(standing);
        buffer.newTick();

        int light = occupant != null || working ? 2 : energy.getAmountAsInt() > 0 ? 1 : 0;
        if (getBlockState().getValue(GantryPadBlock.LIGHT) != light) {
            level.setBlock(worldPosition, getBlockState().setValue(GantryPadBlock.LIGHT, light), Block.UPDATE_CLIENTS);
        }
        if (level.getGameTime() % 20 == 0) turnArms(level);
        publish(level);
    }

    void clientTick() {
        clientTicker.accept(this);
    }

    private Status work(ItemStack suit, @Nullable Player standing) {
        if (occupant != null) return Status.BUSY;
        if (suit.isEmpty()) return Status.NO_SUIT;
        if (!hasArms()) return Status.NO_ARMS;
        SuitData data = Gantry.data(suit);
        if (!data.finished()) {
            SuitSection section = SuitSection.of(data.kind()).get(data.sections());
            for (Supply supply : Supply.of(data.kind())) {
                if (items.stored(supply) < section.needs(supply)) return Status.MISSING;
            }
            if (standing != null) return Status.OCCUPIED; // nobody wants to be welded
            int power = SuitSection.power(data.kind());
            if (energy.getAmountAsInt() < power) return Status.NO_POWER;
            buffer.use(power);
            if (++progress >= SuitSection.ticks(data.kind())) finish(section, suit, data);
            setChanged();
            return Status.WELDING;
        }
        int charge = Math.min(ModConfig.SYNCED.gantryCharge.get(), Math.min(data.capacity() - data.energy(), energy.getAmountAsInt() - DRESSING)); // keeps the price of dressing
        if (charge > 0) {
            buffer.use(charge);
            suit.set(ModComponents.SUIT, data.withEnergy(data.energy() + charge));
            items.set(SUIT, ItemResource.of(suit), 1);
            return Status.CHARGING;
        }
        return energy.getAmountAsInt() < DRESSING ? Status.LOW : Status.READY;
    }

    /**
     * The chunk of a pad and its owner are saved at different times, so after a crash a Starling can be here and with its owner. Theirs is the real one.
     */
    private void dropCopy(ServerLevel level) {
        SuitData docked = Gantry.data(suit());
        if (docked.kind() != FormType.STARLING || docked.id().isEmpty()) return;
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            ItemStack worn = ModAttachments.wardrobe(player).suit();
            if (worn.isEmpty() || !Gantry.data(worn).id().equals(docked.id())) continue;
            items.set(SUIT, ItemResource.EMPTY, 0);
            return;
        }
    }

    /** Links are removed anywhere. The suit hears of it here, as soon as the player it is marked for is online: then it is free for everybody. */
    private void dropLink(ServerLevel level) {
        SuitData docked = Gantry.data(suit());
        ServerPlayer owner = docked.owner().map(level.getServer().getPlayerList()::getPlayer).orElse(null);
        if (owner != null && !Calling.linked(owner, suit())) mark(Optional.empty());
    }

    private void mark(Optional<UUID> owner) {
        ItemStack suit = suit();
        suit.set(ModComponents.SUIT, Gantry.data(suit).withOwner(owner));
        items.set(SUIT, ItemResource.of(suit), 1);
    }

    /** From the button in the screen. */
    void link(ServerPlayer player) {
        SuitData docked = Gantry.data(suit());
        if (docked.kind() != FormType.STARLING || !docked.finished() || docked.owner().isPresent()) return;
        mark(Optional.of(player.getUUID()));
        Calling.link(player, worldPosition, suit());
    }

    /** The ingredients are only taken now, so a broken pad or a suit taken away early costs none. */
    private void finish(SuitSection section, ItemStack suit, SuitData data) {
        for (Supply supply : Supply.of(section.suit)) {
            int left = section.needs(supply);
            if (left == 0) continue;
            int kept = items.getAmountAsInt(supply.slot) - left; // work() has just counted them
            items.set(supply.slot, kept == 0 ? ItemResource.EMPTY : items.getResource(supply.slot), kept);
        }
        suit.set(ModComponents.SUIT, data.withSections(data.sections() + 1));
        items.set(SUIT, ItemResource.of(suit), 1); // also sets progress to 0
    }

    /** Stepping onto a ready pad is all it takes. Once per visit, or someone who was just undressed would be dressed again at once. */
    private void welcome(@Nullable Player standing) {
        UUID now = standing == null ? null : standing.getUUID();
        if (!Objects.equals(now, visitor)) {
            visitor = now;
            visit = 0;
            told = null;
        }
        if (returned && !suit().isEmpty()) visit = -1; // it does not jump at whoever happens to stand here
        returned = false;
        if (!(standing instanceof ServerPlayer player) || visit < 0) return;
        if (occupant != null || ModAttachments.form(player).worn().isPresent()) {
            visit = -1;
            return;
        }
        if (ModAttachments.form(player).stowed()) {
            visit = -1; // or it would dress them the moment they hang it up
            if (!suit().isEmpty()) Forms.packFirst(player);
            return;
        }
        if (++visit < STEADY) return;
        if (status == Status.READY || status == Status.CHARGING && Gantry.data(suit()).kind() == FormType.STARLING) { // eight times the energy: nobody waits for all of it
            visit = -1;
            Forms.dressAt(player, worldPosition, this);
        } else if (status != told && status != Status.NO_SUIT && status != Status.BUSY) {
            told = status;
            player.sendOverlayMessage(Component.translatable("message.scultech.gantry_pad." + status.name().toLowerCase(Locale.ROOT)));
        }
    }

    /** From the button in the screen: up onto the pad if they are not there yet, then as if they had stepped on it. */
    void suitUp(ServerPlayer player) {
        if (ModAttachments.form(player).worn().isPresent() || ModAttachments.form(player).scene().isPresent()) return;
        if (ModAttachments.form(player).stowed()) {
            Forms.packFirst(player);
            return;
        }
        if (canDress(player) == Answer.READY && player.position().distanceToSqr(anchor()) > 0.25) {
            if (!player.level().noCollision(player, player.getBoundingBox().move(anchor().subtract(player.position())))) {
                Forms.say(player, "no_room");
                return;
            }
            player.stopRiding();
            player.teleportTo(anchor().x, anchor().y, anchor().z);
        }
        Forms.dressAt(player, worldPosition, this);
    }

    /** From the colour picker in the screen; 0 = as it was built. False without a suit on the hooks. */
    boolean paint(SuitPaint.Channel channel, int colour) {
        ItemStack suit = suit();
        if (suit.isEmpty()) return false;
        Gantry.paint(suit, channel, colour);
        items.set(SUIT, ItemResource.of(suit), 1);
        return true;
    }

    /** Client: what was fitted last, and at which game time. */
    public @Nullable SuitModule fitted;
    public long fittedAt;
    private static BiConsumer<GantryPadBlockEntity, SuitModule> onFitted = (pad, module) -> {};

    /** For the client half of the mod: noise and sparks. */
    public static void onFitted(BiConsumer<GantryPadBlockEntity, SuitModule> effect) {
        onFitted = effect;
    }

    /** Everybody near sees and hears it. */
    void fitted(SuitModule module) {
        if (level != null) level.blockEvent(worldPosition, getBlockState().getBlock(), FITTED, module.ordinal());
    }

    private static final int FITTED = 1;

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

    private void chargeWorn(ServerPlayer player) {
        if (level.getGameTime() % 5 != 0 || !ModAttachments.form(player).worn().filter(FormType::isTech).isPresent()) return;
        Vitals vitals = ModAttachments.vitals(player);
        int charge = (int) Math.min(ModConfig.SYNCED.gantryCharge.get() * 5L, Math.min(ModAttachments.form(player).capacity(ModAttachments.form(player).worn().orElseThrow()) - vitals.energy(), energy.getAmountAsInt()));
        if (charge <= 0) return;
        buffer.use(charge);
        ModAttachments.setVitals(player, vitals.withEnergy(vitals.energy() + charge));
    }

    private @Nullable ServerPlayer findOccupant(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            Scene scene = ModAttachments.form(player).scene().orElse(null);
            if (scene != null && scene.machine().isPresent() && scene.machine().get().equals(worldPosition)) return player;
        }
        return null;
    }

    private @Nullable Player standing(ServerLevel level) {
        AABB above = new AABB(worldPosition).deflate(0.1, 0, 0.1).expandTowards(0, 1, 0);
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.isAlive() && player.getBoundingBox().intersects(above)) return player;
        }
        return null;
    }

    /** Columns that were there before the pad look somewhere else. */
    private void turnArms(ServerLevel level) {
        for (boolean left : new boolean[] {true, false}) {
            if (!hasArm(left)) continue;
            Direction facing = getBlockState().getValue(GantryPadBlock.FACING);
            Direction wanted = left ? facing.getClockWise() : facing.getCounterClockWise();
            for (int part = 0; part < 3; part++) {
                BlockPos pos = GantryPadBlock.armPos(worldPosition, getBlockState(), left).above(part);
                BlockState arm = level.getBlockState(pos);
                if (arm.is(Gantry.ARM.get()) && arm.getValue(GantryArmBlock.FACING) != wanted) {
                    level.setBlock(pos, arm.setValue(GantryArmBlock.FACING, wanted), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
    }

    // ---- SuitDock

    @Override
    public Answer canDress(ServerPlayer player) {
        ServerPlayer other = level instanceof ServerLevel serverLevel ? findOccupant(serverLevel) : null;
        if (other != null && other != player) return Answer.BUSY;
        ItemStack suit = suit();
        if (suit.isEmpty()) return Answer.NO_SUIT;
        if (!hasArms()) return Answer.NO_ARMS;
        SuitData data = Gantry.data(suit);
        if (!data.finished()) return Answer.UNFINISHED;
        if (data.owner().isPresent() && !data.owner().get().equals(player.getUUID())) return Answer.NOT_YOURS;
        return energy.getAmountAsInt() < DRESSING && !player.hasInfiniteMaterials() ? Answer.NO_POWER : Answer.READY;
    }

    @Override
    public ItemStack release(ServerPlayer player) {
        ItemStack suit = suit();
        if (!player.hasInfiniteMaterials()) buffer.use(Math.min(DRESSING, energy.getAmountAsInt()));
        items.set(SUIT, ItemResource.EMPTY, 0);
        if (level instanceof ServerLevel serverLevel) publish(serverLevel); // the hooks are empty in the same tick in which the scene starts
        return suit;
    }

    @Override
    public ItemStack docked() {
        if (level instanceof ServerLevel serverLevel) dropCopy(serverLevel);
        return suit();
    }

    @Override
    public ItemStack recall(ServerPlayer player) {
        ServerPlayer other = level instanceof ServerLevel serverLevel ? findOccupant(serverLevel) : null;
        if (other != null && other != player) return ItemStack.EMPTY;
        ItemStack suit = suit();
        items.set(SUIT, ItemResource.EMPTY, 0);
        if (level instanceof ServerLevel serverLevel) publish(serverLevel);
        return suit;
    }

    @Override
    public boolean canTakeBack(ServerPlayer player) {
        ServerPlayer other = level instanceof ServerLevel serverLevel ? findOccupant(serverLevel) : null;
        return docked().isEmpty() && hasArms() && (other == null || other == player);
    }

    @Override
    public boolean dock(ItemStack suit) {
        if (isRemoved() || !Gantry.isSuit(suit) || !suit().isEmpty()) return false;
        suit.set(ModComponents.SUIT, Gantry.data(suit).renewed());
        if (!comeHome(suit)) return false;
        returned = false;
        return true;
    }

    @Override
    public boolean comeHome(ItemStack suit) {
        if (isRemoved() || !Gantry.isSuit(suit) || !suit().isEmpty()) return false;
        items.set(SUIT, ItemResource.of(suit), 1);
        returned = Gantry.data(suit).kind() == FormType.STARLING;
        if (level instanceof ServerLevel serverLevel) publish(serverLevel);
        return true;
    }

    /** By hand. Empty while there is nothing to take or a scene is running. */
    ItemStack undock() {
        if (occupant != null) return ItemStack.EMPTY;
        ItemStack suit = suit();
        items.set(SUIT, ItemResource.EMPTY, 0);
        return suit;
    }

    @Override
    public ItemStack storeArmour(ItemStack armour) {
        EquipmentSlot slot = armourSlot(armour);
        if (slot == null) return armour;
        int wanted = EquipmentSlot.HEAD.getIndex() - slot.getIndex(); // helmet first, as in the inventory
        for (int i = 0; i < 4; i++) {
            int index = ARMOUR + (wanted + i) % 4;
            if (items.getAmountAsInt(index) > 0) continue;
            items.set(index, ItemResource.of(armour), armour.getCount());
            return ItemStack.EMPTY;
        }
        return armour;
    }

    @Override
    public ItemStack takeArmour(ItemStack like) {
        for (int i = ARMOUR; i < SLOTS; i++) {
            ItemStack kept = ItemUtil.getStack(items, i);
            if (!ItemStack.matches(kept, like)) continue;
            items.set(i, ItemResource.EMPTY, 0);
            return kept;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean intact() {
        return !isRemoved() && hasArms();
    }

    @Override
    public Vec3 anchor() {
        return Vec3.atBottomCenterOf(worldPosition).add(0, GantryPadBlock.HEIGHT, 0);
    }

    @Override
    public float yaw() {
        return getBlockState().getValue(GantryPadBlock.FACING).toYRot();
    }

    // ---- saving, clients

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        items.serialize(output.child("items"));
        energy.serialize(output);
        output.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        if (input.getBooleanOr("view", false)) { // the small tag for clients
            view = new View(input.getBooleanOr("suit", false), input.read("kind", FormType.CODEC).orElse(FormType.RIVET), input.getIntOr("sections", 0), input.getIntOr("charge", 0), input.getBooleanOr("working", false),
                    input.getIntOr("progress", 0), input.getLongOr("since", 0L), input.getBooleanOr("left", false), input.getBooleanOr("right", false),
                    new SuitPaint(input.getIntOr("paint", 0), input.getIntOr("paint_secondary", 0), input.getIntOr("paint_glow", 0)),
                    input.read("modules", SuitModule.CODEC.listOf()).orElse(List.of()));
            return;
        }
        items.deserialize(input.childOrEmpty("items"));
        energy.deserialize(input);
        progress = input.getIntOr("progress", 0);
    }

    /** Tells the clients, but only what they cannot work out themselves: a running weld counts on its own. */
    private void publish(ServerLevel level) {
        SuitData data = Gantry.data(suit());
        View now = new View(!suit().isEmpty(), data.kind(), data.sections(), (int) (data.energy() * 16L / data.capacity()), working, progress, level.getGameTime(),
                hasArm(true), hasArm(false), Gantry.colours(suit()), data.modules());
        boolean counting = now.working && view.working && view.weldFrame(now.since, 0F) == now.progress;
        View comparable = counting ? now.timed(view.progress, view.since) : now.timed(now.progress, now.working ? now.since : view.since);
        if (comparable.equals(view)) return;
        view = comparable;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("view", true);
        tag.putBoolean("suit", view.suit);
        tag.store("kind", FormType.CODEC, view.kind);
        tag.putInt("sections", view.sections);
        tag.putInt("charge", view.charge);
        tag.putBoolean("working", view.working);
        tag.putInt("progress", view.progress);
        tag.putLong("since", view.since);
        tag.putBoolean("left", view.leftArm);
        tag.putBoolean("right", view.rightArm);
        tag.putInt("paint", view.colours.primary());
        tag.putInt("paint_secondary", view.colours.secondary());
        tag.putInt("paint_glow", view.colours.glow());
        tag.store("modules", SuitModule.CODEC.listOf(), view.modules);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Server, when the block is really gone. The suit of a running scene is with the player and stays there. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!(level instanceof ServerLevel serverLevel)) return;
        ServerPlayer player = findOccupant(serverLevel);
        if (player != null) Forms.interrupt(player);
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
        return new GantryMenu(containerId, inventory, items, data, this);
    }
}
