package dev.scultech.fusion;

import dev.scultech.ModConfig;
import dev.scultech.cradle.Cradle;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.Growth;
import dev.scultech.form.Implanting;
import dev.scultech.form.Strain;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.form.SymbioteData;
import dev.scultech.form.Upgrade;
import dev.scultech.fusion.Balance.Band;
import dev.scultech.fusion.ChamberShape.Cell;
import dev.scultech.fusion.ChamberShape.Look;
import dev.scultech.fusion.ChamberShape.Part;
import dev.scultech.gantry.Gantry;
import dev.scultech.machine.Components;
import dev.scultech.machine.FluidStore;
import dev.scultech.machine.SlotItems;
import dev.scultech.registry.ModComponents;
import dev.scultech.silt.ImplantStation;
import dev.scultech.silt.Silt;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.RangedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * The middle of the fusion chamber. It holds everything, watches over the other 25 blocks, makes the suit, and is its dock afterwards.
 * While it fuses only the progress is counted: items, FE and ichor stay where they are until the last tick, in which all of it changes places at once.
 */
public final class HeartBlockEntity extends ImplantStation {
    /** What a SculTech suit is made of, each with a slot of its own that takes no more than is needed. */
    public enum Ingredient {
        HOWLER(1), BROOD(1), GRAPPLER(1), IMPLANT(1), CORE(1), PLATE(8);

        public final int count;

        Ingredient(int count) {
            this.count = count;
        }

        /** Of which symbiote, or null. */
        public @Nullable Strain strain() {
            return switch (this) {
                case HOWLER -> Strain.HOWLER;
                case BROOD -> Strain.BROOD;
                case GRAPPLER -> Strain.GRAPPLER;
                default -> null;
            };
        }

        public Item item() {
            return switch (this) {
                case IMPLANT -> Silt.IMPLANT.get();
                case CORE -> Chamber.SEAM_CORE.get();
                case PLATE -> Components.CINDERSTEEL_PLATE.get();
                default -> Cradle.SYMBIOTE.get();
            };
        }

        /** A symbiote has to be fully grown: one of its last upgrades learned. */
        public boolean takes(ItemStack stack) {
            if (!stack.is(item())) return false;
            SymbioteData data = stack.get(ModComponents.SYMBIOTE);
            return strain() == null || data != null && data.genome().strain() == strain() && data.genome().growth().learned().stream().anyMatch(Upgrade::last);
        }

        /** One that the chamber takes, as many as it needs. */
        public ItemStack example() {
            ItemStack stack = new ItemStack(item(), count);
            if (strain() == null) return stack;
            Upgrade last = Upgrade.of(strain()).stream().filter(Upgrade::last).findFirst().orElseThrow();
            stack.set(ModComponents.SYMBIOTE, new SymbioteData(new Genome(strain(), 1, Genome.DEFAULT_COLOUR).withGrowth(Growth.NONE.withLearned(last)), strain().form().capacity));
            return stack;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The slot after those of the ingredients. */
    public static final int SUIT = Ingredient.values().length, SLOTS = SUIT + 1;
    public static final int CAPACITY = 32_000_000;
    /** Ticks from the last of the progress to the suit, and the one in which both halves meet. */
    public static final int FINALE = 80, MEET = 56;
    /** Steps in which clients hear of the progress. */
    public static final int STEPS = 400;

    /**
     * What clients know.
     *
     * @param fuses    something is between the sides, also while it pauses
     * @param runs     and it goes on right now
     * @param progress 0..STEPS
     * @param finale   game time at which the finale began, or 0
     * @param suit     a finished one stands in it
     * @param colours  of the suit one sees
     */
    public record View(boolean whole, boolean outline, boolean fuses, boolean runs, int progress, Band band, int tech, int sculk, long finale, boolean suit, SuitPaint colours, int host) {
        static final View NONE = new View(false, true, false, false, 0, Band.CLOSE, 0, 0, 0, false, SuitPaint.NONE, -1);
    }

    private static Consumer<HeartBlockEntity> clientTicker = heart -> {};
    private static BiConsumer<HeartBlockEntity, SuitModule> onFitted = (heart, module) -> {};

    /** For the client half of the mod: sounds and sparks. */
    public static void onClient(Consumer<HeartBlockEntity> ticker, BiConsumer<HeartBlockEntity, SuitModule> fitted) {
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
            return index == SUIT ? resource.is(Silt.SCULTECH.get()) : Ingredient.values()[index].takes(resource.toStack());
        }

        @Override
        protected int getCapacity(int index, ItemResource resource) {
            return index == SUIT ? 1 : Ingredient.values()[index].count;
        }

        public boolean complete() {
            for (Ingredient each : Ingredient.values()) if (getAmountAsInt(each.ordinal()) < each.count) return false;
            return true;
        }
    }

