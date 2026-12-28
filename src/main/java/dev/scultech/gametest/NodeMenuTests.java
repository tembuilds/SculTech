package dev.scultech.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.scultech.logistics.Channel;
import dev.scultech.logistics.ChunkNodes;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Network;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeMenu;
import dev.scultech.logistics.NodeMenus;
import dev.scultech.logistics.NodeMenus.Ask;
import dev.scultech.logistics.NodeMenus.Update;
import dev.scultech.logistics.NodeMenus.What;
import dev.scultech.logistics.NodeThings;
import dev.scultech.logistics.Nodes;
import dev.scultech.registry.ModAttachments;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.network.connection.ConnectionType;

/** The screen of a node: what the server believes of what a client sends. */
final class NodeMenuTests {
    private static final BlockPos CHEST = new BlockPos(4, 0, 6);

    static void add(Tests tests) {
        tests.test("node_menu_good_requests", 20, NodeMenuTests::good);
        tests.test("node_menu_bad_requests", 20, NodeMenuTests::bad);
        tests.test("node_menu_strangers_and_distance", 20, NodeMenuTests::strangers);
        tests.test("node_menu_node_or_host_gone", 20, NodeMenuTests::gone);
        tests.test("node_menu_filter_never_takes_items", 20, NodeMenuTests::filter);
        tests.test("node_menu_two_players_see_one_change", 20, NodeMenuTests::two);
        tests.test("node_upgrade_swaps", 20, NodeMenuTests::upgrades);
        tests.test("node_upgrade_drops_and_saves", 20, NodeMenuTests::upgradeKept);
    }

    private static void upgrades(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        NodeMenu menu = open(helper, player);
        helper.assertTrue(menu.tier() == 0 && !ask(player, What.UPGRADE, 0, 0), "nothing in it, nothing to take out");
        menu.setCarried(new ItemStack(Items.DIAMOND));
        helper.assertTrue(!ask(player, What.UPGRADE, 0, 0) && menu.getCarried().is(Items.DIAMOND), "a diamond does not fit");
        ItemStack two = NodeThings.upgrade(1);
        two.setCount(2);
        menu.setCarried(two);
        helper.assertTrue(ask(player, What.UPGRADE, 0, 0) && node(helper).tier() == 1 && menu.getCarried().getCount() == 1, "takes one of two");
        helper.assertTrue(!ask(player, What.UPGRADE, 0, 0) && menu.getCarried().getCount() == 1, "the same again changes nothing");
        helper.assertTrue(menu.changes().tier() == 1 && menu.changes() == null, "the client hears of it once");
        menu.setCarried(NodeThings.upgrade(3));
        helper.assertTrue(ask(player, What.UPGRADE, 0, 0) && node(helper).tier() == 3 && NodeThings.tier(menu.getCarried()) == 1, "the old one comes back: " + menu.getCarried());
        player.getInventory().setItem(9, NodeThings.upgrade(2)); // the first slot of the menu
        helper.assertTrue(ask(player, What.UPGRADE_OF, 0, 0) && node(helper).tier() == 2 && NodeThings.tier(menu.getCarried()) == 1, "from the inventory, the cursor keeps what it has");
        int thirds = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (NodeThings.tier(player.getInventory().getItem(i)) == 3) thirds++;
        helper.assertTrue(thirds == 1 && player.getInventory().countItem(NodeThings.UPGRADES.get(1).get()) == 0, "one III back, no II left: " + thirds);
        helper.assertTrue(!ask(player, What.UPGRADE_OF, 0, -1) && !ask(player, What.UPGRADE_OF, 0, 999) && !ask(player, What.UPGRADE_OF, 0, 20), "slots that are none, or empty");
        menu.setCarried(ItemStack.EMPTY);
        helper.assertTrue(ask(player, What.UPGRADE, 0, 0) && node(helper).tier() == 0 && NodeThings.tier(menu.getCarried()) == 2, "taken out");
        menu.setCarried(ItemStack.EMPTY);
        Tests.remove(player);
        helper.succeed();
    }

