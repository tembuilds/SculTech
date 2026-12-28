package dev.scultech.gametest;

import com.mojang.authlib.GameProfile;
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
import dev.scultech.logistics.NodeMenus.What;
import dev.scultech.logistics.NodePos;
import dev.scultech.logistics.NodeThings;
import dev.scultech.logistics.Nodes;
import dev.scultech.registry.ModAttachments;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.HashedStack;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;

/** Hostile clients, broken saves and big numbers. */
final class ServerAttackTests {
    private static final BlockPos CHEST = new BlockPos(4, 0, 6);

    static void add(Tests tests) {
        tests.test("attack_dead_channels_do_not_pile_up", 40, ServerAttackTests::deadChannels);
        tests.test("attack_picture_that_cannot_be_saved", 40, ServerAttackTests::unsaveable);
        tests.test("attack_chunk_reload", 20_000, ServerAttackTests::reload); // ticks are short here and the disk may be slow
        tests.test("attack_picture_of_a_missing_mod", 40, ServerAttackTests::missingPicture);
        tests.test("attack_index_of_two_owners", 80, ServerAttackTests::twoOwners);
        tests.test("attack_owner_renamed", 40, ServerAttackTests::renamed);
        tests.test("attack_owner_after_lost_data", 40, ServerAttackTests::nameLost);
        tests.test("attack_more_asks_by_clicking", 40, ServerAttackTests::clicking);
        tests.test("attack_ids_after_lost_or_old_data", 40, ServerAttackTests::ids);
        tests.test("attack_shulker_full_of_books", 40, ServerAttackTests::books);
        tests.test("attack_emoji_at_the_end", 40, ServerAttackTests::emoji);
        tests.test("attack_many_nodes", 200, ServerAttackTests::many);
        tests.test("attack_deleted_channel_goes_dark", 40, ServerAttackTests::dark);
        tests.test("attack_dead_or_elsewhere", 40, ServerAttackTests::deadOrElsewhere);
        tests.test("attack_saved_data_on_disk", 40, ServerAttackTests::onDisk);
    }

    // ---- helpers

    private static Networks networks(GameTestHelper helper) {
        return Networks.of(helper.getLevel().getServer());
    }

    private static Node put(ServerLevel level, BlockPos pos, Direction face, Block host, UUID owner, Map<Integer, Link> links) {
        Node node = new Node(pos, face, host, Node.DEFAULT_COLOUR, owner, links);
        Nodes.put(level, node);
        return node;
    }

    private static NodeMenu open(GameTestHelper helper, ServerPlayer owner) {
        networks(helper).of(owner);
        helper.setBlock(CHEST, Blocks.CHEST);
        put(helper.getLevel(), helper.absolutePos(CHEST), Direction.NORTH, Blocks.CHEST, owner.getUUID(), Map.of());
        NodeMenus.open(owner, node(helper));
        return (NodeMenu) owner.containerMenu;
    }

    private static Node node(GameTestHelper helper) {
        return Nodes.at(helper.getLevel(), helper.absolutePos(CHEST), Direction.NORTH);
    }

    private static boolean ask(ServerPlayer player, What what, int channel, int value, String name) {
        return NodeMenus.handle(player, new Ask(player.containerMenu.containerId, what, channel, value, name));
    }

    private static RegistryOps<Tag> ops(GameTestHelper helper) {
        return helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
    }

    private static Optional<ItemStackTemplate> picture(ItemStack stack) {
        return Optional.of(ItemStackTemplate.fromNonEmptyStack(stack, 1));
    }

    private static CompoundTag nodesOf(CompoundTag chunk) {
        return chunk.getCompoundOrEmpty("neoforge:attachments").getCompoundOrEmpty("scultech:sculk_nodes");
    }

    // ---- tests

    /** Every channel leaves its pictures in the node. A client that makes and deletes channels must not fill the chunk with them. */
    private static void deadChannels(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        NodeMenu menu = open(helper, player);
        menu.setCarried(new ItemStack(Items.DIAMOND));
        for (int i = 0; i < 300; i++) {
            ask(player, What.CREATE, 0, 0, "x");
            int id = networks(helper).get(player.getUUID()).channels().iterator().next().id();
            helper.assertTrue(ask(player, What.PICTURE, id, 0, ""), "no picture");
            ask(player, What.DELETE, id, 0, "");
            menu.broadcastChanges();
        }
        int left = node(helper).links().size();
        menu.setCarried(ItemStack.EMPTY);
        Tests.remove(player);
        helper.assertTrue(left <= 1, "the node remembers " + left + " deleted channels");
        helper.succeed();
    }

