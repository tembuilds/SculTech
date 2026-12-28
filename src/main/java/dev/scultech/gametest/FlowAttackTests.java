package dev.scultech.gametest;

import dev.scultech.SculTech;
import dev.scultech.logistics.Flow;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeThings;
import dev.scultech.logistics.Nodes;
import dev.scultech.logistics.Pipes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/** Attempts to make the sculk network lose, double or forget something. */
@EventBusSubscriber(modid = SculTech.MODID)
final class FlowAttackTests {
    /** What crying obsidian offers in these tests, by position in the world. */
    private static final Map<BlockPos, ItemStacksResourceHandler> ITEMS = new HashMap<>();

    @SubscribeEvent
    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, entity, side) -> ITEMS.get(pos), Blocks.CRYING_OBSIDIAN);
    }

    private static final Link OUT = Link.OFF.withMode(Mode.EXTRACT), IN = Link.OFF.withMode(Mode.INSERT);

    static void add(Tests tests) {
        tests.test("flow_attack_half_chest_gone", 100, FlowAttackTests::halfGone);
        tests.test("flow_attack_commands", 100, FlowAttackTests::commands);
        tests.test("flow_attack_host_missing", 40, FlowAttackTests::hostMissing);
        tests.test("flow_attack_huge_store", 100, FlowAttackTests::hugeStore);
        tests.test("flow_attack_huge_mixed", 200, FlowAttackTests::hugeMixed);
        for (int i = 0; i < 2; i++) {
            int seed = i;
            tests.test("flow_attack_chaos_" + i, 700, helper -> chaos(helper, seed));
        }
    }

    // ---- helpers

    private static Networks networks(ServerLevel level) {
        return Networks.of(level.getServer());
    }

    private static int channel(ServerLevel level, UUID owner, Kind kind) {
        return networks(level).addChannel(networks(level).get(owner), "test", DyeColor.CYAN, kind).id();
    }

    private static void node(ServerLevel level, UUID owner, BlockPos at, Direction face, Map<Integer, Link> links) {
        Nodes.put(level, new Node(at, face, level.getBlockState(at).getBlock(), DyeColor.CYAN, owner, links));
    }

    private static Container container(ServerLevel level, BlockPos at) {
        return (Container) level.getBlockEntity(at);
    }

    private static int in(ServerLevel level, BlockPos at, Item item) {
        return level.getBlockEntity(at) instanceof Container container ? container.countItem(item) : 0;
    }

    private static void equal(GameTestHelper helper, String what, long is, long should) {
        helper.assertTrue(is == should, what + ": " + is + " instead of " + should);
    }

    private static final BlockState LEFT = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.LEFT), RIGHT = LEFT.setValue(ChestBlock.TYPE, ChestType.RIGHT);

    // ---- tests

    /**
     * Like "/setblock ... strict": the other half does not hear about it. The same happens when the border between loaded and unloaded chunks
     * runs through a double chest for a while: one half is a new object then, the other still the old one.
     */
    private static void halfGone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        BlockPos left = helper.absolutePos(new BlockPos(3, 0, 3)), right = left.east(), from = left.south(3);
        level.setBlockAndUpdate(from, Blocks.BARREL.defaultBlockState());
        level.setBlock(left, LEFT, 2 | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(right, RIGHT, 2 | Block.UPDATE_KNOWN_SHAPE);
        for (int i = 0; i < 27; i++) container(level, left).setItem(i, new ItemStack(Items.DIRT, 64));
        container(level, from).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        node(level, owner, left, Direction.UP, Map.of());
        int channel = channel(level, owner, Kind.ITEM);
        node(level, owner, left, Direction.UP, Map.of(channel, IN));
        node(level, owner, from, Direction.UP, Map.of(channel, OUT));
        helper.runAfterDelay(25, () -> {
            equal(helper, "through the left half into the right one", in(level, right, Items.COBBLESTONE), 64);
            level.setBlock(right, Blocks.AIR.defaultBlockState(), 2 | Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
            container(level, from).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        });
        helper.runAfterDelay(80, () -> {
            equal(helper, "nowhere to go, so it stays", in(level, from, Items.COBBLESTONE), 64);
            helper.succeed();
        });
    }

    private static void run(GameTestHelper helper, String command) {
        var server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static String text(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static void commands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        BlockPos[] at = new BlockPos[7];
        for (int i = 0; i < at.length; i++) at[i] = barrel(helper, owner, new BlockPos(1 + i, 1, 4));
        BlockPos stone = helper.absolutePos(new BlockPos(4, 4, 7)), chest = stone.east(2);
        level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        helper.runAfterDelay(2, () -> {
            run(helper, "clone " + text(stone) + " " + text(stone) + " " + text(at[0]));
            run(helper, "clone " + text(chest) + " " + text(chest) + " " + text(at[1]));
            run(helper, "clone " + text(at[2]) + " " + text(at[2]) + " " + text(at[2].above(2)) + " replace move");
            run(helper, "fill " + text(at[3]) + " " + text(at[3]) + " minecraft:air strict");
            run(helper, "setblock " + text(at[4]) + " minecraft:barrel destroy");
            run(helper, "setblock " + text(at[5]) + " minecraft:dirt destroy");
            run(helper, "setblock " + text(at[6]) + " minecraft:air");
            run(helper, "setblock " + text(at[6]) + " minecraft:furnace");
        });
        helper.runAfterDelay(10, () -> {
            StringBuilder there = new StringBuilder();
            for (BlockPos pos : at) there.append(Nodes.on(level, pos).size());
            helper.assertTrue(there.toString().equals("0100101"), "nodes left: " + there);
            equal(helper, "items", count(helper, stack -> stack.is(NodeThings.SCULK_NODE)), 4);
            helper.succeed();
        });
    }

    /** The block went away while the mod did not look, for example with a map editor. */
    private static void hostMissing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        BlockPos at = barrel(helper, owner, new BlockPos(4, 1, 4));
        node(level, owner, at, Direction.NORTH, Map.of());
        LevelChunk chunk = level.getChunkAt(at);
        level.removeBlockEntity(at);
        chunk.getSection(level.getSectionIndex(at.getY())).setBlockState(at.getX() & 15, at.getY() & 15, at.getZ() & 15, Blocks.AIR.defaultBlockState());
        for (int i = 0; i < 2; i++) helper.runAfterDelay(5 + 5 * i, () -> NeoForge.EVENT_BUS.post(new ChunkEvent.Load(chunk, false)));
        helper.runAfterDelay(15, () -> {
            equal(helper, "items", count(helper, stack -> stack.is(NodeThings.SCULK_NODE)), 2);
            equal(helper, "in the index", networks(level).get(owner).nodes().size(), 0);
            helper.succeed();
        });
    }

    private static BlockPos store(GameTestHelper helper, UUID owner, ItemStacksResourceHandler handler) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 0, 1));
        ITEMS.put(at, handler);
        helper.getLevel().setBlockAndUpdate(at, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        node(helper.getLevel(), owner, at, Direction.UP, Map.of());
        return at;
    }

    private static BlockPos barrel(GameTestHelper helper, UUID owner, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        helper.getLevel().setBlockAndUpdate(at, Blocks.BARREL.defaultBlockState());
        node(helper.getLevel(), owner, at, Direction.UP, Map.of());
        return at;
    }

    /** A store of another mod with very many places. */
    private static void hugeStore(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        ItemStacksResourceHandler handler = new ItemStacksResourceHandler(20_000);
        handler.set(0, ItemResource.of(Items.COBBLESTONE), 64);
        handler.set(19_999, ItemResource.of(Items.DIRT), 64);
        BlockPos store = store(helper, owner, handler), to = barrel(helper, owner, new BlockPos(5, 0, 5));
        int channel = channel(level, owner, Kind.ITEM);
        node(level, owner, store, Direction.UP, Map.of(channel, OUT));
        node(level, owner, to, Direction.UP, Map.of(channel, IN));
        helper.runAfterDelay(60, () -> {
            equal(helper, "cobblestone", in(level, to, Items.COBBLESTONE), 64);
            equal(helper, "dirt", in(level, to, Items.DIRT), 64);
            networks(level).removeChannel(networks(level).get(owner), channel);
            helper.succeed();
        });
    }

    private static ItemStack named(Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    /** Very many different items, and room only for one of the last. */
    private static void hugeMixed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        ItemStacksResourceHandler handler = new ItemStacksResourceHandler(1_000);
        for (int i = 0; i < 1_000; i++) handler.set(i, ItemResource.of(named(Items.COBBLESTONE, "n" + i)), 5);
        BlockPos store = store(helper, owner, handler), to = barrel(helper, owner, new BlockPos(5, 0, 5));
        for (int i = 0; i < 26; i++) container(level, to).setItem(i, new ItemStack(Items.DIRT, 64));
        container(level, to).setItem(26, named(Items.COBBLESTONE, "n990"));
        int channel = channel(level, owner, Kind.ITEM);
        node(level, owner, store, Direction.UP, Map.of(channel, OUT));
        node(level, owner, to, Direction.UP, Map.of(channel, IN));
        helper.runAfterDelay(100, () -> {
            networks(level).removeChannel(networks(level).get(owner), channel);
            equal(helper, "the only kind there is room for", in(level, to, Items.COBBLESTONE), 6);
            helper.succeed();
        });
    }

    private static final String MARK = "attack";
    private static final List<Item> CARGO = List.of(Items.EMERALD, Items.DIAMOND, Items.MUSIC_DISC_13, Items.BOOK, Items.ENCHANTED_BOOK, Items.POTION, Items.ENDER_PEARL);

    private static int count(GameTestHelper helper, Predicate<ItemStack> what) {
        ServerLevel level = helper.getLevel();
        int count = 0;
        for (BlockPos at : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 0, 0)), helper.absolutePos(new BlockPos(8, 5, 8)))) {
            if (level.getBlockEntity(at) instanceof Container container)
                for (int i = 0; i < container.getContainerSize(); i++) if (what.test(container.getItem(i))) count += container.getItem(i).getCount();
        }
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1.5, 4, 1.5)))
            if (what.test(entity.getItem())) count += entity.getItem().getCount();
        return count;
    }

    private static boolean marked(ItemStack stack, Item item) {
        return stack.is(item) && stack.getHoverName().getString().equals(MARK);
    }

    /** Hosts of every vanilla kind that change, split and join all the time, and settings that change as well. Nothing may come or go. */
    private static void chaos(GameTestHelper helper, int seed) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        RandomSource random = RandomSource.create(seed);
        List<BlockState> kinds = new ArrayList<>(List.of(Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL, Blocks.BARREL, Blocks.HOPPER, Blocks.DISPENSER, Blocks.FURNACE, Blocks.BREWING_STAND,
                Blocks.COMPOSTER, Blocks.JUKEBOX, Blocks.CHISELED_BOOKSHELF, Blocks.CRAFTER, Blocks.DECORATED_POT, Blocks.ENDER_CHEST, Blocks.STONE, Blocks.AIR, Blocks.SHULKER_BOX,
                BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("oak_shelf")), Pipes.ITEM_PIPE.get()).stream().map(Block::defaultBlockState).toList());
        kinds.add(LEFT);
        kinds.add(LEFT);
        kinds.add(RIGHT);
        kinds.add(RIGHT);
        List<BlockPos> hosts = new ArrayList<>();
        for (int x = 2; x < 7; x++) for (int z = 3; z < 6; z++) hosts.add(helper.absolutePos(new BlockPos(x, 1, z)));
        for (BlockPos host : hosts) level.setBlockAndUpdate(host, Blocks.BARREL.defaultBlockState());
        node(level, owner, hosts.getFirst(), Direction.UP, Map.of());
        int[] channels = {channel(level, owner, Kind.ITEM), channel(level, owner, Kind.ITEM), channel(level, owner, Kind.ITEM)};
        for (int i = 0; i < CARGO.size(); i++) {
            for (int slot = 0; slot < 6; slot++) {
                ItemStack stack = named(CARGO.get(i), MARK);
                if (i == 0) stack.set(DataComponents.MAX_STACK_SIZE, 99);
                stack.setCount(i == 0 ? 99 : Math.min(stack.getMaxStackSize(), 40));
                container(level, hosts.get(i)).setItem(slot, stack);
            }
        }
        int[] should = CARGO.stream().mapToInt(item -> count(helper, stack -> marked(stack, item))).toArray();
        int[] nodes = {1}, ticks = {0};
        String[] last = {""};
        long[] moved = {0};
        helper.onEachTick(() -> {
            if (ticks[0] > 600) return;
            for (int i = 0; i < should.length; i++) {
                Item item = CARGO.get(i);
                equal(helper, "tick " + ticks[0] + ", " + item + " after" + last[0], count(helper, stack -> marked(stack, item)), should[i]);
            }
            int there = hosts.stream().mapToInt(host -> Nodes.on(level, host).size()).sum() + count(helper, stack -> stack.is(NodeThings.SCULK_NODE));
            equal(helper, "tick " + ticks[0] + ", nodes after" + last[0], there, nodes[0]);
            ticks[0]++;
            last[0] = "";
            for (int i = random.nextInt(3); i > 0; i--) {
                BlockPos host = hosts.get(random.nextInt(hosts.size()));
                // breaking a shulker box gives an item that holds the others, which this test cannot count
                if (random.nextInt(4) == 0 && !level.getBlockState(host).is(Blocks.SHULKER_BOX)) {
                    BlockState kind = kinds.get(random.nextInt(kinds.size()));
                    last[0] += " " + kind + " at " + host.toShortString() + " instead of " + level.getBlockState(host) + ";";
                    level.setBlockAndUpdate(host, kind);
                }
                Direction face = Direction.getRandom(random);
                if (!Nodes.accepts(level, host, face)) continue;
                Map<Integer, Link> links = new HashMap<>();
                for (int channel : channels) {
                    if (random.nextInt(3) == 0) continue;
                    links.put(channel, Link.OFF.withMode(Mode.values()[random.nextInt(4)]).withPriority(random.nextInt(3)));
                }
                if (Nodes.at(level, host, face) == null) nodes[0]++;
                node(level, owner, host, face, links);
            }
            if (random.nextInt(40) == 0) {
                networks(level).editChannel(networks(level).get(owner), channels[0], "test", DyeColor.CYAN, Kind.values()[random.nextInt(4)]);
            }
        });
        helper.runAfterDelay(650, () -> {
            for (int channel : channels) {
                Flow.Report report = Flow.report(owner, channel, level.dimension());
                if (report != null) moved[0] += report.moved();
            }
            SculTech.LOGGER.info("flow_attack_chaos_{}: moved {}", seed, moved[0]);
            helper.assertTrue(moved[0] > 0, "nothing moved");
            helper.succeed();
        });
    }

    private FlowAttackTests() {}
}