    private static void upgradeKept(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        open(helper, player);
        Nodes.put(helper.getLevel(), node(helper).withTier(3).withColour(DyeColor.RED).withLink(5, Link.OFF.withMode(Mode.INSERT)));
        Node full = node(helper);
        helper.assertTrue(full.tier() == 3, "other changes keep it");
        String saved = ChunkNodes.CODEC.codec().encodeStart(JsonOps.INSTANCE, helper.getLevel().getChunkAt(full.pos()).getData(ModAttachments.NODES)).getOrThrow().toString();
        helper.assertTrue(saved.contains(",\"tier\":3") && parse(saved, full).equals(full), "saved and loaded: " + saved);
        helper.assertTrue(parse(saved.replace(",\"tier\":3", ""), full).equals(full.withTier(0)), "one from before has none");
        helper.assertTrue(parse(saved.replace("\"tier\":3", "\"tier\":\"x\""), full).equals(full.withTier(0)) && parse(saved.replace("\"tier\":3", "\"tier\":99"), full).tier() == 3, "nonsense costs no node");
        helper.assertTrue(NodeMenu.rate(Kind.ITEM, 0) == 128 && NodeMenu.rate(Kind.ITEM, 1) == 256 && NodeMenu.rate(Kind.FLUID, 2) == 32_000 && NodeMenu.rate(Kind.ENERGY, 3) == 160_000, "speeds");
        player.closeContainer();
        helper.setBlock(CHEST, Blocks.STONE);
        helper.runAfterDelay(3, () -> {
            helper.assertItemEntityCountIs(NodeThings.SCULK_NODE.get(), CHEST, 2, 1);
            helper.assertItemEntityCountIs(NodeThings.UPGRADES.get(2).get(), CHEST, 2, 1);
            Tests.remove(player);
            helper.succeed();
        });
    }

    private static Node parse(String json, Node which) {
        return ChunkNodes.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow().all().stream()
                .filter(node -> node.pos().equals(which.pos()) && node.face() == which.face()).findFirst().orElseThrow();
    }

    private static Network network(ServerPlayer owner) {
        return Networks.of(owner.level().getServer()).of(owner);
    }

    /** A chest with a node, and its screen open. */
    private static NodeMenu open(GameTestHelper helper, ServerPlayer owner) {
        network(owner);
        helper.setBlock(CHEST, Blocks.CHEST);
        Nodes.put(helper.getLevel(), new Node(helper.absolutePos(CHEST), Direction.NORTH, Blocks.CHEST, Node.DEFAULT_COLOUR, owner.getUUID(), Map.of()));
        return look(helper, owner);
    }

    private static NodeMenu look(GameTestHelper helper, ServerPlayer player) {
        NodeMenus.open(player, node(helper));
        helper.assertTrue(player.containerMenu instanceof NodeMenu, "the screen did not open");
        return (NodeMenu) player.containerMenu;
    }

    private static Node node(GameTestHelper helper) {
        return Nodes.at(helper.getLevel(), helper.absolutePos(CHEST), Direction.NORTH);
    }

    private static boolean ask(ServerPlayer player, What what, int channel, int value, String name) {
        return NodeMenus.handle(player, new Ask(player.containerMenu.containerId, what, channel, value, name));
    }

    private static boolean ask(ServerPlayer player, What what, int channel, int value) {
        return ask(player, what, channel, value, "");
    }

    private static Channel channel(ServerPlayer owner, String name, Kind kind) {
        return Networks.of(owner.level().getServer()).addChannel(network(owner), name, DyeColor.RED, kind);
    }

