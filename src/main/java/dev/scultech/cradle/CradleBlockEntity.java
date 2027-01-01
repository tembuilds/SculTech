package dev.scultech.cradle;

import dev.scultech.ModConfig;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.Strain;
import dev.scultech.form.SymbioteData;
import dev.scultech.form.SymbioteVessel;
import dev.scultech.logistics.Ichor;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.research.Researcher;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/** The basin of an incubation cradle: ichor, whatever lives in the glass, and the DNA sample that says what it may become. */
public class CradleBlockEntity extends BlockEntity implements MenuProvider, SymbioteVessel {
    public static final int CAPACITY = 8_000;
    /** How far a fed culture grows per tick: all four stages take 30 seconds. */
    public static final int GROWS = 5;
    /** What a symbiote brings into its first host. */
    public static final int FIRST_BOND_ICHOR = 1_000;
    /** mB for the reserve of a symbiote at one press of the button. */
    public static final int FEED = 1_000;
    public static final int POUR_POINTS = 10;
    public static final int POUR_TICKS = 5;


    /** How the culture moves. Only used on the client. */
    public final CultureMood mood = new CultureMood();

    /** The ichor for pipes, nodes and other mods: the same number as {@link #ichor()}. */
    public final ResourceHandler<FluidResource> tank = new Tank();

    private int ichor;
    /** At most one of these two is there. */
    private @Nullable Culture culture;
    private @Nullable SymbioteData symbiote;

