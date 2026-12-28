package dev.scultech.logistics;

import dev.scultech.logistics.NodeMenus.Ask;
import dev.scultech.logistics.NodeMenus.Count;
import dev.scultech.logistics.NodeMenus.Update;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.EncoderException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import org.jspecify.annotations.Nullable;

/**
 * The only slots are those of the player. Filters are no slots at all, so nothing the game can do with a slot (swap, drag, throw, collect, clone) ever reaches them.
 * Both sides keep what the client knows: the server to send only what is new, the client to show it.
 */
public final class NodeMenu extends AbstractContainerMenu {
    /** Where things are, for the screen and for the painter of its background. */
    public static final int WIDTH = 314, HEIGHT = 229, INVENTORY_X = 76, INVENTORY_Y = 145;
    public static final int BIG_STEP = 10;
    public static final int MOST_ASKS = 20;
    private static final int RECOUNT = 10;
    /** Bytes. A picture goes to everybody who opens the screen and is saved with the chunk: no shulker boxes full of books. */
    static final int BIGGEST_PICTURE = 1_024;
    /** For new channels, the ones easy to tell apart first. */
    private static final List<DyeColor> COLOURS = List.of(DyeColor.CYAN, DyeColor.ORANGE, DyeColor.LIME, DyeColor.MAGENTA, DyeColor.YELLOW, DyeColor.LIGHT_BLUE, DyeColor.RED,
            DyeColor.WHITE, DyeColor.PURPLE, DyeColor.GREEN, DyeColor.PINK, DyeColor.BLUE, DyeColor.BROWN, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.BLACK);

    /** Null on the client. */
    private final @Nullable ServerLevel level;
    private final @Nullable NodePos at;
    private final @Nullable UUID network;
    private int asked, untilCount;
    private boolean clicked;
    private Map<Integer, Count> counted = Map.of();
    private @Nullable Node countedFor;

    private String owner = "";
    private final Map<Integer, Channel> channels = new TreeMap<>();
    private final Map<Integer, Link> links = new HashMap<>();
    private final Map<Integer, Count> counts = new HashMap<>();
    private int made, version, tier;

