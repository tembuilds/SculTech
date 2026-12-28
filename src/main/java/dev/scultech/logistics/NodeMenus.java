package dev.scultech.logistics;

import dev.scultech.SculTech;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The screen of a node, server half: how it is opened and what goes over the wire. The rules are in {@link NodeMenu}. */
public final class NodeMenus {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SculTech.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<NodeMenu>> MENU =
            MENUS.register("sculk_node", () -> new MenuType<>(NodeMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<SculkCoilMenu>> COIL =
            MENUS.register("sculk_coil", () -> new MenuType<>((id, inventory) -> new SculkCoilMenu(id, inventory, null, null), FeatureFlags.DEFAULT_FLAGS));

    /** What a player may ask for, about one channel except for the upgrades. In brackets: what the number means. */
    public enum What {
        NOTHING,
        /** A new channel with this name (kind). The server picks the colour. */
        CREATE, RENAME,
        /** (id of the dye) */
        COLOUR,
        /** (kind) */
        KIND, DELETE,
        /** (mode, not OFF) of this node, while it is connected */
        MODE,
        /** (how much more or less) */
        PRIORITY,
        /** (1 only these, 0 all but these) */
        ONLY,
        /** (filter slot) takes the picture of what is on the cursor. Nothing there: clears it */
        PICTURE,
        /** (slot of the menu) puts the picture of what lies there into the first free filter slot */
        PICTURE_OF,
        /** Changes the upgrade in the node for the one on the cursor. Nothing there: takes it out */
        UPGRADE,
        /** (slot of the menu) puts the upgrade that lies there into the node */
        UPGRADE_OF,
        /** (mode) puts this node on the channel, the only way onto it. OFF takes it off again */
        CONNECT;

        static final StreamCodec<ByteBuf, What> CODEC = ByteBufCodecs.enumCodec(What.class, What::ordinal);
    }

    /** Client to server. A wish, never a result. */
    public record Ask(int container, What what, int channel, int value, String name) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(SculTech.id("node_ask"));
        public static final StreamCodec<ByteBuf, Ask> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Ask::container, What.CODEC, Ask::what, ByteBufCodecs.VAR_INT, Ask::channel, ByteBufCodecs.VAR_INT, Ask::value,
                ByteBufCodecs.stringUtf8(Channel.MAX_NAME * 4), Ask::name, Ask::new);

        @Override public Type<Ask> type() { return TYPE; }
    }

    /** How many nodes take part in a channel, and how many of them are in chunks that are not loaded. */
    public record Count(int nodes, int unloaded) {
        static final Count NONE = new Count(0, 0);
        static final StreamCodec<ByteBuf, Count> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Count::nodes, ByteBufCodecs.VAR_INT, Count::unloaded, Count::new);
    }

    /**
     * Server to client: what is different from the last one. The first one is everything.
     *
     * @param made the channel this player has just made, or 0
     * @param tier of the upgrade in the node, always sent
     */
    public record Update(int container, String owner, List<Channel> channels, List<Integer> gone, Map<Integer, Link> links, Map<Integer, Count> counts, int made, int tier)
            implements CustomPacketPayload {
        public static final Type<Update> TYPE = new Type<>(SculTech.id("node_update"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Update::container, ByteBufCodecs.STRING_UTF8, Update::owner,
                Channel.STREAM_CODEC.apply(ByteBufCodecs.list()), Update::channels, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Update::gone,
                ByteBufCodecs.map(HashMap::new, ByteBufCodecs.VAR_INT, Link.STREAM_CODEC), Update::links,
                ByteBufCodecs.map(HashMap::new, ByteBufCodecs.VAR_INT, Count.CODEC), Update::counts, ByteBufCodecs.VAR_INT, Update::made,
                ByteBufCodecs.VAR_INT, Update::tier, Update::new);

        @Override public Type<Update> type() { return TYPE; }
    }

    /** The caller has checked that the player may use the node. */
    public static void open(ServerPlayer player, Node node) {
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new NodeMenu(id, inventory, player.level(), node),
                Component.translatable("gui.scultech.node.title", node.host().getName())));
        // At once, so that the screen is never seen without its channels.
        if (player.containerMenu instanceof NodeMenu menu) menu.sendChanges(player);
    }

    /** The caller has checked that the player may use the coil. */
    public static void open(ServerPlayer player, SculkCoilBlockEntity coil) {
        coil.giveSpare(player);
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new SculkCoilMenu(id, inventory, coil, player), coil.getBlockState().getBlock().getName()));
        if (player.containerMenu instanceof SculkCoilMenu menu) menu.broadcastChanges();
    }

    static void register(IEventBus modBus) {
        MENUS.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> {
            var registrar = event.registrar("1");
            registrar.playToServer(Ask.TYPE, Ask.CODEC, (ask, context) -> {
                if (context.player() instanceof ServerPlayer player) handle(player, ask);
            });
            registrar.playToServer(SculkCoilMenu.Toggle.TYPE, SculkCoilMenu.Toggle.CODEC, (toggle, context) -> {
                if (context.player() instanceof ServerPlayer player) SculkCoilMenu.handle(player, toggle);
            });
            registrar.playToClient(SculkCoilMenu.Update.TYPE, SculkCoilMenu.Update.CODEC);
            registrar.playToClient(Update.TYPE, Update.CODEC); // handler: client.logistics.NodeScreenClient
        });
    }

    /** True if anything was done. */
    public static boolean handle(ServerPlayer player, Ask ask) {
        return player.containerMenu instanceof NodeMenu menu && menu.containerId == ask.container() && menu.ask(player, ask);
    }

    private NodeMenus() {}
}
