package dev.scultech.logistics;

import dev.scultech.SculTech;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/** The screen of the coil: which energy channel it is on, what it does, and its upgrade. Opened and registered by {@link NodeMenus}. */
public final class SculkCoilMenu extends AbstractContainerMenu {
    /** For the screen and for the painter of its background, tools/CoilArt.java. */
    public static final int WIDTH = 260, HEIGHT = 229, INVENTORY_X = 14, INVENTORY_Y = 145, UPGRADE_X = 210, UPGRADE_Y = 166;

    /** An energy channel this player may use, and whose it is. */
    public record Offer(UUID owner, String ownerName, Channel channel) {
        static final StreamCodec<ByteBuf, Offer> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Offer::owner, ByteBufCodecs.STRING_UTF8, Offer::ownerName, Channel.STREAM_CODEC, Offer::channel, Offer::new);
    }

    /**
     * Server to client, whenever something in it is new.
     *
     * @param joined  place in the list, -1 for none
     * @param linked  on a channel, by itself or through a node
     * @param rate    FE per tick
     * @param charged how many players
     * @param reach   whom it can charge
     */
    public record Update(int container, List<Offer> channels, int joined, boolean linked, SculkCoil.State state, int rate, int charged, SculkCoil.Reach reach) implements CustomPacketPayload {
        public static final Type<Update> TYPE = new Type<>(SculTech.id("coil_update"));
        public static final StreamCodec<ByteBuf, Update> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Update::container, Offer.CODEC.apply(ByteBufCodecs.list()), Update::channels, ByteBufCodecs.VAR_INT, Update::joined, ByteBufCodecs.BOOL, Update::linked,
                ByteBufCodecs.enumCodec(SculkCoil.State.class, SculkCoil.State::ordinal), Update::state, ByteBufCodecs.VAR_INT, Update::rate, ByteBufCodecs.VAR_INT, Update::charged,
                ByteBufCodecs.enumCodec(SculkCoil.Reach.class, SculkCoil.Reach::ordinal), Update::reach, Update::new);

        @Override public Type<Update> type() { return TYPE; }
    }

    /** Client to server: connect to this channel, or disconnect if the coil is on it. */
    public record Toggle(int container, UUID owner, int channel) implements CustomPacketPayload {
        public static final Type<Toggle> TYPE = new Type<>(SculTech.id("coil_toggle"));
        public static final StreamCodec<ByteBuf, Toggle> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Toggle::container, UUIDUtil.STREAM_CODEC, Toggle::owner, ByteBufCodecs.VAR_INT, Toggle::channel, Toggle::new);

        @Override public Type<Toggle> type() { return TYPE; }
    }

    /** Null on the client. */
    private final @Nullable SculkCoilBlockEntity coil;
    private final @Nullable ServerPlayer player;
    /** What the client knows. Null: nothing has arrived yet. */
    private @Nullable Update known;

    private final Container upgrades;

    SculkCoilMenu(int containerId, Inventory inventory, @Nullable SculkCoilBlockEntity coil, @Nullable ServerPlayer player) {
        super(NodeMenus.COIL.get(), containerId);
        this.coil = coil;
        this.player = player;
        upgrades = coil == null ? new SimpleContainer(1) : coil.upgrades;
        addSlot(new UpgradeSlot(upgrades));
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
    }

    private static final class UpgradeSlot extends Slot {
        UpgradeSlot(Container upgrades) {
            super(upgrades, 0, UPGRADE_X, UPGRADE_Y, Slot.Section.INPUT);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return SculkCoil.isUpgrade(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /** For the game tests, which are in another package. */
    public static SculkCoil.Reach of(SculkCoilBlockEntity coil) {
        return coil.reach();
    }

    public static void upgrade(SculkCoilBlockEntity coil, ItemStack upgrade) {
        coil.upgrades.setItem(0, upgrade);
    }

    public static void join(SculkCoilBlockEntity coil, UUID owner, int channel) {
        coil.join(owner, channel);
    }

    /** Is there an upgrade in the first slot? */
    public boolean upgraded() {
        return !upgrades.getItem(0).isEmpty();
    }

    public @Nullable Update known() {
        return known;
    }

    public void apply(Update update) {
        known = update;
    }

    @Override
    public boolean stillValid(Player player) {
        return coil == null || !coil.isRemoved() && player.level() == coil.getLevel() && player.isWithinBlockInteractionRange(coil.getBlockPos(), 4.0) && coil.mayUse(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        int upgrades = 1, bag = upgrades + 27, end = slots.size();
        boolean moved = index < upgrades ? moveItemStackTo(stack, upgrades, end, true)
                : moveItemStackTo(stack, 0, upgrades, false) || (index < bag ? moveItemStackTo(stack, bag, end, false) : moveItemStackTo(stack, upgrades, bag, false));
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == before.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return before;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (coil == null || coil.isRemoved()) return;
        Update now = now();
        if (now.equals(known)) return;
        known = now;
        if (player.connection.hasChannel(Update.TYPE)) PacketDistributor.sendToPlayer(player, now); // the players of the game tests have none
    }

    private Update now() {
        List<Offer> channels = new ArrayList<>();
        int joined = -1;
        for (Network network : Networks.of(player.level().getServer()).usable(player)) {
            for (Channel channel : network.channels()) {
                if (channel.kind() != Kind.ENERGY) continue;
                if (coil.isOn(network.owner, channel.id())) joined = channels.size();
                channels.add(new Offer(network.owner, network.ownerName(), channel));
            }
        }
        return new Update(containerId, channels, joined, coil.linked(), coil.state(), coil.rate(), coil.charged(), coil.reach());
    }

    /** Comes from a client and is believed only after it was checked. True if it was done. */
    public static boolean handle(ServerPlayer player, Toggle toggle) {
        if (!(player.containerMenu instanceof SculkCoilMenu menu) || menu.containerId != toggle.container() || player.isSpectator() || !player.isAlive() || !menu.stillValid(player)) return false;
        Networks networks = Networks.of(player.level().getServer());
        Network network = networks.mayUse(player, toggle.owner()) ? networks.get(toggle.owner()) : null;
        Channel channel = network == null ? null : network.channel(toggle.channel());
        if (channel == null || channel.kind() != Kind.ENERGY) return false;
        if (menu.coil.isOn(network.owner, channel.id())) menu.coil.leave();
        else menu.coil.join(network.owner, channel.id());
        return true;
    }
}