    private static void good(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        NodeMenu menu = open(helper, player);
        Network network = network(player);
        helper.assertTrue(ask(player, What.CREATE, 0, Kind.FLUID.ordinal(), "  Lava\u00a7c\n "), "create");
        Channel made = network.channels().iterator().next();
        helper.assertTrue(made.kind() == Kind.FLUID && !made.name().contains("\u00a7") && made.name().startsWith("Lava"), "made " + made);
        int id = made.id();
        helper.assertTrue(menu.changes().made() == id, "whoever made it is told which one it is");
        helper.assertTrue(ask(player, What.RENAME, id, 0, "x".repeat(90)) && network.channel(id).name().length() == Channel.MAX_NAME, "a long name is cut");
        helper.assertTrue(ask(player, What.RENAME, id, 0, "Ores") && ask(player, What.COLOUR, id, DyeColor.LIME.getId()) && ask(player, What.KIND, id, Kind.ITEM.ordinal()), "edit");
        helper.assertTrue(network.channel(id).equals(new Channel(id, "Ores", DyeColor.LIME, Kind.ITEM)), "edited to " + network.channel(id));
        ask(player, What.PRIORITY, id, 1);
        helper.assertTrue(!ask(player, What.MODE, id, Mode.INSERT.ordinal()) && !ask(player, What.CONNECT, id, 0) && !node(helper).active()
                && network.nodes().values().stream().noneMatch(on -> on.contains(id)), "on the channel without a click on Connect");
        ask(player, What.PRIORITY, id, -1);
        helper.assertTrue(ask(player, What.CONNECT, id, Mode.INSERT.ordinal()) && !ask(player, What.CONNECT, id, Mode.BOTH.ordinal()) && !ask(player, What.MODE, id, 0)
                && ask(player, What.MODE, id, Mode.BOTH.ordinal()) && node(helper).link(id).mode() == Mode.BOTH, "connected, then changed");
        helper.assertTrue(ask(player, What.CONNECT, id, 0) && !node(helper).active(), "disconnect");
        helper.assertTrue(ask(player, What.CONNECT, id, Mode.EXTRACT.ordinal()), "mode");
        helper.assertTrue(node(helper).link(id).mode() == Mode.EXTRACT && network.nodes().values().stream().anyMatch(on -> on.contains(id)), "Connect connects");
        ask(player, What.PRIORITY, id, Integer.MAX_VALUE);
        ask(player, What.PRIORITY, id, 1);
        ask(player, What.PRIORITY, id, -3);
        helper.assertTrue(node(helper).link(id).priority() == 8, "one step is 10 at most, priority " + node(helper).link(id).priority());
        helper.assertTrue(ask(player, What.ONLY, id, 0) && !node(helper).link(id).only(), "all but");
        menu.broadcastChanges();
        helper.assertTrue(menu.count(id).nodes() == 1 && menu.count(id).unloaded() == 0, "count " + menu.count(id));
        helper.assertTrue(ask(player, What.DELETE, id, 0) && network.channels().isEmpty(), "delete");
        helper.assertTrue(menu.changes().gone().equals(List.of(id)) && menu.channels().isEmpty(), "the client hears of it");
        Tests.remove(player);
        helper.succeed();
    }

    private static void bad(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        NodeMenu menu = open(helper, player);
        Network network = network(player);
        int items = channel(player, "Items", Kind.ITEM).id(), energy = channel(player, "Energy", Kind.ENERGY).id();
        List<Channel> channels = List.copyOf(network.channels());
        Node node = node(helper);
        menu.setCarried(new ItemStack(Items.DIAMOND, 3));
        What[] all = What.values();
        for (What what : all) {
            menu.broadcastChanges(); // a new tick
            for (int channel : new int[] {-1, 0, 999, Integer.MIN_VALUE}) if (what != What.CREATE) helper.assertTrue(!ask(player, what, channel, 1, "Name"), what + " on channel " + channel);
            if (what == What.DELETE || what == What.PRIORITY || what == What.RENAME) continue; // the number means nothing or is held in bounds
            for (int value : new int[] {-1, 99, Integer.MAX_VALUE, Integer.MIN_VALUE}) helper.assertTrue(!ask(player, what, items, value, "Name"), what + " with " + value);
        }
        menu.broadcastChanges();
        for (String name : new String[] {"", "   ", "\n\u00a7"}) {
            helper.assertTrue(!ask(player, What.RENAME, items, 0, name) && !ask(player, What.CREATE, 0, 0, name), "an empty name was taken");
        }
        helper.assertTrue(!ask(player, What.PICTURE, energy, 0) && !ask(player, What.ONLY, energy, 0), "energy has no filter");
        helper.assertTrue(!NodeMenus.handle(player, new Ask(menu.containerId + 1, What.DELETE, items, 0, "")), "another screen");
        player.setGameMode(GameType.SPECTATOR);
        helper.assertTrue(!ask(player, What.DELETE, items, 0), "a spectator");
        player.setGameMode(GameType.SURVIVAL);
        helper.assertTrue(channels.equals(List.copyOf(network.channels())) && node(helper) == node, "something changed");

        menu.broadcastChanges();
        int done = 0;
        for (int i = 0; i < 100; i++) if (ask(player, What.PRIORITY, items, i % 2 * 2 - 1)) done++;
        helper.assertTrue(done == NodeMenu.MOST_ASKS, done + " requests in one tick");
        while (network.channels().size() < Network.MAX_CHANNELS) channel(player, "More", Kind.ITEM);
        menu.broadcastChanges();
        helper.assertTrue(!ask(player, What.CREATE, 0, 0, "Too many") && network.channels().size() == Network.MAX_CHANNELS, "more channels than allowed");
        menu.setCarried(ItemStack.EMPTY);
        Tests.remove(player);
        helper.succeed();
    }

