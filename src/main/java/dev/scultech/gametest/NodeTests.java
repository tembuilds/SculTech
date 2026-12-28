package dev.scultech.gametest;

import dev.scultech.logistics.Channel;
import dev.scultech.logistics.ChunkNodes;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Network;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodePos;
import dev.scultech.logistics.NodeThings;
import dev.scultech.logistics.Nodes;
import dev.scultech.registry.ModAttachments;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** Nodes on blocks: on, off, and never two items for one. */
final class NodeTests {
    private static final BlockPos HOST = new BlockPos(4, 1, 4);

    static void add(Tests tests) {
        tests.test("nodes_place_and_refuse", 40, NodeTests::place);
        tests.test("nodes_surface", 20, NodeTests::surface);
        tests.test("nodes_view_is_private", 40, NodeTests::view);
        tests.test("nodes_chest_stays_shut", 40, NodeTests::chestStaysShut);
        tests.test("nodes_resonator_and_dye", 40, NodeTests::resonator);
        tests.test("nodes_permission", 40, NodeTests::permission);
        tests.test("nodes_fall_off_broken", 40, helper -> fallsOff(helper, Blocks.CHEST, player -> player.gameMode.destroyBlock(helper.absolutePos(HOST))));
        tests.test("nodes_fall_off_creative", 40, helper -> fallsOff(helper, Blocks.BARREL, player -> {
            player.setGameMode(GameType.CREATIVE);
            player.gameMode.destroyBlock(helper.absolutePos(HOST));
        }));
        tests.test("nodes_fall_off_explosion", 40, helper -> fallsOff(helper, Blocks.CHEST, player -> {
            Vec3 at = Vec3.atCenterOf(helper.absolutePos(HOST.north()));
            helper.getLevel().explode(null, at.x, at.y, at.z, 2F, Level.ExplosionInteraction.BLOCK);
        }));
        tests.test("nodes_fall_off_piston", 40, helper -> fallsOff(helper, Blocks.COMPOSTER, player -> {
            helper.setBlock(HOST.west(), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
            helper.setBlock(HOST.west().below(), Blocks.REDSTONE_BLOCK);
        }));
        tests.test("nodes_fall_off_command", 40, helper -> fallsOff(helper, Blocks.CHEST, player -> {
            BlockPos pos = helper.absolutePos(HOST);
            var server = helper.getLevel().getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    "setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " minecraft:stone");
        }));
        tests.test("nodes_stay_on", 40, NodeTests::stay);
        tests.test("nodes_taken_twice", 40, NodeTests::twice);
        tests.test("nodes_saved", 40, NodeTests::saved);
        tests.test("nodes_wrong_index", 40, NodeTests::wrongIndex);
    }

    // ---- helpers

    private static InteractionResult click(GameTestHelper helper, ServerPlayer player, Direction face, ItemStack hand) {
        player.setItemInHand(InteractionHand.MAIN_HAND, hand);
        BlockPos pos = helper.absolutePos(HOST);
        return player.gameMode.useItemOn(player, helper.getLevel(), hand, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false));
    }

    private static ItemStack nodes(int count) {
        return new ItemStack(NodeThings.SCULK_NODE.get(), count);
    }

    private static Node node(GameTestHelper helper, Direction face) {
        return Nodes.at(helper.getLevel(), helper.absolutePos(HOST), face);
    }

    private static Node placed(GameTestHelper helper, ServerPlayer player, Direction face) {
        click(helper, player, face, nodes(1));
        Node node = node(helper, face);
        helper.assertTrue(node != null, "not placed on " + face);
        return node;
    }