    public final Items items = new Items() {
        /** While it works or somebody is in it nothing goes in, and nothing comes out: neither by hand nor by pipe. */
        @Override
        public boolean isValid(int index, ItemResource resource) {
            return super.isValid(index, resource) && !busy();
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return busy() ? 0 : super.extract(index, resource, amount, transaction);
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previous) {
            setChanged();
        }
    };

    /** For hoppers and pipes: ingredients in, nothing out. */
    public final ResourceHandler<ItemResource> supply = new RangedResourceHandler<>(items, 0, SUIT) {
        @Override
        public int extract(ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    };

    public final FluidStore ichor = new FluidStore(this, true, false, () -> ModConfig.SYNCED.fusionIchor.get(), this::setChanged);

    private boolean whole, outline = true;
    /** Just made, and nobody wore it yet: going in costs nothing. */
    private boolean fresh;
    private boolean fuses;
    private double progress, stability = 1;
    private int seed, time;
    private final int[] valves = new int[2];
    /** Ticks of the finale. Not saved: it starts again. */
    private int finale;
    private boolean runs;
    private @Nullable UUID inside;
    private View view = View.NONE;

    public HeartBlockEntity(BlockPos pos, BlockState state) {
        super(Chamber.HEART_ENTITY.get(), pos, state, SUIT, CAPACITY, () -> ModConfig.SYNCED.fusionInput.get());
    }

    @Override
    public FormType kind() {
        return FormType.SCULTECH;
    }

    @Override
    public String key() {
        return "chamber";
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

    /** The side that is open to the front: where the suit looks. */
    public Direction facing() {
        return getBlockState().getValue(HeartBlock.FACING);
    }

    public boolean whole() {
        return level != null && level.isClientSide() ? view.whole : whole;
    }

    private boolean busy() {
        return fuses || occupant() != null;
    }

    // ---- every tick

    void serverTick(ServerLevel level) {
        if (fuses || level.getGameTime() % 5 == 0) look(level);
        dropCopy(level);
        runs = false;
        if (fuses) fuse(level);
        else if (occupant() == null) charge(level, ModConfig.SYNCED.fusionCharge.get(), ModConfig.SYNCED.fusionRange.get(), Vec3.atCenterOf(worldPosition));
        buffer.newTick();
        step(level);
        publish(level);
    }

    void clientTick() {
        clientTicker.accept(this);
    }

    /** Are all blocks there? Each of them then looks like the half it belongs to. */
    public void look(ServerLevel level) {
        if (!ChamberShape.loaded(level, worldPosition, facing())) return; // nobody knows
        boolean now = ChamberShape.missing(level, worldPosition, facing()).isEmpty();
        if (now == whole) return;
        whole = now;
        dress(level, now);
        setChanged();
    }

    private void dress(ServerLevel level, boolean chamber) {
        for (Cell cell : ChamberShape.CELLS) {
            BlockPos at = cell.at(worldPosition, facing());
            if (!level.isLoaded(at)) continue;
            BlockState state = level.getBlockState(at);
            if (!(state.getBlock() instanceof PartBlock)) continue;
            BlockState then = state.setValue(PartBlock.LOOK, chamber ? cell.look() : Look.LOOSE);
            level.setBlock(at, chamber ? then.setValue(PartBlock.FACING, facing()) : then, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (cell.part() != Part.CASING) level.invalidateCapabilities(at);
        }
        if (level.getBlockState(worldPosition).is(getBlockState().getBlock())) level.setBlock(worldPosition, getBlockState().setValue(HeartBlock.LIT, chamber), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.playSound(null, worldPosition, chamber ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.7F, 0.7F);
    }

    /** Whoever walks into it while a suit stands there. Who was in it before has to step out first. */
    private void step(ServerLevel level) {
        BlockPos floor = worldPosition.above();
        ServerPlayer player = level.players().stream().filter(each -> each.isAlive() && !each.isSpectator() && each.blockPosition().equals(floor)).findFirst().orElse(null);
        if (player == null) inside = null;
        else if (!player.getUUID().equals(inside)) {
            inside = player.getUUID();
            if (holdsImplant() && !busy()) Implanting.lieDown(player, worldPosition, this);
        }
    }

    // ---- fusing

    public boolean fuses() {
        return fuses;
    }

    /** All that it takes is in it. */
    public boolean ready() {
        return whole && !holdsImplant() && !busy() && items.complete() && paid();
    }

    private boolean paid() {
        return energy.getAmountAsInt() >= ModConfig.SYNCED.fusionPower.get() && ichor.amount() >= ModConfig.SYNCED.fusionIchor.get();
    }

    /** From the button. Both valves are shut at first, so nothing happens before somebody is ready. */
    public boolean start() {
        if (!ready() || !(level instanceof ServerLevel server)) return false;
        fuses = true;
        progress = 0;
        stability = 1;
        time = finale = 0;
        seed = server.getRandom().nextInt(10_000);
        valves[0] = valves[1] = 0;
        server.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1F, 0.6F);
        setChanged();
        return true;
    }

    /** @param sculk which one; @param open 0..100 */
    public void valve(boolean sculk, int open) {
        if (fuses) valves[sculk ? 1 : 0] = Math.clamp(open, 0, Balance.OPEN);
    }

    int valve(boolean sculk) {
        return valves[sculk ? 1 : 0];
    }

    float pressure(boolean sculk) {
        return fuses ? Balance.pressure(seed, sculk, time) : 0F;
    }

    private float flow(boolean sculk) {
        return Balance.flow(valve(sculk), pressure(sculk));
    }

    public double progress() {
        return progress;
    }

    public double stability() {
        return stability;
    }

    /** Somebody has its screen open. */
    private List<ServerPlayer> watchers(ServerLevel level) {
        return level.players().stream().filter(player -> player.containerMenu instanceof HeartMenu menu && menu.station() == this).toList();
    }

    private void fuse(ServerLevel level) {
        if (!whole) {
            finale = 0;
            return;
        }
        if (progress >= 1) {
            runs = true;
            if (++finale >= FINALE) finish(level);
            return;
        }
        List<ServerPlayer> watchers = watchers(level);
        if (watchers.isEmpty()) return;
        runs = true;
        time++;
        float tech = flow(false), sculk = flow(true);
        progress = Math.min(1, progress + Balance.progress(tech, sculk));
        stability = Math.min(1, stability + Balance.stability(Balance.band(tech, sculk)));
        setChanged();
        if (stability > 0) return;
        // Half of what went through so far is gone. The items never were in danger.
        double lost = progress * ModConfig.SYNCED.fusionLost.get() / 100.0;
        buffer.use((int) Math.min(energy.getAmountAsInt(), lost * ModConfig.SYNCED.fusionPower.get()));
        ichor.use((int) Math.min(ichor.amount(), lost * ModConfig.SYNCED.fusionIchor.get()));
        stop();
        for (ServerPlayer player : watchers) Forms.say(player, "chamber.failed");
        level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1F, 0.5F);
    }

    private void stop() {
        fuses = false;
        progress = 0;
        stability = 1;
        finale = 0;
        setChanged();
    }

    private void finish(ServerLevel level) {
        boolean complete = items.complete() && paid() && !holdsImplant(); // the prices may have changed meanwhile
        ItemStack silt = items.getResource(Ingredient.IMPLANT.ordinal()).toStack();
        stop();
        if (!complete) return;
        buffer.use(ModConfig.SYNCED.fusionPower.get());
        ichor.use(ModConfig.SYNCED.fusionIchor.get());
        for (Ingredient each : Ingredient.values()) items.set(each.ordinal(), ItemResource.EMPTY, 0); // a slot never holds more than one needs
        SuitData old = Gantry.data(silt);
        ItemStack suit = new ItemStack(Silt.SCULTECH.get());
        suit.set(ModComponents.SUIT, SuitData.whole(FormType.SCULTECH).withEnergy(old.energy()));
        implant(suit);
        fresh = true;
        BlockPos front = worldPosition.relative(facing()).above();
        Stream.concat(old.modules().stream(), old.returns().stream())
                .forEach(module -> Containers.dropItemStack(level, front.getX() + 0.5, front.getY() + 0.5, front.getZ() + 0.5, new ItemStack(Gantry.MODULES.get(module).get())));
        for (ServerPlayer player : watchers(level)) Forms.say(player, "chamber.made");
        save();
    }

    // ---- ImplantTable

    /** It makes no suit inside of people. */
    @Override
    public boolean stocked() {
        return false;
    }

    /** FE for going in. */
    public int price() {
        return fresh ? 0 : ModConfig.SYNCED.fusionAgainCost.get();
    }

    @Override
    public boolean powered(ServerPlayer player) {
        return player.hasInfiniteMaterials() || energy.getAmountAsInt() >= price();
    }

    @Override
    public boolean taken(ServerPlayer player) {
        return fuses || super.taken(player);
    }

    @Override
    public ItemStack assemble(ServerPlayer player) {
        if (!holdsImplant() || !powered(player)) return ItemStack.EMPTY;
        ItemStack suit = implant();
        if (!player.hasInfiniteMaterials()) buffer.use(price());
        fresh = false;
        implant(ItemStack.EMPTY);
        return suit;
    }

    @Override
    public boolean receive(ItemStack implant) {
        if (!super.receive(implant)) return false;
        fresh = false;
        return true;
    }

    @Override
    public boolean intact() {
        return !isRemoved() && whole;
    }

    @Override
    public Vec3 anchor() {
        return Vec3.atBottomCenterOf(worldPosition.above());
    }

    @Override
    public float yaw() {
        return facing().toYRot();
    }

    // ---- saving, clients

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        items.serialize(output.child("items"));
        energy.serialize(output);
        ichor.serialize(output.child("ichor"));
        output.putBoolean("whole", whole);
        output.putBoolean("outline", outline);
        output.putBoolean("fresh", fresh);
        output.putBoolean("fuses", fuses);
        output.putDouble("progress", progress);
        output.putDouble("stability", stability);
        output.putInt("seed", seed);
        output.putInt("time", time);
        output.putInt("tech", valves[0]);
        output.putInt("sculk", valves[1]);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        if (input.getBooleanOr("view", false)) { // the small tag for clients
            view = new View(input.getBooleanOr("whole", false), input.getBooleanOr("outline", true), input.getBooleanOr("fuses", false), input.getBooleanOr("runs", false), input.getIntOr("progress", 0),
                    Band.values()[Math.floorMod(input.getIntOr("band", 0), Band.values().length)], input.getIntOr("tech", 0), input.getIntOr("sculk", 0), input.getLongOr("finale", 0), input.getBooleanOr("suit", false),
                    paint(input, "paint"), input.getIntOr("host", -1));
            return;
        }
        items.deserialize(input.childOrEmpty("items"));
        energy.deserialize(input);
        ichor.deserialize(input.childOrEmpty("ichor"));
        whole = input.getBooleanOr("whole", false);
        outline = input.getBooleanOr("outline", true);
        fresh = input.getBooleanOr("fresh", false);
        fuses = input.getBooleanOr("fuses", false);
        progress = Math.clamp(input.getDoubleOr("progress", 0), 0.0, 1.0);
        stability = Math.clamp(input.getDoubleOr("stability", 1), 0.0, 1.0);
        seed = input.getIntOr("seed", 0);
        time = input.getIntOr("time", 0);
        valves[0] = Math.clamp(input.getIntOr("tech", 0), 0, Balance.OPEN);
        valves[1] = Math.clamp(input.getIntOr("sculk", 0), 0, Balance.OPEN);
    }

    public boolean outline() {
        return outline;
    }

    void outline(boolean shown) {
        outline = shown;
        setChanged();
    }

    /** The flows only in tenths, or there would be a packet every tick. */
    @Override
    protected void publish(ServerLevel level) {
        float tech = flow(false), sculk = flow(true);
        long began = finale == 0 ? 0 : view.finale != 0 ? view.finale : level.getGameTime();
        View now = new View(whole, outline, fuses, runs, (int) (progress * STEPS), fuses ? Balance.band(tech, sculk) : Band.CLOSE, (int) (tech * 10), (int) (sculk * 10), began, holdsImplant(), Gantry.colours(seen(level)), lastHost);
        if (now.equals(view)) return;
        view = now;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("view", true);
        tag.putBoolean("whole", view.whole);
        tag.putBoolean("outline", view.outline);
        tag.putBoolean("fuses", view.fuses);
        tag.putBoolean("runs", view.runs);
        tag.putInt("progress", view.progress);
        tag.putInt("band", view.band.ordinal());
        tag.putInt("tech", view.tech);
        tag.putInt("sculk", view.sculk);
        tag.putLong("finale", view.finale);
        tag.putBoolean("suit", view.suit);
        paint(tag, "paint", view.colours);
        tag.putInt("host", view.host);
        return tag;
    }

    // The item keeps the FE that no fusion has used yet, together with copy_components in the loot table.

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        energy.set(Math.clamp(components.getOrDefault(Silt.STORED.get(), 0), 0, CAPACITY));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        int left = (int) Math.max(0, energy.getAmountAsInt() - progress * ModConfig.SYNCED.fusionPower.get());
        if (left > 0) components.set(Silt.STORED.get(), left);
    }

    @Override
    @Deprecated
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("energy");
    }

    /** Server, when the block is really gone. What was in it falls out, and the casings are casings again. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!(level instanceof ServerLevel server)) return;
        if (occupant() instanceof ServerPlayer player) Forms.interrupt(player);
        Containers.dropContents(level, pos, items.copyToList());
        for (int i = 0; i < SLOTS; i++) items.set(i, ItemResource.EMPTY, 0);
        if (whole) dress(server, false);
        whole = false;
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        giveBack(player);
        return new HeartMenu(containerId, inventory, items, this);
    }
}