    private static void strangers(GameTestHelper helper) {
        ServerPlayer owner = Tests.player(helper, new BlockPos(4, 0, 4)), stranger = Tests.player(helper, new BlockPos(5, 0, 4), "node-stranger");
        NodeMenu menu = open(helper, owner);
        int id = channel(owner, "Items", Kind.ITEM).id();
        look(helper, stranger); // as if they had got past the check in front of it
        helper.assertTrue(!stranger.containerMenu.stillValid(stranger), "the screen stays open for a stranger");
        for (What what : What.values()) helper.assertTrue(!ask(stranger, what, id, 1, "Mine"), "a stranger did " + what);
        stranger.closeContainer();
        helper.assertTrue(!NodeMenus.handle(stranger, new Ask(menu.containerId, What.DELETE, id, 0, "")), "without any screen");
        helper.assertTrue(menu.stillValid(owner), "the owner may");
        owner.snapTo(owner.getX(), owner.getY() + 40, owner.getZ());
        helper.assertTrue(!menu.stillValid(owner) && !ask(owner, What.CONNECT, id, 1) && !ask(owner, What.DELETE, id, 0), "from 40 blocks away");
        helper.assertTrue(network(owner).channel(id).name().equals("Items") && !node(helper).active(), "something changed");
        Tests.remove(owner);
        Tests.remove(stranger);
        helper.succeed();
    }

    private static void gone(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        NodeMenu menu = open(helper, player);
        int id = channel(player, "Items", Kind.ITEM).id();
        Node node = Nodes.remove(helper.getLevel(), helper.absolutePos(CHEST), Direction.NORTH);
        helper.assertTrue(!menu.stillValid(player) && !ask(player, What.CONNECT, id, 1) && !ask(player, What.DELETE, id, 0) && node(helper) == null, "node gone");
        menu.broadcastChanges(); // must not fail either
        Nodes.put(helper.getLevel(), new Node(node.pos(), node.face(), node.host(), node.colour(), UUID.randomUUID(), Map.of()));
        helper.assertTrue(!menu.stillValid(player) && !ask(player, What.CONNECT, id, 1), "a node of somebody else at the same place");
        Nodes.put(helper.getLevel(), node);
        helper.assertTrue(menu.stillValid(player), "back again");
        helper.setBlock(CHEST, Blocks.STONE);
        helper.assertTrue(!menu.stillValid(player) && !ask(player, What.CONNECT, id, 1), "host gone");
        Nodes.remove(helper.getLevel(), helper.absolutePos(CHEST), Direction.NORTH);
        Tests.remove(player);
        helper.succeed();
    }

    private static int count(ServerPlayer player) {
        return player.getInventory().getNonEquipmentItems().stream().mapToInt(ItemStack::getCount).sum() + player.containerMenu.getCarried().getCount();
    }