    public NodeMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, null, null);
    }

    NodeMenu(int containerId, Inventory inventory, @Nullable ServerLevel level, @Nullable Node node) {
        super(NodeMenus.MENU.get(), containerId);
        this.level = level;
        at = node == null ? null : NodePos.of(level, node.pos(), node.face());
        network = node == null ? null : node.owner();
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
    }

    // ---- what is known on this side

    public String owner() {
        return owner;
    }

    /** In the order they were made. */
    public Collection<Channel> channels() {
        return Collections.unmodifiableCollection(channels.values());
    }

    public @Nullable Channel channel(int id) {
        return channels.get(id);
    }

    public Link link(int channel) {
        return links.getOrDefault(channel, Link.OFF);
    }

    public Count count(int channel) {
        return counts.getOrDefault(channel, Count.NONE);
    }

    /** Of the upgrade in this node, 0 without. */
    public int tier() {
        return tier;
    }

    /** Changes with every update. 0: nothing has arrived yet. */
    public int version() {
        return version;
    }

    /** The channel this player has just made, once. */
    public int takeMade() {
        int id = made;
        made = 0;
        return id;
    }

    public void apply(Update update) {
        owner = update.owner();
        for (Channel channel : update.channels()) channels.put(channel.id(), channel);
        for (int id : update.gone()) {
            channels.remove(id);
            links.remove(id);
            counts.remove(id);
        }
        links.putAll(update.links());
        counts.putAll(update.counts());
        if (update.made() != 0) made = update.made();
        tier = update.tier();
        version++;
    }

    // ---- server

    @Override
    public boolean stillValid(Player player) {
        if (level == null) return true;
        if (player.level() != level || !player.isWithinBlockInteractionRange(at.pos(), 4.0)) return false;
        Node node = Nodes.at(level, at.pos(), at.face());
        return node != null && node.owner().equals(network) && Networks.of(level.getServer()).mayUse(player, network)
                && (level.getBlockState(at.pos()).is(node.host()) || Nodes.accepts(level, at.pos(), at.face()));
    }

    /** Nothing here takes items: what lies in the inventory stays there. The screen makes a picture of it instead. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        super.clicked(slot, button, input, player);
        clicked = true;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!clicked) asked = 0; // a click sends changes as well, but only the tick gives new requests
        clicked = false;
        if (level != null && slots.getFirst().container instanceof Inventory inventory && inventory.player instanceof ServerPlayer player) sendChanges(player);
    }

    void sendChanges(ServerPlayer player) {
        Update update = changes();
        if (update != null && player.connection.hasChannel(Update.TYPE)) PacketDistributor.sendToPlayer(player, update); // the players of the game tests have none
    }

    /** What the client does not know yet; from now on it counts as known. Null if that is nothing. Called every tick, so changes of others arrive as well. */
    public @Nullable Update changes() {
        Network now = Networks.of(level.getServer()).get(network);
        Node node = Nodes.at(level, at.pos(), at.face());
        if (now == null || node == null) return null; // stillValid closes the screen
        if (node != countedFor || --untilCount <= 0) {
            counted = count(now);
            countedFor = node;
            untilCount = RECOUNT;
        }
        List<Channel> changed = new ArrayList<>();
        Map<Integer, Link> changedLinks = new HashMap<>();
        Map<Integer, Count> changedCounts = new HashMap<>();
        for (Channel channel : now.channels()) {
            int id = channel.id();
            if (!channel.equals(channels.get(id))) changed.add(channel);
            Link link = node.link(id), known = link(id);
            if (link != known && !link.equals(known)) changedLinks.put(id, link);
            Count count = counted.getOrDefault(id, Count.NONE);
            if (!count.equals(count(id))) changedCounts.put(id, count);
        }
        List<Integer> gone = channels.keySet().stream().filter(id -> now.channel(id) == null).toList();
        if (version > 0 && made == 0 && tier == node.tier() && owner.equals(now.ownerName()) && changed.isEmpty() && gone.isEmpty() && changedLinks.isEmpty() && changedCounts.isEmpty()) return null;
        Update update = new Update(containerId, now.ownerName(), changed, gone, changedLinks, changedCounts, takeMade(), node.tier());
        apply(update);
        made = 0;
        return update;
    }

    private Map<Integer, Count> count(Network now) {
        Map<Integer, Count> counts = new HashMap<>();
        now.nodes().forEach((pos, on) -> {
            if (on.isEmpty()) return;
            ServerLevel there = level.getServer().getLevel(pos.dimension());
            boolean loaded = there != null && there.getChunkSource().getChunkNow(pos.pos().getX() >> 4, pos.pos().getZ() >> 4) != null;
            for (int id : on) counts.merge(id, new Count(1, loaded ? 0 : 1), (a, b) -> new Count(a.nodes() + b.nodes(), a.unloaded() + b.unloaded()));
        });
        return counts;
    }

    /** Everything in it comes from a client and is believed only after it was checked. True if it was done. */
    boolean ask(ServerPlayer player, Ask ask) {
        if (level == null || ++asked > MOST_ASKS || player.isSpectator() || !player.isAlive() || !stillValid(player)) return false;
        Networks networks = Networks.of(level.getServer());
        Network network = networks.get(this.network);
        if (network == null) return false;
        int value = ask.value();
        if (ask.what() == NodeMenus.What.CREATE) {
            Channel channel = within(value, Kind.values().length) ? networks.addChannel(network, ask.name(), freeColour(network), Kind.values()[value]) : null;
            if (channel != null) made = channel.id();
            return channel != null;
        }
        if (ask.what() == NodeMenus.What.UPGRADE) return getCarried().isEmpty() ? takeUpgrade() : install(player, getCarried());
        if (ask.what() == NodeMenus.What.UPGRADE_OF) return within(value, slots.size()) && install(player, slots.get(value).getItem());
        Channel channel = network.channel(ask.channel());
        if (channel == null) return false;
        int id = channel.id();
        return switch (ask.what()) {
            case NOTHING, CREATE, UPGRADE, UPGRADE_OF -> false;
            case RENAME -> networks.editChannel(network, id, ask.name(), channel.colour(), channel.kind());
            case COLOUR -> within(value, DyeColor.VALUES.size()) && networks.editChannel(network, id, channel.name(), DyeColor.byId(value), channel.kind());
            case KIND -> within(value, Kind.values().length) && networks.editChannel(network, id, channel.name(), channel.colour(), Kind.values()[value]);
            case DELETE -> {
                Nodes.channelGone(level.getServer(), network, id);
                yield networks.removeChannel(network, id);
            }
            case MODE -> value > 0 && within(value, Mode.values().length) && connected(id) && change(id, link -> link.withMode(Mode.values()[value]));
            case CONNECT -> within(value, Mode.values().length) && connected(id) == (value == 0) && change(id, link -> link.withMode(Mode.values()[value]));
            case PRIORITY -> change(id, link -> link.withPriority(link.priority() + Math.clamp(value, -BIG_STEP, BIG_STEP)));
            case ONLY -> within(value, 2) && filters(channel.kind()) && change(id, link -> link.withOnly(value == 1));
            case PICTURE -> within(value, Link.SLOTS) && filters(channel.kind()) && (getCarried().isEmpty() ? change(id, link -> link.withFilter(value, Optional.empty()))
                    : refuses(channel.kind(), getCarried(), level.registryAccess()) == null && change(id, link -> link.withFilter(value, picture(getCarried()))));
            case PICTURE_OF -> {
                ItemStack stack = within(value, slots.size()) ? slots.get(value).getItem() : ItemStack.EMPTY;
                if (stack.isEmpty() || refuses(channel.kind(), stack, level.registryAccess()) != null) yield false;
                Optional<ItemStackTemplate> picture = picture(stack);
                yield change(id, link -> {
                    int free = link.filter().indexOf(Optional.<ItemStackTemplate>empty());
                    return free < 0 || link.filter().contains(picture) ? link : link.withFilter(free, picture);
                });
            }
        };
    }

    /** Takes one of the stack. The old upgrade goes to the player. */
    private boolean install(ServerPlayer player, ItemStack stack) {
        boolean cursor = stack == getCarried();
        Node node = Nodes.at(level, at.pos(), at.face());
        int fresh = NodeThings.tier(stack);
        if (node == null || fresh == 0 || fresh == node.tier()) return false;
        Nodes.put(level, node.withTier(fresh));
        stack.shrink(1);
        if (cursor && stack.isEmpty()) setCarried(NodeThings.upgrade(node.tier()));
        else NodeThings.give(player, NodeThings.upgrade(node.tier()));
        return true;
    }

    private boolean takeUpgrade() {
        Node node = Nodes.at(level, at.pos(), at.face());
        if (node == null || node.tier() == 0) return false;
        Nodes.put(level, node.withTier(0));
        setCarried(NodeThings.upgrade(node.tier()));
        return true;
    }

    private boolean connected(int channel) {
        Node node = Nodes.at(level, at.pos(), at.face());
        return node != null && node.link(channel).connected();
    }

    private boolean change(int channel, Function<Link, Link> how) {
        Node node = Nodes.at(level, at.pos(), at.face()); // the latest one, somebody else may have changed it in this tick
        if (node == null) return false;
        Link before = node.link(channel), after = how.apply(before);
        if (after.equals(before)) return false;
        node = node.withLink(channel, after);
        // Pictures of deleted channels would pile up in the chunk.
        Network now = Networks.of(level.getServer()).get(network);
        for (int old : node.links().keySet()) if (now.channel(old) == null) node = node.withLink(old, Link.OFF);
        Nodes.put(level, node);
        return true;
    }

    private static boolean within(int value, int size) {
        return value >= 0 && value < size;
    }

    private static DyeColor freeColour(Network network) {
        List<DyeColor> used = network.channels().stream().map(Channel::colour).toList();
        return COLOURS.stream().filter(colour -> !used.contains(colour)).findFirst().orElse(COLOURS.get(used.size() % COLOURS.size()));
    }

    private static Optional<ItemStackTemplate> picture(ItemStack stack) {
        return Optional.of(ItemStackTemplate.fromNonEmptyStack(stack, 1));
    }

    // ---- rules that the screen asks as well, to give the reason

    /** What a node moves at most on one channel: per second, energy per tick. */
    public static long rate(Kind kind, int tier) {
        long turn = FlowCargo.of(kind).limit(tier);
        return (kind == Kind.ENERGY ? turn : turn * 20) / Flow.interval();
    }

    /** Energy and ichor are always the same: nothing to choose. */
    public static boolean filters(Kind kind) {
        return kind == Kind.ITEM || kind == Kind.FLUID;
    }

    /** Why this can not be a picture in a filter, the end of a translation key. Null if it can. */
    public static @Nullable String refuses(Kind kind, ItemStack stack, RegistryAccess registries) {
        if (!filters(kind)) return kind.getSerializedName();
        if (kind == Kind.FLUID) {
            FluidStack fluid = FluidUtil.getFirstStackContained(stack);
            if (fluid.isEmpty()) return "no_fluid";
            if (Ichor.is(FluidResource.of(fluid))) return "is_ichor";
        }
        // Too small for more, so that a box full of books is not written to the end only to be refused.
        RegistryFriendlyByteBuf size = new RegistryFriendlyByteBuf(Unpooled.buffer(256, BIGGEST_PICTURE), registries, ConnectionType.NEOFORGE);
        try {
            ItemStackTemplate picture = ItemStackTemplate.fromNonEmptyStack(stack, 1);
            ItemStackTemplate.STREAM_CODEC.encode(size, picture);
            // What cannot be saved would be missing after a restart, and the filter open.
            return ItemStackTemplate.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), picture).isError() ? "too_big" : null;
        } catch (IndexOutOfBoundsException | EncoderException problem) {
            return "too_big";
        } finally {
            size.release();
        }
    }
}