    private static int lying(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1)).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static int carried(ServerPlayer player) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(NodeThings.SCULK_NODE)) count += player.getInventory().getItem(i).getCount();
        return count;
    }

    private static RegistryOps<Tag> ops(GameTestHelper helper) {
        return helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
    }

    // ---- tests

    private static void surface(GameTestHelper helper, net.minecraft.world.level.block.state.BlockState state, Direction face, double x, double y, double z, float wide, float high) {
        BlockPos at = new BlockPos(4, 0, 4);
        helper.setBlock(at, state);
        var surface = dev.scultech.logistics.NodeSurface.of(helper.getLevel(), helper.absolutePos(at), face);
        var where = surface.in(BlockPos.ZERO, face).scale(16);
        float w = surface.x1() - surface.x0(), h = surface.z1() - surface.z0();
        helper.assertTrue(where.distanceTo(new net.minecraft.world.phys.Vec3(x, y, z)) < 0.01 && Math.min(w, h) == Math.min(wide, high) && Math.max(w, h) == Math.max(wide, high),
                state + " " + face + ": at " + where + ", " + w + " x " + h);
    }

    /** Where a node sits, in pixels of the block, and how large the flat piece around it is. The last ones are one block whose shape changes. */
    private static void surface(GameTestHelper helper) {
        var slab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
        var type = net.minecraft.world.level.block.SlabBlock.TYPE;
        surface(helper, Blocks.CHEST.defaultBlockState(), Direction.UP, 8, 14, 8, 14, 14);
        surface(helper, Blocks.CHEST.defaultBlockState(), Direction.EAST, 15, 8, 8, 14, 14);
        surface(helper, Blocks.CHEST.defaultBlockState(), Direction.DOWN, 8, 0, 8, 14, 14);
        surface(helper, Blocks.BARREL.defaultBlockState(), Direction.NORTH, 8, 8, 0, 16, 16);
        surface(helper, slab, Direction.UP, 8, 8, 8, 16, 16);
        surface(helper, slab, Direction.NORTH, 8, 5, 0, 16, 8);
        surface(helper, slab.setValue(type, net.minecraft.world.level.block.state.properties.SlabType.TOP), Direction.WEST, 0, 11, 8, 16, 8);
        surface(helper, slab.setValue(type, net.minecraft.world.level.block.state.properties.SlabType.DOUBLE), Direction.WEST, 0, 8, 8, 16, 16);
        helper.succeed();
    }

    /** The channels and nodes of others are nobody's business, and what is not connected is on no channel. */
    private static void view(GameTestHelper helper) {
        ServerPlayer owner = Tests.player(helper, new BlockPos(4, 0, 4), "view-owner"), stranger = Tests.player(helper, new BlockPos(5, 0, 4), "view-other");
        Networks networks = Networks.of(helper.getLevel().getServer());
        int one = networks.addChannel(networks.of(owner), "One", DyeColor.RED, dev.scultech.logistics.Kind.ITEM).id(), two = networks.addChannel(networks.of(owner), "Two", DyeColor.LIME, dev.scultech.logistics.Kind.ITEM).id();
        var link = dev.scultech.logistics.Link.OFF;
        for (int x = 0; x < 3; x++) {
            BlockPos at = new BlockPos(x * 2, 0, 0);
            helper.setBlock(at, Blocks.BARREL);
            Nodes.put(helper.getLevel(), new Node(helper.absolutePos(at), Direction.UP, Blocks.BARREL, DyeColor.CYAN, owner.getUUID(), x == 0 ? Map.of(one, link.withPriority(5))
                    : x == 1 ? Map.of(one, link.withMode(dev.scultech.logistics.Mode.EXTRACT)) : Map.of(one, link.withMode(dev.scultech.logistics.Mode.INSERT), two, link.withMode(dev.scultech.logistics.Mode.BOTH))));
        }
        var seen = dev.scultech.logistics.NodeSigns.view(owner);
        helper.assertTrue(seen.nodes().size() == 2 && seen.channels().stream().map(channel -> channel.name()).toList().equals(List.of("One", "Two")) && seen.nodes().stream().mapToInt(spot -> spot.channels().size()).sum() == 3, "sees " + seen);
        helper.assertTrue(dev.scultech.logistics.NodeSigns.view(stranger).nodes().isEmpty(), "a stranger sees it");
        var wire = io.netty.buffer.Unpooled.buffer();
        dev.scultech.logistics.NodeSigns.View.CODEC.encode(wire, seen);
        helper.assertTrue(dev.scultech.logistics.NodeSigns.View.CODEC.decode(wire).equals(seen) && !wire.isReadable(), "it survives the wire");
        owner.setPos(owner.position().add(0, 90, 0));
        helper.assertTrue(dev.scultech.logistics.NodeSigns.view(owner).nodes().isEmpty(), "from 90 blocks away");
        Tests.remove(owner);
        Tests.remove(stranger);
        helper.succeed();
    }

    private static void place(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        helper.setBlock(HOST, Blocks.STONE);
        ItemStack stack = nodes(5);
        click(helper, player, Direction.UP, stack);
        helper.assertTrue(node(helper, Direction.UP) == null && stack.getCount() == 5, "a node on stone");
        helper.setBlock(HOST, Blocks.BARREL);
        player.setGameMode(GameType.ADVENTURE);
        click(helper, player, Direction.UP, stack);
        helper.assertTrue(node(helper, Direction.UP) == null && stack.getCount() == 5, "placed in adventure mode");
        player.closeContainer();
        player.setGameMode(GameType.SURVIVAL);
        click(helper, player, Direction.UP, stack);
        Node node = node(helper, Direction.UP);
        helper.assertTrue(node != null && stack.getCount() == 4 && node.owner().equals(player.getUUID()) && !node.active(), "not placed properly");
        Network network = Networks.of(helper.getLevel().getServer()).get(player.getUUID());
        helper.assertTrue(network != null && network.nodes().containsKey(NodePos.of(helper.getLevel(), node.pos(), Direction.UP)), "not in the index");
        click(helper, player, Direction.UP, stack);
        helper.assertTrue(stack.getCount() == 4, "two on one face");
        click(helper, player, Direction.NORTH, stack);
        helper.assertTrue(stack.getCount() == 3 && Nodes.on(helper.getLevel(), node.pos()).size() == 2, "no second face");
        player.setGameMode(GameType.CREATIVE);
        click(helper, player, Direction.SOUTH, stack);
        helper.assertTrue(stack.getCount() == 3 && Nodes.on(helper.getLevel(), node.pos()).size() == 3, "creative uses no item");
        Tests.remove(player);
        helper.succeed();
    }

    private static void chestStaysShut(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        helper.setBlock(HOST, Blocks.CHEST);
        for (int i = 0; i < 2; i++) {
            InteractionResult result = click(helper, player, Direction.NORTH, nodes(2));
            helper.assertTrue(result.consumesAction() && player.containerMenu == player.inventoryMenu, "the chest opened, click " + i);
        }
        click(helper, player, Direction.NORTH, new ItemStack(NodeThings.RESONATOR.get()));
        click(helper, player, Direction.NORTH, new ItemStack(Items.DYE.pick(DyeColor.RED)));
        helper.assertTrue(!(player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu), "the chest opened for the Resonator or dye");
        player.closeContainer();
        click(helper, player, Direction.NORTH, ItemStack.EMPTY);
        helper.assertTrue(player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu, "the chest does not open with an empty hand");
        Tests.remove(player);
        helper.succeed();
    }

    private static void resonator(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        helper.setBlock(HOST, Blocks.BARREL);
        placed(helper, player, Direction.UP);
        ItemStack dye = new ItemStack(Items.DYE.pick(DyeColor.RED), 2);
        click(helper, player, Direction.UP, dye);
        helper.assertTrue(node(helper, Direction.UP).colour() == DyeColor.RED && dye.getCount() == 1, "not dyed");
        click(helper, player, Direction.UP, dye);
        helper.assertTrue(dye.getCount() == 1, "dye wasted on the same colour");
        ItemStack wrench = new ItemStack(NodeThings.RESONATOR.get());
        player.setShiftKeyDown(true);
        click(helper, player, Direction.NORTH, wrench); // the only node, from another side
        helper.assertTrue(node(helper, Direction.UP) == null && carried(player) == 1, "not given back once: " + carried(player));
        placed(helper, player, Direction.UP);
        placed(helper, player, Direction.EAST);
        player.getInventory().clearContent();
        click(helper, player, Direction.NORTH, wrench);
        helper.assertTrue(Nodes.on(helper.getLevel(), helper.absolutePos(HOST)).size() == 2, "which of the two was meant?");
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        click(helper, player, Direction.UP, wrench);
        player.setGameMode(GameType.CREATIVE);
        player.getInventory().clearContent();
        click(helper, player, Direction.EAST, wrench);
        helper.assertTrue(Nodes.on(helper.getLevel(), helper.absolutePos(HOST)).isEmpty() && carried(player) == 0, "creative gets no item");
        helper.assertTrue(lying(helper, NodeThings.SCULK_NODE.get()) == 1, "with a full inventory it has to drop once");
        Tests.remove(player);
        helper.succeed();
    }

    private static void permission(GameTestHelper helper) {
        ServerPlayer owner = Tests.player(helper, new BlockPos(4, 0, 2)), stranger = Tests.player(helper, new BlockPos(2, 0, 2));
        helper.setBlock(HOST, Blocks.BARREL);
        Node node = placed(helper, owner, Direction.UP);
        stranger.setShiftKeyDown(true);
        click(helper, stranger, Direction.UP, new ItemStack(NodeThings.RESONATOR.get()));
        ItemStack dye = new ItemStack(Items.DYE.pick(DyeColor.RED));
        click(helper, stranger, Direction.UP, dye);
        helper.assertTrue(node.equals(node(helper, Direction.UP)) && dye.getCount() == 1 && carried(stranger) == 0, "a stranger changed it");

        // Names decide about teams, and the players of the other tests share one.
        var server = helper.getLevel().getServer();
        ServerPlayer first = named(helper, "node_first"), second = named(helper, "node_second"), third = named(helper, "node_third");
        Networks networks = Networks.of(server);
        networks.of(first);
        Scoreboard scoreboard = helper.getLevel().getScoreboard();
        PlayerTeam team = scoreboard.addPlayerTeam("node_test"), other = scoreboard.addPlayerTeam("node_other");
        helper.assertTrue(networks.mayUse(first, first.getUUID()) && !networks.mayUse(second, first.getUUID()), "without a team");
        scoreboard.addPlayerToTeam("node_first", team);
        scoreboard.addPlayerToTeam("node_second", team);
        scoreboard.addPlayerToTeam("node_third", other);
        boolean right = networks.mayUse(second, first.getUUID()) && !networks.mayUse(third, first.getUUID());
        scoreboard.removePlayerTeam(team);
        scoreboard.removePlayerTeam(other);
        helper.assertTrue(right, "teams");
        Tests.remove(owner);
        Tests.remove(stranger);
        helper.succeed();
    }

    private static ServerPlayer named(GameTestHelper helper, String name) {
        return new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), new com.mojang.authlib.GameProfile(UUID.randomUUID(), name),
                net.minecraft.server.level.ClientInformation.createDefault());
    }

    private static void fallsOff(GameTestHelper helper, Block host, java.util.function.Consumer<ServerPlayer> cause) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        helper.setBlock(HOST, host);
        placed(helper, player, Direction.UP);
        placed(helper, player, Direction.DOWN); // a composter has nothing at its sides
        player.snapTo(player.position().add(0, 0, -20)); // must not pick them up
        cause.accept(player);
        helper.runAfterDelay(10, () -> {
            Tests.remove(player);
            helper.assertTrue(Nodes.on(helper.getLevel(), helper.absolutePos(HOST)).isEmpty(), "still there");
            helper.assertTrue(lying(helper, NodeThings.SCULK_NODE.get()) == 2, "two nodes gave " + lying(helper, NodeThings.SCULK_NODE.get()));
            helper.assertTrue(Networks.of(helper.getLevel().getServer()).get(player.getUUID()).nodes().isEmpty(), "still in the index");
            helper.succeed();
        });
    }

    private static void stay(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        helper.setBlock(HOST, chest);
        placed(helper, player, Direction.UP);
        helper.setBlock(HOST, chest.setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(HOST.relative(ChestBlock.getConnectedDirection(chest.setValue(ChestBlock.TYPE, ChestType.LEFT))), chest.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(node(helper, Direction.UP) != null, "a double chest lost it");
            helper.setBlock(HOST, Blocks.FURNACE);
        });
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(node(helper, Direction.UP) != null && node(helper, Direction.UP).host() == Blocks.FURNACE, "it still fits on the new block");
            helper.setBlock(HOST, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.LIT, true));
        });
        helper.runAfterDelay(9, () -> {
            helper.assertTrue(node(helper, Direction.UP) != null, "a lit furnace lost it");
            helper.assertTrue(lying(helper, NodeThings.SCULK_NODE.get()) == 0, "and an item came out too");
            Tests.remove(player);
            helper.succeed();
        });
    }

    /** By two players and with the block, all in one tick. */
    private static void twice(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        helper.setBlock(HOST, Blocks.BARREL);
        Node node = placed(helper, player, Direction.UP);
        helper.setBlock(HOST, Blocks.AIR);
        player.setShiftKeyDown(true);
        for (int i = 0; i < 2; i++) click(helper, player, Direction.UP, new ItemStack(NodeThings.RESONATOR.get()));
        Nodes.check(helper.getLevel(), node);
        Nodes.check(helper.getLevel(), node);
        helper.runAfterDelay(3, () -> {
            int all = carried(player) + lying(helper, NodeThings.SCULK_NODE.get());
            Tests.remove(player);
            helper.assertTrue(all == 1, "one node gave " + all);
            helper.succeed();
        });
    }

    private static void saved(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        helper.setBlock(HOST, Blocks.BARREL);
        Networks networks = Networks.of(helper.getLevel().getServer());
        Network network = networks.of(player);
        Channel channel = networks.addChannel(network, "Ores", DyeColor.ORANGE, Kind.ITEM);
        Link link = Link.OFF.withMode(Mode.EXTRACT).withPriority(7).withOnly(false).withFilter(4, Optional.of(ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.IRON_ORE))));
        Node node = placed(helper, player, Direction.WEST).withColour(DyeColor.LIME).withLink(channel.id(), link);
        Nodes.put(helper.getLevel(), node);
        LevelChunk chunk = helper.getLevel().getChunkAt(node.pos());
        Tag tag = ChunkNodes.CODEC.codec().encodeStart(ops(helper), chunk.getData(ModAttachments.NODES)).getOrThrow();
        helper.assertTrue(node.equals(ChunkNodes.CODEC.codec().parse(ops(helper), tag).getOrThrow().get(node.pos(), Direction.WEST)), "the chunk forgot something");

        Tag all = Networks.CODEC.encodeStart(ops(helper), networks).getOrThrow();
        Network loaded = Networks.CODEC.parse(ops(helper), all).getOrThrow().get(player.getUUID());
        helper.assertTrue(loaded != null && loaded.ownerName().equals(network.ownerName()) && List.copyOf(loaded.channels()).equals(List.of(channel))
                && loaded.nodes().equals(java.util.Map.of(NodePos.of(helper.getLevel(), node.pos(), Direction.WEST), Set.of(channel.id()))), "the network forgot something");
        Tests.remove(player);
        helper.succeed();
    }

    /** The chunk is right, the index is not. */
    private static void wrongIndex(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        helper.setBlock(HOST, Blocks.BARREL);
        Node node = placed(helper, player, Direction.UP);
        LevelChunk chunk = helper.getLevel().getChunkAt(node.pos());
        CompoundTag tag = (CompoundTag) ChunkNodes.CODEC.codec().encodeStart(ops(helper), chunk.getData(ModAttachments.NODES)).getOrThrow();
        // Only ours: other tests may have nodes in this chunk.
        tag.getListOrEmpty("nodes").removeIf(one -> ChunkNodes.CODEC.codec().parse(ops(helper), wrap(one)).getOrThrow().get(node.pos(), Direction.UP) != null);
        chunk.setData(ModAttachments.NODES, ChunkNodes.CODEC.codec().parse(ops(helper), tag).getOrThrow());
        Network network = Networks.of(helper.getLevel().getServer()).get(player.getUUID());
        helper.assertTrue(node(helper, Direction.UP) == null && network.nodes().size() == 1, "the test is wrong");
        NeoForge.EVENT_BUS.post(new ChunkEvent.Load(chunk, false));
        Tests.remove(player);
        helper.assertTrue(network.nodes().isEmpty(), "the wrong entry is still there");
        helper.succeed();
    }

    private static CompoundTag wrap(Tag node) {
        CompoundTag tag = new CompoundTag();
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        list.add(node.copy());
        tag.put("nodes", list);
        return tag;
    }

    private NodeTests() {}
}