    private static void filter(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        NodeMenu menu = open(helper, player);
        int items = channel(player, "Items", Kind.ITEM).id(), fluid = channel(player, "Fluid", Kind.FLUID).id();
        ItemStack named = new ItemStack(Items.IRON_SWORD);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Cheese knife"));
        ItemStack huge = new ItemStack(Items.PAPER);
        huge.set(DataComponents.CUSTOM_NAME, Component.literal("x".repeat(5_000)));
        ItemStack[] stacks = {new ItemStack(Items.DIAMOND, 5), named, new ItemStack(Items.WATER_BUCKET), huge, new ItemStack(Items.DIAMOND, 7)};
        for (int i = 0; i < stacks.length; i++) player.getInventory().setItem(9 + i, stacks[i].copy()); // slots 0 to 4 of the menu
        menu.setCarried(new ItemStack(Items.EMERALD, 4));
        int before = count(player);

        helper.assertTrue(ask(player, What.PICTURE, items, 8), "a picture");
        ItemStackTemplate picture = node(helper).link(items).filter().get(8).orElseThrow();
        helper.assertTrue(picture.count() == 1 && picture.create().is(Items.EMERALD) && menu.getCarried().getCount() == 4, "one emerald shown, four in the hand");
        for (int slot = 0; slot < stacks.length; slot++) helper.assertTrue(ask(player, What.PICTURE_OF, items, slot) == slot < 3, "shift and click on " + slot); // huge is too big, diamond is there already
        List<Optional<ItemStackTemplate>> shown = node(helper).link(items).filter();
        helper.assertTrue(shown.get(0).orElseThrow().create().is(Items.DIAMOND) && ItemStack.isSameItemSameComponents(shown.get(1).orElseThrow().create(), named) && shown.get(3).isEmpty(), "shown " + shown);
        helper.assertTrue(!ask(player, What.PICTURE_OF, fluid, 0) && ask(player, What.PICTURE_OF, fluid, 2) && !ask(player, What.PICTURE, fluid, 1), "only what holds a fluid");
        helper.assertTrue(count(player) == before, "items changed: " + before + " to " + count(player));

        // What a client may send for real slots. Vanilla refuses all other numbers before the menu sees them.
        for (ContainerInput input : ContainerInput.values()) {
            if (input == ContainerInput.THROW) continue; // that one is meant to drop
            for (int slot = 0; slot < menu.slots.size(); slot++) for (int button = 0; button < 2; button++) menu.clicked(slot, button, input, player);
        }
        helper.assertTrue(count(player) == before, "after all clicks: " + before + " to " + count(player));
        helper.assertTrue(node(helper).link(items).filter().equals(shown), "clicks changed the filter");
        menu.setCarried(ItemStack.EMPTY);
        menu.broadcastChanges();
        helper.assertTrue(ask(player, What.PICTURE, items, 8) && node(helper).link(items).filter().get(8).isEmpty(), "an empty hand clears");
        Tests.remove(player);
        helper.succeed();
    }

    /** The client's side of a screen, fed with what really goes over the wire. */
    private static void hear(GameTestHelper helper, NodeMenu client, NodeMenu server) {
        Update update = server.changes();
        if (update == null) return;
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        Update.CODEC.encode(wire, update);
        client.apply(Update.CODEC.decode(wire));
        wire.release();
    }

    private static void two(GameTestHelper helper) {
        ServerPlayer owner = Tests.player(helper, new BlockPos(4, 0, 4), "node-owner"), friend = Tests.player(helper, new BlockPos(5, 0, 4), "node-friend");
        Scoreboard scoreboard = helper.getLevel().getScoreboard();
        PlayerTeam team = scoreboard.addPlayerTeam("node-team");
        scoreboard.addPlayerToTeam("node-owner", team);
        scoreboard.addPlayerToTeam("node-friend", team);
        NodeMenu first = open(helper, owner), second = look(helper, friend);
        NodeMenu here = new NodeMenu(1, owner.getInventory()), there = new NodeMenu(1, friend.getInventory());
        helper.assertTrue(second.stillValid(friend), "a friend may");
        helper.assertTrue(first.changes() == null && second.changes() == null, "nothing new, but something was sent");
        ask(friend, What.CREATE, 0, Kind.ITEM.ordinal(), "Shared");
        int id = network(owner).channels().iterator().next().id();
        ask(owner, What.CONNECT, id, Mode.BOTH.ordinal());
        friend.containerMenu.setCarried(new ItemStack(Items.DIAMOND));
        ask(friend, What.PICTURE, id, 4);
        hear(helper, here, first);
        hear(helper, there, second);
        for (NodeMenu client : List.of(here, there)) {
            Link link = client.link(id);
            helper.assertTrue(client.channel(id).equals(network(owner).channel(id)) && link.equals(node(helper).link(id)) && link.mode() == Mode.BOTH && link.filter().get(4).isPresent()
                    && client.count(id).nodes() == 1 && client.owner().equals("node-owner"), "one of them sees " + link + ", count " + client.count(id));
        }
        helper.assertTrue(here.takeMade() == 0 && there.takeMade() == id, "only the friend made it");
        ask(owner, What.DELETE, id, 0);
        hear(helper, there, second);
        helper.assertTrue(there.channels().isEmpty(), "the friend still sees it");
        helper.assertTrue(second.changes() == null, "sent twice");
        scoreboard.removePlayerTeam(team);
        helper.assertTrue(!second.stillValid(friend) && !ask(friend, What.CREATE, 0, 0, "Late"), "out of the team, still allowed");
        friend.containerMenu.setCarried(ItemStack.EMPTY);
        Tests.remove(owner);
        Tests.remove(friend);
        helper.succeed();
    }

    private NodeMenuTests() {}
}
