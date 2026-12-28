package dev.scultech.gametest;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.logistics.Channel;
import dev.scultech.logistics.Flow;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Network;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeThings;
import dev.scultech.logistics.Nodes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

@EventBusSubscriber(modid = SculTech.MODID)
final class FlowTests {
    /** What lodestones offer in these tests, by position in the world. */
    private static final Map<BlockPos, SimpleEnergyHandler> ENERGY = new HashMap<>();
    private static final Map<BlockPos, FluidStacksResourceHandler> TANKS = new HashMap<>();
    private static final Map<BlockPos, ItemStacksResourceHandler> ITEMS = new HashMap<>();

    @SubscribeEvent
    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, entity, side) -> ENERGY.get(pos), Blocks.LODESTONE);
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, entity, side) -> TANKS.get(pos), Blocks.LODESTONE);
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, entity, side) -> ITEMS.get(pos), Blocks.LODESTONE);
    }

    static void add(Tests tests) {
        tests.test("flow_items_exact", 100, FlowTests::items);
        tests.test("flow_upgraded_nodes", 100, FlowTests::upgraded);
        tests.test("flow_little_room", 100, FlowTests::littleRoom);
        tests.test("flow_filters", 100, FlowTests::filters);
        tests.test("flow_priority", 100, FlowTests::priority);
        tests.test("flow_equal_shares", 100, FlowTests::shares);
        tests.test("flow_energy", 100, FlowTests::energy);
        tests.test("flow_fluid", 150, FlowTests::fluid);
        tests.test("flow_host_broken", 150, FlowTests::hostBroken);
        tests.test("flow_both_comes_to_rest", 200, FlowTests::both);
        tests.test("flow_never_feeds_itself", 100, FlowTests::itself);
        tests.test("flow_channel_removed", 100, FlowTests::channelRemoved);
        tests.test("flow_failing_block", 150, FlowTests::failing);
        tests.test("flow_idle_waits_and_wakes", 300, FlowTests::idle);
        tests.test("flow_ichor", 100, FlowTests::ichor);
        tests.test("flow_200_hosts", 400, FlowTests::many);
    }

    private static final Link OUT = Link.OFF.withMode(Mode.EXTRACT), IN = Link.OFF.withMode(Mode.INSERT), BOTH = Link.OFF.withMode(Mode.BOTH);

    /** A network of nobody, only for one test. */
    private record Net(GameTestHelper helper, UUID owner) {
        Net(GameTestHelper helper) {
            this(helper, UUID.randomUUID());
        }

        Networks networks() {
            return Networks.of(helper.getLevel().getServer());
        }

        Network network() {
            return networks().get(owner);
        }

        /** Needs a node to exist. */
        int channel(Kind kind) {
            Channel channel = networks().addChannel(network(), "test", DyeColor.CYAN, kind);
            return channel.id();
        }

        void node(BlockPos pos, Direction face, Map<Integer, Link> links) {
            BlockPos at = helper.absolutePos(pos);
            Nodes.put(helper.getLevel(), new Node(at, face, helper.getLevel().getBlockState(at).getBlock(), DyeColor.CYAN, owner, links));
        }

        void link(BlockPos pos, int channel, Link link) {
            Node node = Nodes.on(helper.getLevel(), helper.absolutePos(pos)).getFirst();
            Nodes.put(helper.getLevel(), node.withLink(channel, link));
        }

        BlockPos host(int x, int y, int z, Block block) {
            BlockPos pos = new BlockPos(x, y, z);
            helper.setBlock(pos, block);
            node(pos, Direction.UP, Map.of());
            return pos;
        }

        BlockPos barrel(int x, int y, int z) {
            return host(x, y, z, Blocks.BARREL);
        }

        Flow.Report report(int channel) {
            Flow.Report report = Flow.report(owner, channel, helper.getLevel().dimension());
            return report == null ? new Flow.Report(0, 0, 0) : report;
        }
    }

    private static Container container(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos, BaseContainerBlockEntity.class);
    }

    private static int count(GameTestHelper helper, BlockPos pos, Item item) {
        return container(helper, pos).countItem(item);
    }

    private static void fill(GameTestHelper helper, BlockPos pos, Item item, int amount) {
        Container container = container(helper, pos);
        for (int slot = 0; amount > 0; slot++) {
            if (!container.getItem(slot).isEmpty()) continue;
            int here = Math.min(amount, item.getDefaultMaxStackSize());
            container.setItem(slot, new ItemStack(item, here));
            amount -= here;
        }
    }

    private static void equal(GameTestHelper helper, String what, long is, long should) {
        helper.assertTrue(is == should, what + ": " + is + " instead of " + should);
    }

    private static Link picture(Link link, Item item) {
        return link.withFilter(4, Optional.of(new ItemStackTemplate(item)));
    }

    private static void items(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos from = net.barrel(1, 0, 1), to = net.barrel(7, 0, 7);
        fill(helper, from, Items.COBBLESTONE, 150);
        int channel = net.channel(Kind.ITEM);
        net.link(from, channel, OUT);
        net.link(to, channel, IN);
        helper.onEachTick(() -> {
            equal(helper, "all together", count(helper, from, Items.COBBLESTONE) + count(helper, to, Items.COBBLESTONE), 150);
            equal(helper, "after " + net.report(channel).turns() + " turns", count(helper, to, Items.COBBLESTONE),
                    Math.min(150, net.report(channel).turns() * ModConfig.SYNCED.networkItems.get()));
        });
        helper.runAfterDelay(50, () -> {
            equal(helper, "arrived", count(helper, to, Items.COBBLESTONE), 150);
            helper.succeed();
        });
    }

    /** The faster one of a pair counts: II gives, I takes. */
    private static void upgraded(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos from = net.barrel(1, 0, 1), to = net.barrel(7, 0, 7);
        fill(helper, from, Items.COBBLESTONE, 1_600);
        int channel = net.channel(Kind.ITEM);
        net.link(from, channel, OUT);
        net.link(to, channel, IN);
        for (BlockPos pos : new BlockPos[] {from, to}) Nodes.put(helper.getLevel(), Nodes.on(helper.getLevel(), helper.absolutePos(pos)).getFirst().withTier(pos == from ? 2 : 1));
        helper.runAfterDelay(35, () -> {
            long turns = net.report(channel).turns();
            helper.assertTrue(turns >= 2, "turns " + turns);
            equal(helper, "after " + turns + " turns", count(helper, to, Items.COBBLESTONE), turns * 4 * ModConfig.SYNCED.networkItems.get());
            equal(helper, "all together", count(helper, from, Items.COBBLESTONE) + count(helper, to, Items.COBBLESTONE), 1_600);
            helper.succeed();
        });
    }

    private static void littleRoom(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos from = net.barrel(1, 0, 1), to = net.barrel(7, 0, 7);
        fill(helper, from, Items.COBBLESTONE, 100);
        for (int slot = 0; slot < 26; slot++) container(helper, to).setItem(slot, new ItemStack(Items.DIRT, 64));
        container(helper, to).setItem(26, new ItemStack(Items.COBBLESTONE, 54));
        int channel = net.channel(Kind.ITEM);
        net.link(from, channel, OUT);
        net.link(to, channel, IN);
        helper.runAfterDelay(60, () -> {
            equal(helper, "in the full barrel", count(helper, to, Items.COBBLESTONE), 64);
            equal(helper, "left over", count(helper, from, Items.COBBLESTONE), 90);
            equal(helper, "dirt", count(helper, to, Items.DIRT), 26 * 64);
            helper.succeed();
        });
    }

    private static void filters(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos from = net.barrel(1, 0, 1), only = net.barrel(3, 0, 1), but = net.barrel(5, 0, 1), named = net.barrel(7, 0, 1);
        fill(helper, from, Items.COBBLESTONE, 10);
        fill(helper, from, Items.DIRT, 10);
        fill(helper, from, Items.SAND, 10); // the source does not give it
        fill(helper, from, Items.IRON_SWORD, 1);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Splinter"));
        ItemStack worn = sword.copy();
        worn.setDamageValue(7); // the picture says nothing about damage
        container(helper, from).setItem(20, worn);
        int channel = net.channel(Kind.ITEM);
        net.link(from, channel, picture(OUT.withOnly(false), Items.SAND));
        net.link(only, channel, picture(IN, Items.COBBLESTONE).withPriority(1));
        net.link(named, channel, IN.withPriority(1).withFilter(0, Optional.of(ItemStackTemplate.fromNonEmptyStack(sword))));
        net.link(but, channel, picture(IN.withOnly(false), Items.COBBLESTONE));
        helper.runAfterDelay(60, () -> {
            equal(helper, "sand stays", count(helper, from, Items.SAND), 10);
            equal(helper, "cobblestone where only that may go", count(helper, only, Items.COBBLESTONE), 10);
            equal(helper, "dirt where only cobblestone may go", count(helper, only, Items.DIRT), 0);
            equal(helper, "dirt", count(helper, but, Items.DIRT), 10);
            equal(helper, "plain sword", count(helper, but, Items.IRON_SWORD), 1);
            equal(helper, "named sword", count(helper, named, Items.IRON_SWORD), 1);
            helper.assertTrue(container(helper, named).getItem(0).getDamageValue() == 7, "the wrong sword");
            helper.succeed();
        });
    }

    private static void priority(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos from = net.barrel(1, 0, 1), low = net.barrel(3, 0, 1), high = net.barrel(5, 0, 1);
        fill(helper, from, Items.COBBLESTONE, 64);
        for (int slot = 1; slot < 27; slot++) container(helper, high).setItem(slot, new ItemStack(Items.DIRT, 64));
        container(helper, high).setItem(0, new ItemStack(Items.COBBLESTONE, 24));
        int channel = net.channel(Kind.ITEM);
        net.link(from, channel, OUT);
        net.link(low, channel, IN.withPriority(-1));
        net.link(high, channel, IN.withPriority(2));
        helper.runAfterDelay(40, () -> {
            equal(helper, "high, filled up first", count(helper, high, Items.COBBLESTONE), 64);
            equal(helper, "low, gets the rest", count(helper, low, Items.COBBLESTONE), 24);
            helper.succeed();
        });
    }

    private static void shares(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos from = net.barrel(1, 0, 1);
        List<BlockPos> targets = List.of(net.barrel(3, 0, 1), net.barrel(5, 0, 1), net.barrel(7, 0, 1));
        fill(helper, from, Items.COBBLESTONE, 3 * 64);
        int channel = net.channel(Kind.ITEM);
        net.link(from, channel, OUT);
        for (BlockPos to : targets) net.link(to, channel, IN);
        helper.runAfterDelay(60, () -> {
            for (BlockPos to : targets) equal(helper, "share", count(helper, to, Items.COBBLESTONE), 64);
            helper.succeed();
        });
    }

    private static SimpleEnergyHandler battery(Net net, int x, int z, int energy) {
        SimpleEnergyHandler battery = new SimpleEnergyHandler(1_000_000, 1_000_000, 1_000_000, energy);
        ENERGY.put(net.helper.absolutePos(new BlockPos(x, 0, z)), battery);
        net.host(x, 0, z, Blocks.LODESTONE);
        return battery;
    }

    private static void energy(GameTestHelper helper) {
        Net net = new Net(helper);
        SimpleEnergyHandler from = battery(net, 1, 1, 900_000), nearlyFull = battery(net, 3, 1, 999_900), to = battery(net, 5, 1, 0);
        int channel = net.channel(Kind.ENERGY);
        net.link(new BlockPos(1, 0, 1), channel, OUT);
        net.link(new BlockPos(3, 0, 1), channel, IN);
        net.link(new BlockPos(5, 0, 1), channel, IN);
        helper.onEachTick(() -> {
            equal(helper, "all together", from.getAmountAsLong() + nearlyFull.getAmountAsLong() + to.getAmountAsLong(), 1_899_900);
            long perTurn = (long) ModConfig.SYNCED.networkEnergy.get() * ModConfig.SYNCED.networkInterval.get();
            equal(helper, "moved", net.report(channel).moved(), Math.min(900_000, net.report(channel).turns() * perTurn));
        });
        helper.runAfterDelay(80, () -> {
            equal(helper, "left", from.getAmountAsLong(), 0);
            equal(helper, "nearly full one", nearlyFull.getAmountAsLong(), 1_000_000);
            helper.succeed();
        });
    }

    private static void fluid(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos tank = new BlockPos(1, 0, 1);
        FluidStacksResourceHandler fluids = new FluidStacksResourceHandler(2, 10_000);
        fluids.set(0, FluidResource.of(Fluids.WATER), 4_500);
        fluids.set(1, FluidResource.of(Fluids.LAVA), 3_000);
        TANKS.put(helper.absolutePos(tank), fluids);
        net.host(1, 0, 1, Blocks.LODESTONE);
        List<BlockPos> cauldrons = new ArrayList<>();
        for (int x = 1; x < 7; x++) cauldrons.add(net.host(x, 0, 4, Blocks.CAULDRON));
        int water = net.channel(Kind.FLUID), ichor = net.channel(Kind.ICHOR);
        net.link(tank, water, picture(OUT, Items.WATER_BUCKET));
        net.link(tank, ichor, OUT);
        for (BlockPos cauldron : cauldrons) {
            net.link(cauldron, water, IN);
            net.link(cauldron, ichor, IN);
        }
        helper.runAfterDelay(60, () -> {
            long full = cauldrons.stream().map(helper::getBlockState)
                    .filter(state -> state.is(Blocks.WATER_CAULDRON) && state.getValue(LayeredCauldronBlock.LEVEL) == 3).count();
            equal(helper, "full cauldrons", full, 4);
            equal(helper, "water left", fluids.getAmountAsLong(0), 500);
            equal(helper, "lava left", fluids.getAmountAsLong(1), 3_000);
            equal(helper, "moved as ichor", net.report(ichor).moved(), 0);
            // and back: a cauldron gives only a whole bucket
            for (BlockPos cauldron : cauldrons) net.link(cauldron, water, OUT);
            net.link(tank, water, IN);
        });
        helper.runAfterDelay(110, () -> {
            equal(helper, "water back", fluids.getAmountAsLong(0), 4_500);
            helper.succeed();
        });
    }

    private static int lying(GameTestHelper helper, Item item) {
        AABB box = new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(9, 6, 9).inflate(2);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, box, entity -> entity.getItem().is(item)).stream().mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    /** Three cradles with nodes. The fluid channel must leave the ichor alone. */
    private static void ichor(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos first = new BlockPos(1, 0, 1), second = new BlockPos(6, 0, 1), third = new BlockPos(6, 0, 6);
        CradleBlockEntity from = IchorTests.cradle(helper, first), to = IchorTests.cradle(helper, second), other = IchorTests.cradle(helper, third);
        from.fill(CradleBlockEntity.CAPACITY);
        for (BlockPos pos : List.of(first, second, third)) net.node(pos, Direction.NORTH, Map.of());
        int fluid = net.channel(Kind.FLUID), ichor = net.channel(Kind.ICHOR);
        net.link(first, fluid, OUT);
        net.link(third, fluid, IN);
        helper.runAfterDelay(30, () -> {
            equal(helper, "through a fluid channel", other.ichor(), 0);
            net.link(first, ichor, OUT);
            net.link(second, ichor, IN);
        });
        helper.onEachTick(() -> equal(helper, "all together", from.ichor() + to.ichor(), CradleBlockEntity.CAPACITY));
        helper.runAfterDelay(80, () -> {
            equal(helper, "arrived", to.ichor(), CradleBlockEntity.CAPACITY);
            helper.succeed();
        });
    }

    private static void hostBroken(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos from = net.barrel(2, 0, 2), to = net.barrel(6, 0, 6);
        fill(helper, from, Items.COBBLESTONE, 1_000);
        int channel = net.channel(Kind.ITEM);
        net.link(from, channel, OUT);
        net.link(to, channel, IN);
        helper.runAfterDelay(25, () -> {
            int there = count(helper, to, Items.COBBLESTONE);
            helper.assertTrue(there > 0 && there < 1_000, "not in the middle of it: " + there);
            helper.setBlock(to, Blocks.STONE);
        });
        helper.runAfterDelay(90, () -> {
            equal(helper, "all together", count(helper, from, Items.COBBLESTONE) + lying(helper, Items.COBBLESTONE), 1_000);
            equal(helper, "dropped nodes", lying(helper, NodeThings.SCULK_NODE.get()), 1);
            helper.assertTrue(Nodes.on(helper.getLevel(), helper.absolutePos(to)).isEmpty(), "the node is still there");
            equal(helper, "nodes in the index", net.network().nodes().size(), 1);
            helper.succeed();
        });
    }

    private static void both(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos a = net.barrel(1, 0, 1), b = net.barrel(3, 0, 1), high = net.barrel(5, 0, 1);
        fill(helper, a, Items.COBBLESTONE, 40);
        fill(helper, b, Items.COBBLESTONE, 24);
        int channel = net.channel(Kind.ITEM);
        net.link(a, channel, BOTH);
        net.link(b, channel, BOTH);
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(net.report(channel).turns() > 0, "never looked");
            equal(helper, "moved between equals", net.report(channel).moved(), 0);
            net.link(high, channel, BOTH.withPriority(1));
        });
        helper.runAfterDelay(150, () -> {
            equal(helper, "in the higher one", count(helper, high, Items.COBBLESTONE), 64);
            equal(helper, "moved in all", net.report(channel).moved(), 64);
            helper.succeed();
        });
    }

    private static void itself(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos left = new BlockPos(3, 0, 3), right = left.east(), alone = new BlockPos(6, 0, 6);
        // facing north, the left half has its partner clockwise, in the east
        helper.setBlock(left, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(right, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.RIGHT));
        helper.setBlock(alone, Blocks.BARREL);
        net.node(left, Direction.UP, Map.of());
        int chest = net.channel(Kind.ITEM), barrel = net.channel(Kind.ITEM);
        net.node(left, Direction.UP, Map.of(chest, OUT));
        net.node(right, Direction.UP, Map.of(chest, IN));
        net.node(alone, Direction.UP, Map.of(barrel, OUT));
        net.node(alone, Direction.NORTH, Map.of(barrel, IN));
        fill(helper, right, Items.COBBLESTONE, 30);
        fill(helper, alone, Items.COBBLESTONE, 30);
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(helper.getBlockState(left).getValue(ChestBlock.TYPE) == ChestType.LEFT, "no double chest");
            helper.assertTrue(net.report(chest).turns() > 0 && net.report(barrel).turns() > 0, "never looked");
            equal(helper, "moved inside the double chest", net.report(chest).moved(), 0);
            equal(helper, "moved inside the barrel", net.report(barrel).moved(), 0);
            helper.succeed();
        });
    }

    private static void channelRemoved(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos from = net.barrel(1, 0, 1), to = net.barrel(7, 0, 7);
        fill(helper, from, Items.COBBLESTONE, 1_000);
        int channel = net.channel(Kind.ITEM);
        net.link(from, channel, OUT);
        net.link(to, channel, IN);
        int[] then = {0};
        helper.runAfterDelay(25, () -> {
            then[0] = count(helper, to, Items.COBBLESTONE);
            helper.assertTrue(then[0] > 0, "nothing moved");
            net.networks().removeChannel(net.network(), channel);
        });
        helper.runAfterDelay(80, () -> {
            equal(helper, "moved after the channel was gone", count(helper, to, Items.COBBLESTONE), then[0]);
            helper.succeed();
        });
    }

    /** Takes the items, then throws: the worst moment. */
    private static void failing(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos from = net.barrel(1, 0, 1), bad = new BlockPos(3, 0, 1);
        int[] calls = {0};
        ItemStacksResourceHandler handler = new ItemStacksResourceHandler(1) {
            @Override
            public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
                super.insert(index, resource, amount, transaction);
                calls[0]++;
                throw new IllegalStateException("this failure belongs to a test");
            }
        };
        ITEMS.put(helper.absolutePos(bad), handler);
        net.host(3, 0, 1, Blocks.LODESTONE);
        BlockPos good = net.barrel(5, 0, 1);
        fill(helper, from, Items.COBBLESTONE, 100);
        int channel = net.channel(Kind.ITEM);
        net.link(from, channel, OUT);
        net.link(bad, channel, IN.withPriority(5));
        net.link(good, channel, IN);
        helper.runAfterDelay(60, () -> {
            equal(helper, "tries", calls[0], 1);
            equal(helper, "in the failing block", handler.getAmountAsLong(0), 0);
            equal(helper, "in the good one", count(helper, good, Items.COBBLESTONE), 100);
            fill(helper, from, Items.COBBLESTONE, 1);
            net.link(bad, channel, IN.withPriority(6)); // changed: it may try again
        });
        helper.runAfterDelay(110, () -> {
            equal(helper, "tries after the change", calls[0], 2);
            helper.succeed();
        });
    }

    private static void idle(GameTestHelper helper) {
        Net net = new Net(helper);
        BlockPos from = net.barrel(1, 0, 1), to = net.barrel(7, 0, 7);
        int channel = net.channel(Kind.ITEM);
        net.link(from, channel, OUT);
        net.link(to, channel, IN);
        long[] turns = {0};
        helper.runAfterDelay(80, () -> turns[0] = net.report(channel).turns());
        helper.runAfterDelay(200, () -> {
            long since = net.report(channel).turns() - turns[0];
            helper.assertTrue(since == 3, "idle turns in 120 ticks: " + since);
            fill(helper, from, Items.COBBLESTONE, 5);
            net.link(to, channel, IN.withPriority(1));
        });
        helper.runAfterDelay(211, () -> {
            equal(helper, "awake again", count(helper, to, Items.COBBLESTONE), 5);
            helper.succeed();
        });
    }

    private static void many(GameTestHelper helper) {
        Net net = new Net(helper);
        List<BlockPos> from = new ArrayList<>(), to = new ArrayList<>();
        for (int i = 0; i < 200; i++) (i < 100 ? from : to).add(net.barrel(i % 9, i / 81, i / 9 % 9));
        for (BlockPos pos : from) fill(helper, pos, Items.COBBLESTONE, 640);
        int channel = net.channel(Kind.ITEM);
        for (BlockPos pos : from) net.link(pos, channel, OUT);
        for (BlockPos pos : to) net.link(pos, channel, IN);
        Flow.Report[] then = new Flow.Report[2];
        long[] tick = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            if (then[0] == null && net.report(channel).moved() == 64_000) {
                then[0] = net.report(channel);
                SculTech.LOGGER.info("flow_200_hosts: 64,000 items in {} ticks, {} turns, {} us per tick", tick[0], then[0].turns(), then[0].nanos() / 1_000 / tick[0]);
            }
        });
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(then[0] != null, "moved only " + net.report(channel).moved());
            equal(helper, "left", from.stream().mapToInt(pos -> count(helper, pos, Items.COBBLESTONE)).sum(), 0);
            equal(helper, "arrived", to.stream().mapToInt(pos -> count(helper, pos, Items.COBBLESTONE)).sum(), 64_000);
            int least = to.stream().mapToInt(pos -> count(helper, pos, Items.COBBLESTONE)).min().getAsInt();
            helper.assertTrue(least >= 500, "unfair: one got only " + least);
            // Everything full of the wrong thing: 100 sources and 100 targets with nothing to do for each other.
            for (BlockPos pos : from) fill(helper, pos, Items.DIRT, 27 * 64);
            for (BlockPos pos : to) for (int slot = 0; slot < 27; slot++) container(helper, pos).setItem(slot, new ItemStack(Items.SAND, 64));
            then[1] = net.report(channel);
        });
        helper.runAfterDelay(360, () -> {
            Flow.Report now = net.report(channel);
            equal(helper, "moved into full barrels", now.moved(), 64_000);
            SculTech.LOGGER.info("flow_200_hosts: all full, {} turns in 160 ticks, {} us per tick", now.turns() - then[1].turns(), (now.nanos() - then[1].nanos()) / 1_000 / 160);
            helper.succeed();
        });
    }

    private FlowTests() {}
}
