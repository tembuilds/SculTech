package dev.scultech.logistics;

import dev.scultech.ModConfig;
import dev.scultech.form.Forms;
import dev.scultech.gantry.Gantry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * Is on a channel by itself, like a node on INSERT would be; nodes on it work as well. Holds no energy. What the network wants to put in goes straight to the players around, and only so much is taken as they take: see {@link Energy#fromNetwork}.
 * The engine offers something at least every {@link #patience} ticks while there is energy, so silence means that nothing comes.
 */
public final class SculkCoilBlockEntity extends BlockEntity {
    final Energy energy = new Energy();
    private static final long NEVER = Long.MIN_VALUE / 2;
    private long offered = NEVER, delivered = NEVER;
    private boolean fresh = true;
    /** What stands for it in the network. Not in the chunk like a real node: {@link Flow#COILS} knows it. Null: on no channel. */
    private @Nullable Node joined;
    private int moved, rate, charged;
    /** Place 0 is the upgrade. Place 1 is in no screen: the second upgrade of a coil from the time when it had two slots, see {@link #giveSpare}. */
    final SimpleContainer upgrades = new SimpleContainer(2) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot == 0 && SculkCoil.isUpgrade(stack);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            SculkCoilBlockEntity.this.setChanged();
            if (!(level instanceof ServerLevel server) || isRemoved()) return;
            holdChunk(server);
            // Whoever is in reach now does not wait until an idle network looks again.
            if (joined != null) Flow.changed(joined.owner());
            for (Node node : Nodes.on(server, worldPosition)) Flow.changed(node.owner());
        }
    };
    /** Does it keep its chunk loaded? Null: not looked yet since it was loaded, the world may remember something else. */
    private @Nullable Boolean holding;
    private boolean unloading;

    public SculkCoilBlockEntity(BlockPos pos, BlockState state) {
        super(SculkCoil.ENTITY.get(), pos, state);
    }

    /** An idle channel looks again after 40 ticks at the latest, a busy server may need a little longer. */
    private static int patience() {
        return Math.max(40, Flow.interval()) + 40;
    }

    // ---- how far it reaches

    SculkCoil.Reach reach() {
        ItemStack upgrade = upgrades.getItem(0);
        return upgrade.is(SculkCoil.DIMENSIONAL_UPGRADE) ? SculkCoil.Reach.EVERYWHERE : upgrade.is(SculkCoil.INFINITE_RANGE_UPGRADE) ? SculkCoil.Reach.DIMENSION : SculkCoil.Reach.NEAR;
    }

    /** What an old coil has too much goes to whoever opens it next. Not dropped before: a coil that loads its own chunk may be far from everybody. */
    void giveSpare(ServerPlayer player) {
        ItemStack spare = upgrades.removeItemNoUpdate(1);
        if (spare.isEmpty()) return;
        setChanged();
        player.getInventory().placeItemBackInInventory(spare, Prediction.SERVER_ONLY);
    }

    /** With an upgrade it works while nobody is near, so somebody has to keep it loaded: itself. */
    private void holdChunk(ServerLevel level) {
        boolean wanted = ModConfig.SYNCED.coilLoadsChunk.get() && reach() != SculkCoil.Reach.NEAR && linked();
        if (holding != null && holding == wanted) return;
        holding = wanted;
        CoilChunks.hold(level, worldPosition, wanted);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloading = true;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        Containers.dropContents(level, pos, upgrades);
    }

    // ---- the channel it is on

    @Nullable Node joined() {
        return joined;
    }

    public boolean isOn(UUID owner, int channel) {
        return joined != null && joined.owner().equals(owner) && joined.links().containsKey(channel);
    }

    void join(UUID owner, int channel) {
        leave();
        joined = node(owner, channel);
        Flow.changed(owner);
        if (level instanceof ServerLevel server) holdChunk(server);
    }

    void leave() {
        if (joined != null) Flow.changed(joined.owner());
        joined = null;
        offered = NEVER; // that was the old channel
        setChanged();
    }

    private Node node(UUID owner, int channel) {
        return new Node(worldPosition, Direction.UP, SculkCoil.BLOCK.get(), Node.DEFAULT_COLOUR, owner, Map.of(channel, Link.OFF.withMode(Mode.INSERT)));
    }

    /** Whoever may use the channel it is on. Everybody if it is on none, or that is deleted. */
    boolean mayUse(Player player) {
        return joined == null || !carries(joined) || Networks.of(((ServerLevel) level).getServer()).mayUse(player, joined.owner());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level.isClientSide()) return;
        Flow.COILS.add(this);
        if (joined != null) Flow.changed(joined.owner());
    }

    /** Also when its chunk is unloaded. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (!unloading && level instanceof ServerLevel server) {
            CoilChunks.hold(server, worldPosition, false);
            holding = null;
        }
        if (Flow.COILS.remove(this) && joined != null) Flow.changed(joined.owner());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("upgrades"), upgrades.getItems(), false);
        if (joined == null) return;
        output.store("network", UUIDUtil.CODEC, joined.owner());
        output.putInt("channel", joined.links().keySet().iterator().next());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("upgrades"), upgrades.getItems());
        // The Dimensional Upgrade used to have the second slot. It is the one that stays in.
        if (upgrades.getItem(1).is(SculkCoil.DIMENSIONAL_UPGRADE)) Collections.swap(upgrades.getItems(), 0, 1);
        joined = input.read("network", UUIDUtil.CODEC).map(owner -> node(owner, input.getIntOr("channel", 0))).orElse(null);
    }

    // ---- for its screen

    SculkCoil.State state() {
        return getBlockState().getValue(SculkCoilBlock.STATE);
    }

    /** FE per tick, over the last second. */
    int rate() {
        return rate;
    }

    /** How many players got something last time. */
    int charged() {
        return state() == SculkCoil.State.ACTIVE ? charged : 0;
    }

    private long now() {
        return level.getGameTime();
    }

    void serverTick(ServerLevel level) {
        if (fresh) { // just loaded: what it was before holds until the network had its chance
            fresh = false;
            if (getBlockState().getValue(SculkCoilBlock.STATE) != SculkCoil.State.DISCONNECTED) offered = now();
        }
        int second = Flow.interval() * Math.ceilDiv(20, Flow.interval()); // whole turns, or the number would jump
        if (now() % second == 0) {
            rate = moved / second;
            moved = 0;
        }
        if ((now() + worldPosition.hashCode()) % 5 != 0) return;
        holdChunk(level);
        SculkCoil.State state = !linked() || now() - offered > patience() ? SculkCoil.State.DISCONNECTED
                : now() - delivered <= Flow.interval() + 10 ? SculkCoil.State.ACTIVE : SculkCoil.State.IDLE;
        SculkCoil.State before = getBlockState().getValue(SculkCoilBlock.STATE);
        if (state == before) return;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(SculkCoilBlock.STATE, state));
        if (state == SculkCoil.State.ACTIVE) level.playSound(null, worldPosition, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.BLOCKS, 0.8F, 1.3F);
        else if (state == SculkCoil.State.DISCONNECTED) level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.4F, 1.4F);
    }

    /** Is it on an energy channel, by itself or through a node? */
    boolean linked() {
        return joined != null && carries(joined) || Nodes.on(level, worldPosition).stream().anyMatch(this::carries);
    }

    private boolean carries(Node node) {
        Network network = Networks.of(((ServerLevel) level).getServer()).get(node.owner());
        return network != null && node.links().entrySet().stream().anyMatch(link -> link.getValue().mode().inserts()
                && network.channel(link.getKey()) != null && network.channel(link.getKey()).kind() == Kind.ENERGY);
    }

    private List<ServerPlayer> near() {
        SculkCoil.Reach reach = reach();
        double range = ModConfig.SYNCED.coilRange.get();
        Vec3 middle = Vec3.atCenterOf(worldPosition);
        List<ServerPlayer> near = new ArrayList<>();
        for (ServerPlayer player : reach == SculkCoil.Reach.EVERYWHERE ? level.getServer().getPlayerList().getPlayers() : ((ServerLevel) level).players()) {
            if (player.isAlive() && !player.isSpectator() && (reach != SculkCoil.Reach.NEAR || player.getBoundingBox().getCenter().distanceToSqr(middle) <= range * range)) near.add(player);
        }
        return near;
    }

    /** What has been promised in a transaction that is still open. Worn suits get theirs when it is done; items know transactions themselves. */
    private record Open(int credit, Map<ServerPlayer, Integer> suits) {}

    final class Energy extends SnapshotJournal<Open> implements EnergyHandler {
        /** FE it may still deliver now. Grows by the rate every tick, up to what one turn of the network may bring. */
        private int credit;
        private long creditAt = NEVER;
        /** Everybody who got something is in here, with what the worn or folded suit is going to get. */
        private Map<ServerPlayer, Integer> suits = new LinkedHashMap<>();

        /** From the network. Shares are equal; what one player has no room for goes to the others. */
        int fromNetwork(int amount, TransactionContext transaction) {
            if (level == null || level.isClientSide() || amount <= 0) return 0;
            offered = now();
            int rate = ModConfig.SYNCED.coilRate.get();
            credit = (int) Math.min((long) rate * Math.max(10, Flow.interval()), credit + rate * Math.clamp(now() - creditAt, 0L, 1_000L));
            creditAt = now();
            List<ServerPlayer> hungry = near();
            if (hungry.isEmpty() || credit <= 0) return 0;
            updateSnapshots(transaction);
            int offer = Math.min(amount, credit), left = offer;
            // Items may take only a little at a time, so several rounds.
            for (int round = 0; round < 200 && left > 0 && !hungry.isEmpty(); round++) {
                int waiting = hungry.size();
                for (Iterator<ServerPlayer> each = hungry.iterator(); each.hasNext() && left > 0; waiting--) {
                    int given = give(each.next(), Math.ceilDiv(left, waiting), transaction);
                    left -= given;
                    if (given == 0) each.remove();
                }
            }
            credit -= offer - left;
            return offer - left;
        }

        /** The suit on the body first, then suits in the bag, then everything else that holds FE. */
        private int give(ServerPlayer player, int most, TransactionContext transaction) {
            int promised = suits.getOrDefault(player, 0), given = Math.clamp(Forms.room(player) - promised, 0, most);
            if (given > 0) suits.put(player, promised + given);
            Inventory bag = player.getInventory();
            for (boolean suit : new boolean[] {true, false}) {
                for (int slot = 0; slot < bag.getContainerSize() && given < most; slot++) {
                    ItemStack stack = bag.getItem(slot);
                    if (stack.isEmpty() || Gantry.isSuit(stack) != suit) continue;
                    EnergyHandler item = ItemAccess.forPlayerSlot(player, slot).getCapability(Capabilities.Energy.ITEM);
                    if (item != null) given += Math.clamp(item.insert(most - given, transaction), 0, most - given);
                }
            }
            if (given > 0) suits.putIfAbsent(player, 0);
            return given;
        }

        @Override
        protected Open createSnapshot() {
            return new Open(credit, new LinkedHashMap<>(suits));
        }

        @Override
        protected void revertToSnapshot(Open before) {
            credit = before.credit;
            suits = before.suits;
        }

        @Override
        protected void onRootCommit(Open before) {
            Map<ServerPlayer, Integer> served = suits;
            suits = new LinkedHashMap<>();
            if (served.isEmpty()) return;
            delivered = now();
            moved += before.credit - credit;
            charged = served.size();
            served.forEach((player, amount) -> {
                if (amount > 0) Forms.charge(player, amount);
                player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 0.9, player.getZ(), 4, 0.3, 0.5, 0.3, 0.02);
            });
        }

        /** Cables cannot feed it. */
        @Override
        public int insert(int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public long getAmountAsLong() {
            return 0;
        }

        @Override
        public long getCapacityAsLong() {
            return 0;
        }
    }
}
