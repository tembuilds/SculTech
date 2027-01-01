package dev.scultech.silt;

import dev.scultech.form.FormType;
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
import dev.scultech.machine.SlotItems;
import dev.scultech.mixin.ChunkMapAccess;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import org.jspecify.annotations.Nullable;

/** A machine that a suit which lives in people goes into and comes out of: it charges, paints and refits it. The nanobot fabricator and the fusion chamber. */
public abstract class ImplantStation extends BlockEntity implements MenuProvider, ImplantTable {
    private static final int FITTED = 1;

    /** The slot of the suit. */
    private final int slot;
    protected final SteadyBuffer buffer;
    public final SimpleEnergyHandler energy;
    /** Entity id of whoever had a module fitted into the one in them, -1: it went into the one that lies here. */
    protected int lastHost = -1;
    /** Client: what was fitted last, and at which game time. */
    public @Nullable SuitModule fitted;
    public long fittedAt;

    protected ImplantStation(BlockEntityType<?> type, BlockPos pos, BlockState state, int slot, int capacity, IntSupplier input) {
        super(type, pos, state);
        this.slot = slot;
        energy = buffer = new SteadyBuffer(capacity, input, this::setChanged);
    }

    public abstract SlotItems items();

    /** Tells the clients what there is to see, if that has changed. */
    protected abstract void publish(ServerLevel level);

    /** Client: a module went in. */
    protected abstract void fits(SuitModule module);

    public ItemStack implant() {
        return ItemUtil.getStack(items(), slot);
    }

    protected final void implant(ItemStack implant) {
        items().set(slot, implant.isEmpty() ? ItemResource.EMPTY : ItemResource.of(implant), implant.isEmpty() ? 0 : 1);
    }

    /** One of its kind lives in them. */
    public final boolean hosts(Player player) {
        return ModAttachments.form(player).host() == kind().host();
    }

    /** Whoever is in it right now, or null. Both sides. */
    public @Nullable Player occupant() {
        if (level == null) return null;
        for (Player player : level.players()) {
            Scene scene = ModAttachments.form(player).scene().orElse(null);
            if (scene != null && scene.type().surgical() && scene.machine().equals(Optional.of(worldPosition))) return player;
        }
        return null;
    }

    /** The suit that lies here, and those that live in players nearby. */
    protected final void charge(ServerLevel level, int rate, double range, Vec3 middle) {
        ItemStack implant = implant();
        if (!implant.isEmpty()) {
            SuitData data = Gantry.data(implant);
            int amount = Math.min(rate, Math.min(data.capacity() - data.energy(), energy.getAmountAsInt()));
            if (amount > 0) {
                buffer.use(amount);
                implant.set(ModComponents.SUIT, data.withEnergy(data.energy() + amount));
                implant(implant);
            }
        }
        if (level.getGameTime() % 5 != 0) return;
        for (ServerPlayer player : level.players()) {
            if (!hosts(player) || !player.isAlive() || player.isSpectator() || !player.position().closerThan(middle, range + 1)) continue; // from its edge
            int amount = (int) Math.min(5L * rate, Math.min(Forms.room(player), energy.getAmountAsInt()));
            if (amount <= 0) continue;
            buffer.use(amount);
            Forms.charge(player, amount);
        }
    }

    /** Chunks and players are saved at different times, so after a crash an implant can be here and in a player. Theirs is the real one. */
    protected final void dropCopy(ServerLevel level) {
        Optional<UUID> here = Gantry.data(implant()).id();
        if (implant().isEmpty() || here.isEmpty()) return;
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (!hosts(player) || !Gantry.data(ModAttachments.implant(player).item()).id().equals(here)) continue;
            implant(ItemStack.EMPTY);
            return;
        }
    }

    // ---- what the screen changes: theirs if one lives in them, else the one that lies here

    /** Not to be changed. Empty: neither. */
    ItemStack shown(ServerPlayer player) {
        return hosts(player) ? Implanting.current(player) : implant();
    }

    void change(ServerPlayer player, ItemStack implant) {
        if (occupant() != null || implant.isEmpty()) return;
        if (hosts(player)) Implanting.change(player, implant);
        else if (!implant().isEmpty()) {
            if (kind() == FormType.SILT) Nanobots.pack(implant, Nanobots.in(implant())); // a Spare Swarm comes without nanobots
            implant(implant);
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

    /** Everybody near sees and hears it. */
    public void fitted(ServerPlayer player, SuitModule module) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        lastHost = hosts(player) ? player.getId() : -1;
        publish(serverLevel);
        level.blockEvent(worldPosition, getBlockState().getBlock(), FITTED, module.ordinal());
    }

    @Override
    public boolean triggerEvent(int id, int value) {
        if (id != FITTED || value < 0 || value >= SuitModule.values().length) return super.triggerEvent(id, value);
        if (level != null && level.isClientSide()) {
            fitted = SuitModule.values()[value];
            fittedAt = level.getGameTime();
            fits(fitted);
        }
        return true;
    }

    /** The one whose colours one sees here: of whoever is in it, else of whoever changed theirs last, else the one that lies here. */
    protected final ItemStack seen(ServerLevel level) {
        Player player = occupant();
        if (player == null && lastHost >= 0 && level.getEntity(lastHost) instanceof Player last) player = last;
        return player != null && hosts(player) ? ModAttachments.implant(player).item() : implant();
    }

    /** For whoever opens the screen: modules that no longer fit. */
    protected final void giveBack(Player player) {
        if (!(player instanceof ServerPlayer owner) || Gantry.data(implant()).returns().isEmpty()) return;
        ItemStack implant = implant().copy();
        Implanting.giveBack(owner, implant);
        implant(implant);
    }

    // ---- ImplantTable

    @Override
    public boolean holdsImplant() {
        return items().getAmountAsInt(slot) > 0;
    }

    @Override
    public boolean taken(ServerPlayer player) {
        Player occupant = occupant();
        return occupant != null && occupant != player;
    }

    @Override
    public boolean receive(ItemStack implant) {
        if (isRemoved() || holdsImplant() || !implant.is(Gantry.suit(kind()))) return false;
        implant(implant);
        return true;
    }

    @Override
    public void save() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        setChanged();
        ((ChunkMapAccess) serverLevel.getChunkSource().chunkMap).scultech$save(serverLevel.getChunkAt(worldPosition));
    }

    // ---- clients

    protected static SuitPaint paint(ValueInput input, String name) {
        return new SuitPaint(input.getIntOr(name, 0), input.getIntOr(name + "_secondary", 0), input.getIntOr(name + "_glow", 0));
    }

    protected static void paint(CompoundTag tag, String name, SuitPaint paint) {
        tag.putInt(name, paint.primary());
        tag.putInt(name + "_secondary", paint.secondary());
        tag.putInt(name + "_glow", paint.glow());
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }
}