    private static void unsaveable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack odd = new ItemStack(Items.STICK);
        odd.set(DataComponents.MAX_STACK_SIZE, 1_000); // goes over the wire, but not into a save
        UUID owner = UUID.randomUUID();
        BlockPos pos = helper.absolutePos(CHEST);
        LevelChunk chunk = level.getChunkAt(pos);
        put(level, pos, Direction.UP, Blocks.CHEST, owner, Map.of(1, Link.OFF.withMode(Mode.EXTRACT).withFilter(0, picture(odd)).withFilter(1, picture(new ItemStack(Items.APPLE)))));
        put(level, pos, Direction.DOWN, Blocks.CHEST, owner, Map.of());
        CompoundTag tag = null;
        String problem = "";
        try {
            tag = chunk.writeAttachmentsToNBT(level.registryAccess());
        } catch (RuntimeException e) {
            problem = e.toString();
        }
        for (Direction face : List.of(Direction.UP, Direction.DOWN)) Nodes.remove(level, pos, face);
        helper.assertTrue(NodeMenu.refuses(Kind.ITEM, odd, level.registryAccess()) != null && NodeMenu.refuses(Kind.ITEM, new ItemStack(Items.STICK), level.registryAccess()) == null, "taken as a picture");
        helper.assertTrue(tag != null, "nothing of this chunk is saved: " + problem);
        ChunkNodes loaded = ChunkNodes.CODEC.codec().parse(ops(helper), tag.getCompoundOrEmpty("scultech:sculk_nodes")).getOrThrow();
        helper.assertTrue(loaded.get(pos, Direction.DOWN) != null && loaded.get(pos, Direction.UP).link(1).filter().get(1).isPresent(), "lost: " + tag);
        helper.succeed();
    }

    private static void hostModGone(CompoundTag chunk) {
        ListTag nodes = nodesOf(chunk).getListOrEmpty("nodes");
        for (Tag node : nodes) if (((CompoundTag) node).getStringOr("host", "").equals("minecraft:barrel")) ((CompoundTag) node).putString("host", "gone:machine");
        // What the game makes of a block it does not know
        for (Tag section : chunk.getListOrEmpty("sections")) {
            ListTag palette = ((CompoundTag) section).getCompoundOrEmpty("block_states").getListOrEmpty("palette");
            palette.replaceAll(state -> state.equals(StringTag.valueOf("minecraft:barrel")) ? StringTag.valueOf("gone:machine") : state);
        }
        chunk.put("block_entities", new ListTag());
    }

    /** Through the real region file: the chunk goes away and comes back, and in between the mod of one of the hosts was removed. */
    private static void reload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos here = helper.absolutePos(CHEST);
        ChunkPos at = new ChunkPos((here.getX() >> 4) + 40, here.getZ() >> 4); // no other test and no player near it
        level.setChunkForced(at.x(), at.z(), true);
        BlockPos chest = at.getMiddleBlockPosition(80), barrel = chest.above(3);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        level.setBlock(barrel, Blocks.BARREL.defaultBlockState(), 3);
        BlockPos.betweenClosed(barrel.offset(-2, -1, -2), barrel.offset(2, -1, 2)).forEach(floor -> level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3));
        UUID owner = UUID.randomUUID();
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MENDING), 1);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("K\u00e4se \ud83d\udc80"));
        Node full = put(level, chest, Direction.UP, Blocks.CHEST, owner, Map.of(
                7, Link.OFF.withMode(Mode.BOTH).withPriority(-99).withOnly(false).withFilter(3, picture(book)).withFilter(8, picture(sword)), 9, Link.OFF.withPriority(4)));
        put(level, barrel, Direction.WEST, Blocks.BARREL, owner, Map.of(7, Link.OFF.withMode(Mode.INSERT)));
        level.setChunkForced(at.x(), at.z(), false);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.getChunkSource().getChunkNow(at.x(), at.z()) == null, "still loaded"))
                .thenWaitUntil(() -> helper.assertTrue(level.getChunkSource().chunkMap.read(at).join().isPresent(), "not on the disk yet"))
                .thenExecute(() -> {
                    var map = level.getChunkSource().chunkMap;
                    CompoundTag saved = map.read(at).join().orElseThrow();
                    helper.assertTrue(nodesOf(saved).getListOrEmpty("nodes").size() == 2, "saved " + nodesOf(saved));
                    hostModGone(saved);
                    map.write(at, saved).join();
                    level.setChunkForced(at.x(), at.z(), true);
                    helper.assertTrue(full.equals(Nodes.at(level, chest, Direction.UP)), "came back as " + Nodes.at(level, chest, Direction.UP));
                })
                .thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(barrel), "not ticking yet")) // before that no entity in it is seen
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(full.equals(Nodes.at(level, chest, Direction.UP)), "fell off its own chest");
                    int nodes = networks(helper).get(owner).nodes().size(), items = level.getEntitiesOfClass(ItemEntity.class, new AABB(barrel).inflate(8, 90, 8),
                            item -> item.getItem().is(NodeThings.SCULK_NODE)).size();
                    boolean there = Nodes.at(level, barrel, Direction.WEST) != null;
                    level.setChunkForced(at.x(), at.z(), false);
                    helper.assertTrue(!there && nodes == 1, "node on the lost block " + there + ", nodes in the index " + nodes + ", block " + level.getBlockState(barrel));
                    helper.assertTrue(items == 1, items + " items for the node whose host is gone");
                })
                .thenSucceed();
    }

    /** "Only these" must not become "everything", or "every sword", because a mod was removed. */
    private static void missingPicture(GameTestHelper helper) {
        ItemStack named = new ItemStack(Items.IRON_SWORD);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        Link link = Link.OFF.withMode(Mode.EXTRACT).withFilter(2, picture(named));
        CompoundTag tag = (CompoundTag) Link.CODEC.encodeStart(ops(helper), link).getOrThrow();
        helper.assertTrue(link.equals(Link.CODEC.parse(ops(helper), tag).getOrThrow()), "changed by saving");
        CompoundTag noItem = tag.copy(), noComponent = tag.copy();
        ((CompoundTag) noItem.getListOrEmpty("filter").get(0)).getCompoundOrEmpty("item").putString("id", "gone:thing");
        CompoundTag components = ((CompoundTag) noComponent.getListOrEmpty("filter").get(0)).getCompoundOrEmpty("item").getCompoundOrEmpty("components");
        components.remove("minecraft:custom_name");
        components.put("gone:mark", StringTag.valueOf("x"));
        for (CompoundTag broken : List.of(noItem, noComponent)) {
            Link loaded = Link.CODEC.parse(ops(helper), broken).getOrThrow();
            helper.assertTrue(loaded.mode() == Mode.OFF || loaded.filter().get(2).equals(link.filter().get(2)), "takes everything now: " + loaded);
        }
        Link two = Link.CODEC.parse(ops(helper), Link.CODEC.encodeStart(ops(helper), link.withFilter(3, picture(new ItemStack(Items.APPLE)))).getOrThrow()).getOrThrow();
        helper.assertTrue(two.mode() == Mode.EXTRACT, "switched off without a reason");
        helper.succeed();
    }

    /** After a crash the index may still name the owner of a node that was there before. */
    private static void twoOwners(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos theirs = helper.absolutePos(new BlockPos(2, 0, 2)), mine = theirs.above(3);
        LevelChunk chunk = level.getChunkAt(theirs);
        level.setBlock(theirs, Blocks.BARREL.defaultBlockState(), 3);
        level.setBlock(mine, Blocks.BARREL.defaultBlockState(), 3);
        ServerPlayer thief = Tests.player(helper, new BlockPos(4, 0, 4));
        Networks networks = networks(helper);
        Network network = networks.of(thief);
        int id = networks.addChannel(network, "Items", DyeColor.RED, Kind.ITEM).id();
        Map<Integer, Link> out = Map.of(id, Link.OFF.withMode(Mode.EXTRACT));
        put(level, theirs, Direction.UP, Blocks.BARREL, thief.getUUID(), out);
        put(level, mine, Direction.UP, Blocks.BARREL, thief.getUUID(), Map.of(id, Link.OFF.withMode(Mode.INSERT)));
        ((BaseContainerBlockEntity) level.getBlockEntity(theirs)).setItem(0, new ItemStack(Items.DIAMOND, 64));
        // The chunk on the disk is newer than the index.
        CompoundTag tag = (CompoundTag) ChunkNodes.CODEC.codec().encodeStart(ops(helper), chunk.getData(ModAttachments.NODES)).getOrThrow();
        UUID owner = UUID.randomUUID();
        for (Tag one : tag.getListOrEmpty("nodes")) {
            if (ChunkNodes.CODEC.codec().parse(ops(helper), wrap(one)).getOrThrow().get(theirs, Direction.UP) != null)
                ((CompoundTag) one).store("owner", net.minecraft.core.UUIDUtil.CODEC, owner);
        }
        chunk.setData(ModAttachments.NODES, ChunkNodes.CODEC.codec().parse(ops(helper), tag).getOrThrow());
        NeoForge.EVENT_BUS.post(new ChunkEvent.Load(chunk, false));
        helper.runAfterDelay(30, () -> {
            int stolen = ((BaseContainerBlockEntity) level.getBlockEntity(mine)).getItem(0).getCount();
            int nodes = network.nodes().size();
            Tests.remove(thief);
            helper.assertTrue(Nodes.at(level, theirs, Direction.UP).owner().equals(owner), "the test is wrong");
            helper.assertTrue(stolen == 0 && nodes == 1, stolen + " diamonds went into the network of somebody else, which has " + nodes + " nodes");
            helper.succeed();
        });
    }

    private static CompoundTag wrap(Tag node) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        list.add(node.copy());
        tag.put("nodes", list);
        return tag;
    }

    private static void renamed(GameTestHelper helper) {
        ServerPlayer owner = Tests.player(helper, new BlockPos(4, 0, 4), "attack-old");
        ServerPlayer friend = Tests.player(helper, new BlockPos(5, 0, 4), "attack-friend");
        Networks networks = networks(helper);
        networks.of(owner);
        Scoreboard scoreboard = helper.getLevel().getScoreboard();
        PlayerTeam team = scoreboard.addPlayerTeam("attack-team");
        scoreboard.addPlayerToTeam("attack-old", team);
        scoreboard.addPlayerToTeam("attack-friend", team);
        helper.assertTrue(networks.mayUse(friend, owner.getUUID()), "a friend may");
        Tests.remove(owner);
        ServerPlayer back = login(helper, new GameProfile(owner.getUUID(), "attack-new")); // renamed, and in no team any more
        boolean may = networks.mayUse(friend, owner.getUUID());
        String name = networks.get(owner.getUUID()).ownerName();
        Tests.remove(back);
        Tests.remove(friend);
        scoreboard.removePlayerTeam(team);
        helper.assertTrue(!may && name.equals("attack-new"), "the team of the old name still gets in, the owner is called " + name);
        helper.succeed();
    }

    private static ServerPlayer login(GameTestHelper helper, GameProfile profile) {
        ServerLevel level = helper.getLevel();
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    /** The saved networks are gone, the nodes are not. */
    private static void nameLost(GameTestHelper helper) {
        ServerPlayer owner = Tests.player(helper, new BlockPos(4, 0, 4), "attack-lost");
        helper.setBlock(CHEST, Blocks.CHEST);
        put(helper.getLevel(), helper.absolutePos(CHEST), Direction.NORTH, Blocks.CHEST, owner.getUUID(), Map.of(5, Link.OFF.withMode(Mode.BOTH)));
        ItemStack wrench = new ItemStack(NodeThings.RESONATOR.get());
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, wrench);
        BlockPos pos = helper.absolutePos(CHEST);
        owner.gameMode.useItemOn(owner, helper.getLevel(), wrench, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        boolean open = owner.containerMenu instanceof NodeMenu;
        String name = networks(helper).get(owner.getUUID()).ownerName();
        Tests.remove(owner);
        helper.assertTrue(open && name.equals("attack-lost"), "open " + open + ", the owner is called '" + name + "'");
        helper.succeed();
    }

    /** A click on the inventory makes the game send changes. That is not a new tick. */
    private static void clicking(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        NodeMenu menu = open(helper, player);
        int id = networks(helper).addChannel(networks(helper).of(player), "Items", DyeColor.RED, Kind.ITEM).id(), done = 0;
        for (int i = 0; i < 200; i++) {
            if (ask(player, What.CONNECT, id, i % 2, "") || ask(player, What.CONNECT, id, 1 - i % 2, "")) done++;
            if (i % 10 == 9) player.connection.handleContainerClick(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(), (short) 0, (byte) 0, ContainerInput.PICKUP,
                    Int2ObjectMaps.emptyMap(), HashedStack.EMPTY));
        }
        menu.broadcastChanges();
        boolean later = ask(player, What.PRIORITY, id, 1, "");
        Tests.remove(player);
        helper.assertTrue(done <= NodeMenu.MOST_ASKS && later, done + " requests in one tick, and in the next one " + later);
        helper.succeed();
    }

    /** Nodes that are not loaded still know numbers of channels. A new channel must not get one of them. */
    private static void ids(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        Networks before = Networks.CODEC.parse(ops(helper), empty()).getOrThrow();
        Tag old = null;
        List<Integer> known = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            if (i == 4) old = Networks.CODEC.encodeStart(ops(helper), before).getOrThrow();
            known.add(before.addChannel(before.of(player), "x", DyeColor.RED, Kind.ITEM).id());
        }
        Networks lost = Networks.CODEC.parse(ops(helper), empty()).getOrThrow(), older = Networks.CODEC.parse(ops(helper), old).getOrThrow();
        for (Networks after : List.of(lost, older)) {
            for (int i = 0; i < 8; i++) {
                int id = after.addChannel(after.of(player), "y", DyeColor.RED, Kind.ITEM).id();
                helper.assertTrue(!known.contains(id), (after == lost ? "networks lost" : "networks older than the chunks") + ": number " + id + " is used again, known are " + known);
            }
        }
        Tests.remove(player);
        helper.succeed();
    }

    private static CompoundTag empty() {
        CompoundTag tag = new CompoundTag();
        tag.put("networks", new ListTag());
        return tag;
    }

    private static void books(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        NodeMenu menu = open(helper, player);
        int id = networks(helper).addChannel(networks(helper).of(player), "Items", DyeColor.RED, Kind.ITEM).id();
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = 0; i < 100; i++) pages.add(Filterable.passThrough(Component.literal("\u4e00".repeat(1_024))));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("x"), "x", 0, pages, true));
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(java.util.Collections.nCopies(27, book)));
        player.getInventory().setItem(9, box);
        long began = System.nanoTime();
        for (int i = 0; i < NodeMenu.MOST_ASKS; i++) helper.assertTrue(!ask(player, What.PICTURE_OF, id, 0, ""), "a box full of books was taken");
        long ms = (System.nanoTime() - began) / 1_000_000;
        player.getInventory().setItem(9, ItemStack.EMPTY);
        Tests.remove(player);
        helper.assertTrue(ms < 100, "one client can keep the server busy for " + ms + " ms per tick");
        helper.succeed();
    }

    private static void emoji(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        Networks networks = networks(helper);
        Channel channel = networks.addChannel(networks.of(player), "x".repeat(Channel.MAX_NAME - 1) + "\ud83d\udc80", DyeColor.RED, Kind.ITEM);
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        Channel.STREAM_CODEC.encode(wire, channel);
        Channel there = Channel.STREAM_CODEC.decode(wire);
        wire.release();
        Tests.remove(player);
        helper.assertTrue(channel.equals(there), "here '" + channel.name() + "', on the client '" + there.name() + "'");
        helper.succeed();
    }

    /** Very many hosts go in one tick, while somebody looks: one item each, nothing left in the index. */
    private static void many(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        UUID owner = UUID.randomUUID();
        List<BlockPos> hosts = new ArrayList<>();
        BlockPos.betweenClosed(0, 0, 0, 8, 5, 8).forEach(pos -> hosts.add(helper.absolutePos(pos)));
        for (BlockPos pos : hosts) {
            level.setBlock(pos, Blocks.BARREL.defaultBlockState(), 2);
            put(level, pos, Direction.UP, Blocks.BARREL, owner, Map.of(1, Link.OFF.withMode(Mode.INSERT)));
        }
        Network network = networks(helper).get(owner);
        helper.assertTrue(network.nodes().size() == hosts.size(), "index " + network.nodes().size());
        helper.runAfterDelay(5, () -> {
            for (BlockPos pos : hosts) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        });
        helper.runAfterDelay(6, () -> {
            List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1), item -> item.getItem().is(NodeThings.SCULK_NODE));
            int count = items.stream().mapToInt(item -> item.getItem().getCount()).sum();
            items.forEach(ItemEntity::discard);
            Tests.remove(player);
            helper.assertTrue(network.nodes().isEmpty() && count == hosts.size(), "left " + network.nodes().size() + ", items " + count);
            helper.succeed();
        });
    }

    /** What everybody sees: a node without any channel left must not glow. */
    private static void dark(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        open(helper, player);
        int id = networks(helper).addChannel(networks(helper).of(player), "Items", DyeColor.RED, Kind.ITEM).id();
        BlockPos other = helper.absolutePos(new BlockPos(2, 0, 2));
        helper.getLevel().setBlock(other, Blocks.BARREL.defaultBlockState(), 3);
        put(helper.getLevel(), other, Direction.UP, Blocks.BARREL, player.getUUID(), Map.of(id, Link.OFF.withMode(Mode.INSERT)));
        ask(player, What.CONNECT, id, 1, "");
        helper.assertTrue(node(helper).active(), "the test is wrong");
        ask(player, What.DELETE, id, 0, "");
        boolean here = node(helper).active(), there = Nodes.at(helper.getLevel(), other, Direction.UP).active();
        Tests.remove(player);
        helper.assertTrue(!here && !there, "still looks connected: this node " + here + ", another one " + there);
        helper.succeed();
    }

    private static void deadOrElsewhere(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        NodeMenu menu = open(helper, player);
        int id = networks(helper).addChannel(networks(helper).of(player), "Items", DyeColor.RED, Kind.ITEM).id();
        player.setHealth(0);
        helper.assertTrue(!ask(player, What.DELETE, id, 0, ""), "a dead player");
        player.setHealth(20);
        ServerLevel nether = helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        if (nether != null) {
            player.setServerLevel(nether);
            helper.assertTrue(!menu.stillValid(player) && !ask(player, What.DELETE, id, 0, ""), "from another dimension");
            player.setServerLevel(helper.getLevel());
        }
        helper.assertTrue(ask(player, What.DELETE, id, 0, ""), "alive and here again");
        // Extremes of every field on the wire
        for (int number : new int[] {Integer.MIN_VALUE, -1, 0, Integer.MAX_VALUE}) {
            RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
            for (int i = 0; i < 4; i++) wire.writeVarInt(number);
            wire.writeUtf("\u0000\u00a7k\u202e\ud800".repeat(4));
            NodeMenus.handle(player, Ask.CODEC.decode(wire));
            wire.release();
        }
        for (int what = 0; what < What.values().length; what++) for (int number : new int[] {Integer.MIN_VALUE, Integer.MAX_VALUE}) ask(player, What.values()[what], number, number, "\ud800");
        Tests.remove(player);
        helper.succeed();
    }

    /** Through the file the server really writes. */
    private static void onDisk(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4), "attack-disk");
        Networks networks = networks(helper);
        Network network = networks.of(player);
        for (int i = 0; i < Network.MAX_CHANNELS; i++) networks.addChannel(network, "\ud83d\udc80" + i, DyeColor.byId(i & 15), Kind.values()[i & 3]);
        int first = network.channels().iterator().next().id();
        helper.setBlock(CHEST, Blocks.CHEST);
        Node node = put(helper.getLevel(), helper.absolutePos(CHEST), Direction.NORTH, Blocks.CHEST, player.getUUID(), Map.of(first, Link.OFF.withMode(Mode.BOTH)));
        var server = helper.getLevel().getServer();
        server.getDataStorage().saveAndJoin();
        try (var storage = new net.minecraft.world.level.storage.SavedDataStorage(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATA), server.getFixerUpper(), server.registryAccess())) {
            var type = Networks.class.getDeclaredField("TYPE");
            type.setAccessible(true);
            @SuppressWarnings("unchecked")
            Networks loaded = storage.get((net.minecraft.world.level.saveddata.SavedDataType<Networks>) type.get(null));
            Network read = loaded == null ? null : loaded.get(player.getUUID());
            helper.assertTrue(read != null && List.copyOf(read.channels()).equals(List.copyOf(network.channels())) && read.ownerName().equals("attack-disk")
                    && read.nodes().equals(Map.of(NodePos.of(helper.getLevel(), node.pos(), Direction.NORTH), java.util.Set.of(first))), "the file forgot something");
        } catch (ReflectiveOperationException problem) {
            throw new IllegalStateException(problem);
        }
        Tests.remove(player);
        helper.succeed();
    }

    private ServerAttackTests() {}
}