    /** The strand of the sample that lay there last, so that only a new one wakes something. */
    private @Nullable Strain lastStrand;
    /** One place for a DNA sample. */
    final SimpleContainer sample = new SimpleContainer(1) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            Strain now = strand();
            if (now != null && now != lastStrand && culture != null) woken();
            lastStrand = now;
            changed();
        }
    };

    private @Nullable UUID pourer;
    private long pourUntil;
    private long nextPour;

    private boolean dirty;

    public CradleBlockEntity(BlockPos pos, BlockState state) {
        super(Cradle.CRADLE_ENTITY.get(), pos, state);
    }

    // ---- what is in it

    public int ichor() {
        return ichor;
    }

    public @Nullable Culture culture() {
        return culture;
    }

    public @Nullable SymbioteData symbiote() {
        return symbiote;
    }

    public boolean empty() {
        return culture == null && symbiote == null;
    }

    /** 0..1. A fresh spore is already a little more than nothing. */
    public float growth() {
        if (symbiote != null) return 1F;
        return culture == null ? 0F : Math.max(0.02F, (float) culture.growth() / Culture.GROWN);
    }

    public int colour() {
        if (symbiote != null) return symbiote.genome().colour();
        return culture == null ? Genome.DEFAULT_COLOUR : culture.colour();
    }

    public static boolean isSample(ItemStack stack) {
        return stack.is(Researcher.DNA_SAMPLE) && stack.has(Researcher.STRAND);
    }

    /** The strand of the sample in here. */
    public @Nullable Strain strand() {
        return sample.getItem(0).get(Researcher.STRAND);
    }

    /** Only while the sample is in, apart from cultures older than the samples. */
    public boolean awake(Strain strain) {
        return culture != null && (culture.awake().contains(strain) || strand() == strain);
    }

    /** Can it become this strain now: grown and awake, or already decided? */
    public boolean offers(Strain strain) {
        if (symbiote != null) return symbiote.genome().strain() == strain;
        return culture != null && culture.grown() && awake(strain);
    }

    /** The culture becomes this now, so the sample that made it so is used up. */
    private void decide(Strain strain) {
        if (culture != null && !culture.awake().contains(strain) && strand() == strain) sample.setItem(0, ItemStack.EMPTY);
        set(null, null);
    }

    private void woken() {
        event(CultureMood.WAKE);
        play(SoundEvents.SCULK_CATALYST_BLOOM, 1.5F, 0.7F);
        play(SoundEvents.WARDEN_TENDRIL_CLICKS, 1F, 0.8F);
        particles(ParticleTypes.SCULK_SOUL, 6);
    }

    private SymbioteData as(Strain strain) {
        return symbiote != null ? symbiote : new SymbioteData(new Genome(strain, 1, colour()), FIRST_BOND_ICHOR);
    }

    private void set(@Nullable Culture newCulture, @Nullable SymbioteData newSymbiote) {
        culture = newCulture;
        symbiote = newSymbiote;
        changed();
        if (level != null && getBlockState().getValue(CradleBlock.LIT) == empty()) {
            BlockState state = getBlockState().setValue(CradleBlock.LIT, !empty());
            level.setBlock(worldPosition, state, Block.UPDATE_CLIENTS);
            if (level.getBlockState(worldPosition.above()).is(state.getBlock())) {
                level.setBlock(worldPosition.above(), state.setValue(CradleBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
            }
        }
    }

    private void changed() {
        dirty = true;
        setChanged();
    }

    /** Adds ichor and returns what did not fit. */
    public int fill(int amount) {
        int fits = Math.clamp(CAPACITY - ichor, 0, amount);
        if (fits > 0) {
            ichor += fits;
            changed();
        }
        return amount - fits;
    }

    /** One tank that takes nothing but ichor. A transaction that is rolled back leaves no trace: only a commit saves and syncs. */
    private final class Tank extends SnapshotJournal<Integer> implements ResourceHandler<FluidResource> {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            Objects.checkIndex(index, 1);
            return ichor == 0 ? FluidResource.EMPTY : Ichor.resource();
        }

        @Override
        public long getAmountAsLong(int index) {
            Objects.checkIndex(index, 1);
            return ichor;
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            Objects.checkIndex(index, 1);
            return resource.isEmpty() || isValid(index, resource) ? CAPACITY : 0;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            Objects.checkIndex(index, 1);
            return resource.equals(Ichor.resource());
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return isValid(index, resource) ? move(Math.min(amount, CAPACITY - ichor), 1, transaction) : 0;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return isValid(index, resource) ? move(Math.min(amount, ichor), -1, transaction) : 0;
        }

        /** Somebody may still hold the tank of a broken cradle: what went in there would be lost. */
        private int move(int amount, int sign, TransactionContext transaction) {
            if (amount <= 0 || isRemoved()) return 0;
            updateSnapshots(transaction);
            ichor += sign * amount;
            return amount;
        }

        @Override
        protected Integer createSnapshot() {
            return ichor;
        }

        @Override
        protected void revertToSnapshot(Integer before) {
            ichor = before;
        }

        @Override
        protected void onRootCommit(Integer before) {
            if (ichor != before) changed();
        }
    }

    /** The glass has no block entity of its own, so whoever remembers its connection must be told from here. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) level.invalidateCapabilities(worldPosition.above());
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        if (level != null) level.invalidateCapabilities(worldPosition.above());
    }

    /** Whole experience points that still fit. */
    public int roomForPoints() {
        return (CAPACITY - ichor) / Cradle.MB_PER_XP;
    }

    /** Puts a spore or symbiote in. False, and nothing taken, if it is not one or something lives here already. */
    public boolean insert(ItemStack stack) {
        if (!accepts(stack)) return false;
        if (stack.is(Cradle.SYMBIOTE)) set(null, stack.get(ModComponents.SYMBIOTE));
        else set(stack.getOrDefault(Cradle.CULTURE, Culture.FRESH), null);
        stack.shrink(1);
        play(SoundEvents.SLIME_SQUISH, 0.7F, 0.6F);
        play(SoundEvents.BOTTLE_EMPTY, 0.8F, 0.7F);
        return true;
    }

    public boolean accepts(ItemStack stack) {
        return !isRemoved() && empty() && (stack.is(Cradle.SYMBIOTE_SPORE) || stack.is(Cradle.SYMBIOTE) && stack.has(ModComponents.SYMBIOTE));
    }

    /** The contents as an item, so breaking the cradle loses nothing. */
    public ItemStack contents() {
        if (symbiote != null) return symbioteItem(symbiote);
        if (culture == null) return ItemStack.EMPTY;
        ItemStack spore = new ItemStack(Cradle.SYMBIOTE_SPORE.get());
        if (!culture.equals(Culture.FRESH)) spore.set(Cradle.CULTURE, culture);
        return spore;
    }

    private static ItemStack symbioteItem(SymbioteData data) {
        ItemStack item = new ItemStack(Cradle.SYMBIOTE.get());
        item.set(ModComponents.SYMBIOTE, data);
        return item;
    }

    // ---- by hand

    /** Same answer on both sides, from synced data. */
    boolean wants(ItemStack stack) {
        return accepts(stack) || acceptsSample(stack) || !empty() && stack.is(Tags.Items.DYES);
    }

    private boolean acceptsSample(ItemStack stack) {
        return sample.isEmpty() && isSample(stack);
    }

    /** False, and nothing taken, if it is no sample or one is in here already. */
    public boolean insertSample(ItemStack stack) {
        if (!acceptsSample(stack)) return false;
        sample.setItem(0, stack.split(1));
        play(SoundEvents.BOTTLE_EMPTY, 0.8F, 1.1F);
        return true;
    }

    void useItem(ServerPlayer player, ItemStack stack) {
        if (accepts(stack)) {
            insert(player.hasInfiniteMaterials() ? stack.copy() : stack);
            return;
        }
        if (insertSample(player.hasInfiniteMaterials() ? stack.copy() : stack)) return;
        DyeColor dye = DyeColor.getColor(stack);
        if (dye == null || !dye(Culture.glow(dye))) return;
        stack.consume(1, player);
    }

    /** False if it glows in that colour already. */
    public boolean dye(int colour) {
        if (empty() || colour == colour()) return false;
        if (symbiote != null) {
            set(null, new SymbioteData(symbiote.genome().withColour(colour), symbiote.ichor()));
        } else if (culture != null) {
            set(culture.dyed(colour), null);
        }
        play(SoundEvents.DYE_USE, 1F, 0.8F);
        event(CultureMood.STAGE);
        return true;
    }

    /**
     * Sneak-use with an empty hand. The client repeats a held use key every 4 ticks, so that only says "still holding":
     * the pouring itself happens in the tick, every 5.
     */
    void pour(ServerPlayer player) {
        long now = player.level().getGameTime();
        boolean fresh = !player.getUUID().equals(pourer) || now > pourUntil;
        pourer = player.getUUID();
        pourUntil = now + 6;
        if (fresh && nextPour <= now) pourOnce(player, now);
    }

    private void pourOnce(ServerPlayer player, long now) {
        nextPour = now + POUR_TICKS;
        int points = Math.min(POUR_POINTS, roomForPoints());
        if (points <= 0) {
            stopPouring(player, "message.scultech.cradle.full");
            return;
        }
        if (!player.hasInfiniteMaterials()) {
            points = Math.min(points, pointsOf(player));
            if (points <= 0) {
                stopPouring(player, "message.scultech.cradle.no_experience");
                return;
            }
            player.giveExperiencePoints(-points);
        }
        fill(points * Cradle.MB_PER_XP);
        Vec3 hand = player.position().add(0, 1.0, 0).add(player.getLookAngle().scale(0.4));
        stream(hand, 4);
        play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.35F, 0.5F + 0.4F * ichor / CAPACITY);
        play(SoundEvents.SLIME_SQUISH_SMALL, 0.4F, 0.8F);
    }

    private void stopPouring(ServerPlayer player, String message) {
        pourer = null;
        nextPour = pourUntil + 10; // says it once, not every 5 ticks
        player.sendOverlayMessage(Component.translatable(message));
    }

    /** Player.totalExperience does not go down when levels are spent, so count from the levels. */
    public static int pointsOf(Player player) {
        int points = (int) (player.experienceProgress * player.getXpNeededForNextLevel() + 0.01F);
        for (int l = 0; l < player.experienceLevel; l++) points += l >= 30 ? 112 + (l - 30) * 9 : l >= 15 ? 37 + (l - 15) * 5 : 7 + l * 2;
        return points;
    }

    // ---- from the screen

    /** From the tank into the reserve of the symbiote that lives in this player. */
    boolean feed(ServerPlayer player) {
        int amount = Math.min(FEED, ichor);
        if (amount <= 0 || ModAttachments.form(player).genome().isEmpty() || !Forms.nourish(player, amount)) return false;
        ichor -= amount;
        changed();
        play(SoundEvents.HONEY_DRINK.value(), 0.8F, 0.7F);
        return true;
    }

    /** It jumps at the player, or flees to the far glass. Then nothing is lost, not even the sample. */
    public boolean bond(ServerPlayer player, Strain strain) {
        if (!offers(strain)) return false;
        SymbioteData data = as(strain);
        if (!Forms.bond(player, data.genome(), data.ichor(), worldPosition)) {
            event(CultureMood.REFUSE);
            return false;
        }
        decide(strain);
        return true;
    }

    /** Turns it into an item, in the player's hands or at their feet. */
    public boolean take(ServerPlayer player, Strain strain) {
        if (!offers(strain)) return false;
        ItemStack item = symbioteItem(as(strain));
        decide(strain);
        player.getInventory().placeItemBackInInventory(item, Prediction.SERVER_ONLY);
        play(SoundEvents.BOTTLE_FILL, 1F, 0.6F);
        play(SoundEvents.SLIME_SQUISH, 0.7F, 0.8F);
        return true;
    }

    // ---- SymbioteVessel: letting go

    @Override
    public boolean canReceive(ServerPlayer player) {
        return !isRemoved() && empty();
    }

    /** It comes back starved: 20% of what it can hold, whatever it had. */
    @Override
    public boolean receive(SymbioteData data) {
        if (isRemoved() || !empty()) return false;
        set(null, data);
        event(CultureMood.FLINCH); // curls up, then unfolds and looks back
        play(SoundEvents.SLIME_SQUISH, 1F, 0.5F);
        return true;
    }

    /** mB that went into it so far. Growth itself has fixed units, so changing the price does not change what is already growing. */
    private static int eaten(Culture culture) {
        return (int) ((long) culture.growth() * ModConfig.SYNCED.growthIchor.getAsInt() / Culture.GROWN);
    }

    // ---- every tick

    void serverTick(ServerLevel level) {
        long now = level.getGameTime();
        Culture fed = culture == null || culture.grown() ? null : culture.fed(GROWS);
        int bite = fed == null ? 0 : eaten(fed) - eaten(culture);
        if (fed != null && bite <= ichor) {
            int stage = culture.stage();
            ichor -= bite;
            culture = fed;
            setChanged();
            if (culture.stage() != stage) {
                event(CultureMood.STAGE);
                play(SoundEvents.SCULK_BLOCK_SPREAD, 1F, 0.6F + 0.1F * culture.stage());
                play(SoundEvents.WARDEN_HEARTBEAT, 0.8F, 1.5F - 0.15F * culture.stage());
                particles(ParticleTypes.SCULK_CHARGE_POP, 10);
                dirty = true;
            } else if (now % 10 == 0) {
                dirty = true;
            }
        }

        if (pourer != null && now >= nextPour) {
            Player player = now <= pourUntil ? level.getPlayerByUUID(pourer) : null;
            if (player instanceof ServerPlayer pouring) pourOnce(pouring, now);
            else pourer = null;
        }
        if (dirty) {
            dirty = false;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ---- seen and heard

    private void event(int id) {
        if (level != null) level.blockEvent(worldPosition, getBlockState().getBlock(), id, 0);
    }

    @Override
    public boolean triggerEvent(int id, int parameter) {
        return level != null && level.isClientSide() ? mood.event(id) : id >= CultureMood.FLINCH && id <= CultureMood.WAKE;
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        if (level instanceof ServerLevel server) server.playSound(null, worldPosition.above(), sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void particles(ParticleOptions particle, int count) {
        if (level instanceof ServerLevel server) {
            server.sendParticles(particle, worldPosition.getX() + 0.5, worldPosition.getY() + 1.4, worldPosition.getZ() + 0.5, count, 0.4, 0.4, 0.4, 0.02);
        }
    }

    /** Motes in the glow colour, drawn into the basin. */
    void stream(Vec3 from, int count) {
        if (level instanceof ServerLevel server) {
            Vec3 basin = Vec3.atBottomCenterOf(worldPosition).add(0, 0.9, 0);
            server.sendParticles(new TrailParticleOption(basin, colour(), 14), from.x, from.y, from.z, count, 0.2, 0.2, 0.2, 0.0);
        }
    }

    // ---- saving and sending

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);

        output.putInt("ichor", ichor);
        output.storeNullable("culture", Culture.CODEC, culture);
        output.storeNullable("symbiote", SymbioteData.CODEC, symbiote);
        output.store("sample", ItemStack.OPTIONAL_CODEC, sample.getItem(0));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        ichor = Math.clamp(input.getIntOr("ichor", 0), 0, CAPACITY);
        symbiote = input.read("symbiote", SymbioteData.CODEC).orElse(null);
        culture = symbiote != null ? null : input.read("culture", Culture.CODEC).orElse(null);
        sample.getItems().set(0, input.read("sample", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        lastStrand = strand();
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Really gone: the inhabitant and the sample drop as items, the ichor turns back into experience. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!(level instanceof ServerLevel server)) return;
        ItemStack contents = contents();
        if (!contents.isEmpty()) Containers.dropItemStack(server, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, contents);
        Containers.dropContents(server, pos, sample);
        Cradle.spill(server, pos, ichor);
        culture = null;
        symbiote = null;
        ichor = 0;
    }

    // ---- menu

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new CradleMenu(containerId, inventory, this);
    }
}
