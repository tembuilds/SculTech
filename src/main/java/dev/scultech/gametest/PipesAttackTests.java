package dev.scultech.gametest;

import dev.scultech.SculTech;
import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.creative.CreativeSources;
import dev.scultech.logistics.Channel;
import dev.scultech.logistics.Ichor;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.Nodes;
import dev.scultech.logistics.Pipes;
import dev.scultech.machine.FluxConduitBlock;
import dev.scultech.machine.Machines;
import dev.scultech.machine.PipeBlockEntity;
import dev.scultech.machine.PipeEnd;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Attacks on pipes, conduits and ichor: circles, chunk edges, turned structures, blocks that go in the middle of a transfer. */
@EventBusSubscriber(modid = SculTech.MODID)
final class PipesAttackTests {
    static void add(Tests tests) {
        tests.test("attack_pipe_circle_through_double_chest", 200, PipesAttackTests::doubleChestCircle);
        tests.test("attack_pipe_half_chest_gone", 100, PipesAttackTests::halfGone);
        tests.test("attack_pipe_along_cradle", 100, PipesAttackTests::alongCradle);
        tests.test("attack_pipe_circle_through_cradles", 200, PipesAttackTests::cradleCircle);
        tests.test("attack_conduit_two_ports_of_one_battery", 60, PipesAttackTests::twoPorts);
        tests.test("attack_pipe_ichor_way", 300, PipesAttackTests::ichorWay);
        tests.test("attack_pipe_cradle_broken_and_growing", 100, PipesAttackTests::cradleBroken);
        tests.test("attack_pipe_structure_turned", 100, PipesAttackTests::structure);
        tests.test("attack_conduit_old_data", 20, PipesAttackTests::oldData);
        tests.test("attack_pipe_full_line_pushed", 120, PipesAttackTests::fullLine);
        tests.test("attack_pipe_split_lines_side_by_side", 200, PipesAttackTests::sideBySide);
        tests.test("attack_pipe_broken_inside_transfer", 60, PipesAttackTests::brokenInside);
        tests.test("attack_pipe_node_circle", 200, PipesAttackTests::nodes);
        tests.test("attack_conduit_battery_ring", 200, PipesAttackTests::batteryRing);
        tests.test("attack_pipe_tank_and_cauldron", 300, PipesAttackTests::tankAndCauldron);
        tests.test("attack_ichor_buckets", 60, PipesAttackTests::buckets);
        tests.test("attack_pipe_double_chest_at_chunk_edge", 30_000, PipesAttackTests::chunkEdge);
        tests.test("attack_conduit_glow_at_chunk_edge", 30_000, PipesAttackTests::glowEdge);
        tests.test("attack_pipe_2000", 1500, PipesAttackTests::huge);
    }

    // ---- blocks for tests, by position in the world ----

    private static final Map<BlockPos, FluidStacksResourceHandler> TANKS = new HashMap<>();
    private static final Map<BlockPos, SimpleEnergyHandler> BATTERIES = new HashMap<>();

    @SubscribeEvent
    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, be, side) -> TANKS.get(pos), Blocks.DIAMOND_BLOCK);
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, be, side) -> BATTERIES.get(pos), Blocks.EMERALD_BLOCK);
    }

    private static final Set<Long> LOADED = new LongOpenHashSet();

    @SubscribeEvent
    static void loaded(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel) LOADED.add(event.getChunk().getPos().pack());
    }

    private static FluidStacksResourceHandler tank(GameTestHelper helper, BlockPos pos, int capacity, int water) {
        FluidStacksResourceHandler tank = new FluidStacksResourceHandler(1, capacity);
        if (water > 0) tank.set(0, FluidResource.of(Fluids.WATER), water);
        TANKS.put(helper.absolutePos(pos), tank);
        helper.setBlock(pos, Blocks.DIAMOND_BLOCK);
        return tank;
    }

    private static SimpleEnergyHandler battery(GameTestHelper helper, BlockPos pos, int energy) {
        SimpleEnergyHandler battery = new SimpleEnergyHandler(100_000, 10_000, 10_000, energy);
        BATTERIES.put(helper.absolutePos(pos), battery);
        helper.setBlock(pos, Blocks.EMERALD_BLOCK);
        return battery;
    }

    private static Container chest(GameTestHelper helper, BlockPos pos, Item item, int count) {
        helper.setBlock(pos, Blocks.BARREL);
        Container chest = container(helper, pos);
        for (int slot = 0; count > 0; slot++, count -= 64) chest.setItem(slot, new ItemStack(item, Math.min(64, count)));
        return chest;
    }

    private static Container container(GameTestHelper helper, BlockPos pos) {
        return (Container) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    private static BlockPos at(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }

    private static void line(GameTestHelper helper, Block pipe, BlockPos from, BlockPos to) {
        BlockPos.betweenClosed(from, to).forEach(pos -> helper.setBlock(pos.immutable(), pipe));
    }

    private static PipeBlockEntity<?> pipe(GameTestHelper helper, BlockPos pos) {
        return (PipeBlockEntity<?>) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    private static void out(GameTestHelper helper, BlockPos pos, Direction side) {
        pipe(helper, pos).setEnd(side, PipeEnd.OUT);
    }

    private static void equal(GameTestHelper helper, long is, long should, String what) {
        helper.assertTrue(is == should, what + " should be " + should + " but is " + is);
    }

    /** Two halves, the second one towards the east. Returns the state of the left (western) one. */
    private static BlockState[] doubleChest() {
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        BlockState left = chest.setValue(ChestBlock.TYPE, ChestType.LEFT), right = chest.setValue(ChestBlock.TYPE, ChestType.RIGHT);
        return ChestBlock.getConnectedBlockPos(BlockPos.ZERO, left).getX() == 1 ? new BlockState[] {left, right} : new BlockState[] {right, left};
    }

    // ---- circles ----

    /** A double chest and a barrel, both emptied and filled by the same line. With two single chests this comes to rest. */
    private static void doubleChestCircle(GameTestHelper helper) {
        BlockState[] halves = doubleChest();
        helper.setBlock(at(2, 0, 4), halves[0]);
        helper.setBlock(at(3, 0, 4), halves[1]);
        Container left = container(helper, at(2, 0, 4)), right = container(helper, at(3, 0, 4)), barrel = chest(helper, at(6, 0, 4), Items.AIR, 0);
        left.setItem(0, new ItemStack(Items.DIRT, 40));
        line(helper, Pipes.ITEM_PIPE.get(), at(2, 0, 5), at(6, 0, 5));
        helper.setBlock(at(6, 1, 5), Pipes.ITEM_PIPE.get());
        helper.setBlock(at(6, 1, 4), Pipes.ITEM_PIPE.get()); // on top of the barrel
        out(helper, at(2, 0, 5), Direction.NORTH);
        out(helper, at(6, 0, 5), Direction.NORTH);
        int[] last = {-1};
        helper.onEachTick(() -> {
            int there = barrel.countItem(Items.DIRT);
            equal(helper, left.countItem(Items.DIRT) + right.countItem(Items.DIRT) + there, 40, "dirt");
            if (helper.getTick() > 110) helper.assertTrue(last[0] == there, "it never comes to rest: " + last[0] + " -> " + there);
            last[0] = there;
        });
        helper.runAfterDelay(180, helper::succeed);
    }

    /** Only the half that the pipe does not touch goes away, and no block is told. What is sent into it would vanish. */
    private static void halfGone(GameTestHelper helper) {
        BlockState[] halves = doubleChest();
        helper.setBlock(at(2, 0, 4), halves[0]);
        helper.setBlock(at(3, 0, 4), halves[1]);
        Container left = container(helper, at(2, 0, 4)), right = container(helper, at(3, 0, 4)), barrel = chest(helper, at(6, 0, 5), Items.COBBLESTONE, 16);
        for (int slot = 0; slot < left.getContainerSize(); slot++) left.setItem(slot, new ItemStack(Items.DIRT, 64));
        line(helper, Pipes.ITEM_PIPE.get(), at(2, 0, 5), at(5, 0, 5));
        helper.getLevel().setBlock(helper.absolutePos(at(3, 0, 5)), helper.getBlockState(at(3, 0, 5)).setValue(net.minecraft.world.level.block.PipeBlock.NORTH, false), 2 | 16); // touches the left half only
        out(helper, at(5, 0, 5), Direction.EAST);
        helper.runAfterDelay(40, () -> {
            equal(helper, right.countItem(Items.COBBLESTONE), 16, "through the left half into the right one");
            helper.getLevel().setBlock(helper.absolutePos(at(3, 0, 4)), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | net.minecraft.world.level.block.Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
            barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 16));
        });
        helper.runAfterDelay(95, () -> {
            equal(helper, barrel.countItem(Items.COBBLESTONE), 16, "nowhere to go, so it stays");
            helper.succeed();
        });
    }

    /** The pipe takes out of the basin and passes the glass on its way. The glass is the same tank, not a customer. */
    private static void alongCradle(GameTestHelper helper) {
        CradleBlockEntity cradle = IchorTests.cradle(helper, at(3, 0, 4));
        cradle.fill(8_000);
        FluidStacksResourceHandler to = tank(helper, at(5, 1, 4), 10_000, 0);
        helper.setBlock(at(4, 0, 4), Pipes.FLUID_PIPE.get());
        helper.setBlock(at(4, 1, 4), Pipes.FLUID_PIPE.get());
        out(helper, at(4, 0, 4), Direction.WEST);
        helper.onEachTick(() -> equal(helper, cradle.ichor() + to.getAmountAsLong(0), 8_000, "ichor"));
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(to.getAmountAsLong(0) >= 3_000, "500 mB per 10 ticks should arrive, but in 80 ticks only " + to.getAmountAsLong(0));
            helper.succeed();
        });
    }

    /** Two cradles, each emptied at the basin and filled at the glass by the same line. */
    private static void cradleCircle(GameTestHelper helper) {
        CradleBlockEntity a = IchorTests.cradle(helper, at(2, 0, 4)), b = IchorTests.cradle(helper, at(5, 0, 4));
        a.fill(2_000);
        line(helper, Pipes.FLUID_PIPE.get(), at(2, 0, 5), at(5, 0, 5));
        helper.setBlock(at(2, 1, 5), Pipes.FLUID_PIPE.get());
        helper.setBlock(at(5, 1, 5), Pipes.FLUID_PIPE.get());
        out(helper, at(2, 0, 5), Direction.NORTH);
        out(helper, at(5, 0, 5), Direction.NORTH);
        int[] last = {-1};
        helper.onEachTick(() -> {
            equal(helper, a.ichor() + b.ichor(), 2_000, "ichor");
            if (helper.getTick() > 110) helper.assertTrue(last[0] == a.ichor(), "it never comes to rest: " + last[0] + " -> " + a.ichor());
            last[0] = a.ichor();
        });
        helper.runAfterDelay(180, helper::succeed);
    }

    /** Multiblocks of other mods show the same storage at several blocks. */
    private static void twoPorts(GameTestHelper helper) {
        SimpleEnergyHandler from = battery(helper, at(2, 0, 4), 100_000);
        BATTERIES.put(helper.absolutePos(at(3, 0, 4)), from);
        helper.setBlock(at(3, 0, 4), Blocks.EMERALD_BLOCK);
        SimpleEnergyHandler to = battery(helper, at(5, 0, 5), 0);
        line(helper, Machines.FLUX_CONDUIT.get(), at(2, 0, 5), at(4, 0, 5));
        out(helper, at(2, 0, 5), Direction.NORTH);
        helper.onEachTick(() -> equal(helper, from.getAmountAsInt() + to.getAmountAsInt(), 100_000, "energy"));
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(to.getAmountAsInt() >= 50_000, "2,000 FE per tick should arrive, but in 30 ticks only " + to.getAmountAsInt());
            helper.succeed();
        });
    }

    /** Three batteries, each emptied and filled by the same line: comes to rest, nothing made and nothing lost. */
    private static void batteryRing(GameTestHelper helper) {
        SimpleEnergyHandler[] all = {battery(helper, at(1, 0, 4), 30_000), battery(helper, at(4, 0, 4), 0), battery(helper, at(7, 0, 4), 5_000)};
        line(helper, Machines.FLUX_CONDUIT.get(), at(1, 0, 5), at(7, 0, 5));
        line(helper, Machines.FLUX_CONDUIT.get(), at(1, 1, 4), at(7, 1, 4));
        helper.setBlock(at(1, 1, 5), Machines.FLUX_CONDUIT.get());
        for (int x : new int[] {1, 4, 7}) out(helper, at(x, 0, 5), Direction.NORTH);
        int[] last = new int[3];
        helper.onEachTick(() -> {
            equal(helper, all[0].getAmountAsInt() + all[1].getAmountAsInt() + all[2].getAmountAsInt(), 35_000, "energy");
            for (int i = 0; i < 3; i++) {
                int now = all[i].getAmountAsInt();
                if (helper.getTick() > 120) equal(helper, now, last[i], "battery " + i + ", which should be at rest,");
                last[i] = now;
            }
        });
        helper.runAfterDelay(180, helper::succeed);
    }

    /** A node empties the chest that the pipe fills, and pushes into that very pipe. */
    private static void nodes(GameTestHelper helper) {
        Container chest = chest(helper, at(2, 0, 4), Items.DIRT, 100), other = chest(helper, at(7, 0, 4), Items.AIR, 0);
        line(helper, Pipes.ITEM_PIPE.get(), at(3, 0, 4), at(6, 0, 4));
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        BlockPos host = helper.absolutePos(at(2, 0, 4)), pipe = helper.absolutePos(at(4, 0, 4));
        Nodes.put(level, new Node(host, Direction.UP, Blocks.BARREL, DyeColor.CYAN, owner, Map.of()));
        Networks networks = Networks.of(level.getServer());
        Channel channel = networks.addChannel(networks.get(owner), "test", DyeColor.CYAN, Kind.ITEM);
        Nodes.put(level, new Node(host, Direction.UP, Blocks.BARREL, DyeColor.CYAN, owner, Map.of(channel.id(), Link.OFF.withMode(Mode.EXTRACT))));
        Nodes.put(level, new Node(pipe, Direction.UP, Pipes.ITEM_PIPE.get(), DyeColor.CYAN, owner, Map.of(channel.id(), Link.OFF.withMode(Mode.INSERT))));
        helper.onEachTick(() -> equal(helper, chest.countItem(Items.DIRT) + other.countItem(Items.DIRT), 100, "dirt"));
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(other.countItem(Items.DIRT) > 30, "a node should be able to use a pipe: " + other.countItem(Items.DIRT));
            // The pipe goes, the node falls off, once.
            helper.setBlock(at(4, 0, 4), Blocks.AIR);
        });
        helper.runAfterDelay(140, () -> {
            equal(helper, Nodes.on(level, pipe).size(), 0, "nodes on air");
            helper.succeed();
        });
    }

    // ---- ichor ----

    /** Creative source, pipe, cradle, pipe, cradle. */
    private static void ichorWay(GameTestHelper helper) {
        helper.setBlock(at(1, 0, 4), CreativeSources.ICHOR.get());
        helper.setBlock(at(2, 0, 4), Pipes.FLUID_PIPE.get());
        CradleBlockEntity first = IchorTests.cradle(helper, at(3, 0, 4)), second = IchorTests.cradle(helper, at(6, 0, 4));
        helper.runAfterDelay(170, () -> {
            equal(helper, first.ichor(), CradleBlockEntity.CAPACITY, "ichor from the source through a pipe");
            helper.setBlock(at(2, 0, 4), Blocks.AIR);
            line(helper, Pipes.FLUID_PIPE.get(), at(4, 0, 4), at(5, 0, 4));
            out(helper, at(4, 0, 4), Direction.WEST);
        });
        helper.onEachTick(() -> {
            if (helper.getTick() > 171) equal(helper, first.ichor() + second.ichor(), CradleBlockEntity.CAPACITY, "ichor");
        });
        helper.runAfterDelay(290, () -> {
            helper.assertTrue(second.ichor() >= 4_000, "from cradle to cradle: " + second.ichor());
            helper.succeed();
        });
    }

    /** Left: a cradle is broken while a pipe fills it. Right: a culture eats while a pipe drains the same basin. */
    private static void cradleBroken(GameTestHelper helper) {
        FluidStacksResourceHandler from = new FluidStacksResourceHandler(1, 10_000);
        from.set(0, Ichor.resource(), 10_000);
        TANKS.put(helper.absolutePos(at(1, 0, 2)), from);
        helper.setBlock(at(1, 0, 2), Blocks.DIAMOND_BLOCK);
        helper.setBlock(at(2, 0, 2), Pipes.FLUID_PIPE.get());
        CradleBlockEntity cradle = IchorTests.cradle(helper, at(3, 0, 2));
        out(helper, at(2, 0, 2), Direction.WEST);

        CradleBlockEntity growing = IchorTests.cradle(helper, at(3, 0, 6));
        growing.fill(1_500);
        growing.insert(new ItemStack(Cradle.SYMBIOTE_SPORE.get()));
        FluidStacksResourceHandler drain = tank(helper, at(1, 0, 6), 10_000, 0);
        helper.setBlock(at(2, 0, 6), Pipes.FLUID_PIPE.get());
        out(helper, at(2, 0, 6), Direction.EAST);
        helper.onEachTick(() -> {
            if (growing.culture() != null) equal(helper, growing.ichor() + drain.getAmountAsLong(0) + growing.culture().growth() * 4 / 3, 1_500, "left + drained + eaten");
        });
        int[] filled = {0}, points = {0};
        helper.runAfterDelay(45, () -> {
            int inside = filled[0] = cradle.ichor();
            equal(helper, inside + from.getAmountAsLong(0), 10_000, "ichor before");
            helper.assertTrue(inside >= 1_000, "nothing arrived");
            helper.getLevel().destroyBlock(helper.absolutePos(at(3, 1, 2)), true); // the glass
            points[0] = helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new net.minecraft.world.phys.AABB(helper.absolutePos(at(3, 0, 2))).inflate(2)).stream()
                    .mapToInt(ExperienceOrb::getValue).sum();
        });
        helper.runAfterDelay(75, () -> {
            equal(helper, from.getAmountAsLong(0), 10_000 - filled[0], "ichor that stays in the tank");
            helper.assertTrue(points[0] <= filled[0] / Cradle.MB_PER_XP, points[0] + " points for " + filled[0] + " mB");
            helper.succeed();
        });
    }

    private static void click(ServerPlayer player, GameTestHelper helper, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    private static void buckets(GameTestHelper helper) {
        CradleBlockEntity cradle = IchorTests.cradle(helper, at(4, 0, 4));
        cradle.fill(2_000);
        ServerPlayer player = Tests.player(helper, at(4, 0, 2));
        player.setGameMode(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Ichor.BUCKET.get()));
        click(player, helper, at(4, 0, 4));
        equal(helper, cradle.ichor(), 3_000, "poured in, in creative");
        helper.assertTrue(player.getMainHandItem().is(Ichor.BUCKET), "the bucket stays full in creative");
        player.getInventory().clearContent();
        player.setGameMode(GameType.ADVENTURE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        click(player, helper, at(4, 0, 4));
        long full = player.getInventory().countItem(Ichor.BUCKET.get());
        equal(helper, cradle.ichor() + full * 1_000, 3_000, "ichor in adventure mode");
        Tests.remove(player);
        // A dispenser with an empty bucket takes a source, and only one.
        helper.setBlock(at(1, 0, 6), Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        Container dispenser = container(helper, at(1, 0, 6));
        dispenser.setItem(0, new ItemStack(Items.BUCKET, 2));
        helper.setBlock(at(2, 0, 6), Ichor.BLOCK.get());
        helper.setBlock(at(1, 1, 6), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(20, () -> {
            equal(helper, dispenser.countItem(Ichor.BUCKET.get()), 1, "full buckets");
            equal(helper, dispenser.countItem(Items.BUCKET), 1, "empty buckets");
            helper.assertFalse(helper.getLevel().getFluidState(helper.absolutePos(at(2, 0, 6))).isSource(), "the source is gone");
            helper.succeed();
        });
    }

    // ---- shapes and data ----

    /** One pipe that takes from the west, is off to the north and up, and fills the east. In all 12 ways to turn it. */
    private static void structure(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = at(1, 1, 1);
        for (Direction side : Direction.values()) helper.setBlock(middle.relative(side), Blocks.BARREL);
        helper.setBlock(middle, Pipes.ITEM_PIPE.get());
        PipeBlockEntity<?> pipe = pipe(helper, middle);
        pipe.setEnd(Direction.WEST, PipeEnd.OUT);
        pipe.setEnd(Direction.UP, PipeEnd.OFF);
        pipe.setEnd(Direction.NORTH, PipeEnd.OFF);
        StructureTemplate template = StructureTemplate.createFromWorld(level, helper.absolutePos(BlockPos.ZERO), new Vec3i(3, 3, 3), "?", false, List.of());
        BlockPos at = helper.absolutePos(at(5, 1, 5));
        int turn = 0;
        for (Mirror mirror : Mirror.values()) for (Rotation rotation : Rotation.values()) {
            helper.runAfterDelay(2 + turn * 5L, () -> {
                BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1)).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
                StructurePlaceSettings settings = new StructurePlaceSettings().setMirror(mirror).setRotation(rotation);
                BlockPos corner = at.subtract(StructureTemplate.calculateRelativePosition(settings, middle));
                helper.assertTrue(template.placeInWorld(level, corner, corner, settings, level.getRandom(), Block.UPDATE_ALL), "placed");
            });
            helper.runAfterDelay(5 + turn * 5L, () -> {
                PipeBlockEntity<?> turned = (PipeBlockEntity<?>) level.getBlockEntity(at);
                for (Direction side : Direction.values()) {
                    PipeEnd should = side == Direction.WEST ? PipeEnd.OUT : side == Direction.UP || side == Direction.NORTH ? PipeEnd.OFF : PipeEnd.IN;
                    Direction now = rotation.rotate(mirror.mirror(side));
                    helper.assertTrue(turned.end(now) == should, mirror + " " + rotation + ": " + now + " should be " + should + " but is " + turned.end(now));
                    helper.assertTrue(level.getBlockState(at).getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(now)) == (should != PipeEnd.OFF), "the shape at " + now);
                }
            });
            turn++;
        }
        helper.runAfterDelay(10 + turn * 5L, helper::succeed);
    }

    private static void oldData(GameTestHelper helper) {
        SimpleEnergyHandler near = battery(helper, at(2, 0, 4), 5_000);
        helper.setBlock(at(3, 0, 4), Machines.FLUX_CONDUIT.get());
        PipeBlockEntity<?> pipe = pipe(helper, at(3, 0, 4));
        pipe.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), new CompoundTag()));
        for (Direction side : Direction.values()) helper.assertTrue(pipe.end(side) == PipeEnd.IN, "without data an end is in");
        CompoundTag broken = new CompoundTag();
        broken.putInt("ends", -1);
        pipe.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), broken));
        for (Direction side : Direction.values()) helper.assertTrue(pipe.end(side) == PipeEnd.OFF, "nonsense is off");
        equal(helper, near.getAmountAsInt(), 5_000, "energy");
        helper.succeed();
    }

    // ---- sides, pushing, breaking ----

    /** Dropper and hopper push into a line that has room for only a few. */
    private static void fullLine(GameTestHelper helper) {
        Container to = chest(helper, at(5, 0, 4), Items.STICK, 27 * 64);
        to.setItem(3, new ItemStack(Items.DIRT, 60));
        line(helper, Pipes.ITEM_PIPE.get(), at(3, 0, 4), at(4, 0, 4));
        helper.setBlock(at(2, 0, 4), Blocks.DROPPER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        helper.setBlock(at(3, 1, 4), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        Container dropper = container(helper, at(2, 0, 4)), hopper = container(helper, at(3, 1, 4));
        dropper.setItem(0, new ItemStack(Items.DIRT, 5));
        hopper.setItem(0, new ItemStack(Items.DIRT, 5));
        for (int i = 0; i < 10; i++) {
            helper.runAfterDelay(5 + i * 10L, () -> helper.setBlock(at(1, 0, 4), Blocks.REDSTONE_BLOCK));
            helper.runAfterDelay(10 + i * 10L, () -> helper.setBlock(at(1, 0, 4), Blocks.AIR));
        }
        helper.onEachTick(() -> {
            equal(helper, to.countItem(Items.DIRT) + dropper.countItem(Items.DIRT) + hopper.countItem(Items.DIRT), 70, "dirt");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).isEmpty(), "nothing may be thrown on the ground");
        });
        helper.runAfterDelay(110, helper::succeed);
    }

    /** Water and ichor in two lines that touch each other but were separated. */
    private static void sideBySide(GameTestHelper helper) {
        FluidStacksResourceHandler water = tank(helper, at(1, 0, 4), 10_000, 3_000), toWater = tank(helper, at(6, 0, 4), 10_000, 0);
        FluidStacksResourceHandler ichor = tank(helper, at(1, 0, 5), 10_000, 0), toIchor = tank(helper, at(6, 0, 5), 10_000, 0);
        ichor.set(0, Ichor.resource(), 3_000);
        for (int x = 2; x < 6; x++) {
            helper.setBlock(at(x, 0, 4), Pipes.FLUID_PIPE.get());
            helper.setBlock(at(x, 0, 5), Pipes.FLUID_PIPE.get());
            pipe(helper, at(x, 0, 4)).setEnd(Direction.SOUTH, PipeEnd.OFF);
            pipe(helper, at(x, 0, 5)).setEnd(Direction.NORTH, PipeEnd.OFF);
        }
        out(helper, at(2, 0, 4), Direction.WEST);
        out(helper, at(2, 0, 5), Direction.WEST);
        helper.runAfterDelay(100, () -> {
            equal(helper, toWater.getAmountAsLong(0), 3_000, "water");
            equal(helper, toIchor.getAmountAsLong(0), 3_000, "ichor");
            helper.assertTrue(toWater.getResource(0).is(Fluids.WATER) && Ichor.is(toIchor.getResource(0)), "each its own");
            equal(helper, water.getAmountAsLong(0) + ichor.getAmountAsLong(0), 0, "left");
            helper.succeed();
        });
    }

    /** The first tank that gets something removes a pipe of the line it comes from, in the middle of the transfer. */
    private static void brokenInside(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = helper.absolutePos(at(3, 0, 4));
        FluidStacksResourceHandler from = tank(helper, at(1, 0, 4), 10_000, 5_000), far = tank(helper, at(5, 0, 4), 10_000, 0);
        FluidStacksResourceHandler evil = new FluidStacksResourceHandler(1, 10_000) {
            @Override
            public int insert(int index, FluidResource what, int amount, TransactionContext transaction) {
                level.setBlockAndUpdate(middle, Blocks.AIR.defaultBlockState());
                return super.insert(index, what, amount, transaction);
            }
        };
        TANKS.put(helper.absolutePos(at(2, 0, 5)), evil);
        helper.setBlock(at(2, 0, 5), Blocks.DIAMOND_BLOCK);
        line(helper, Pipes.FLUID_PIPE.get(), at(2, 0, 4), at(4, 0, 4));
        out(helper, at(2, 0, 4), Direction.WEST);
        helper.onEachTick(() -> equal(helper, from.getAmountAsLong(0) + evil.getAmountAsLong(0) + far.getAmountAsLong(0), 5_000, "water"));
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(evil.getAmountAsLong(0) > 1_000, "it goes on: " + evil.getAmountAsLong(0));
            helper.succeed();
        });
    }

    /** A cauldron takes whole buckets, the tank beside it anything. Both get filled in the end, nothing is lost on the way. */
    private static void tankAndCauldron(GameTestHelper helper) {
        FluidStacksResourceHandler from = tank(helper, at(1, 0, 4), 10_000, 5_000), to = tank(helper, at(4, 0, 4), 2_500, 0);
        line(helper, Pipes.FLUID_PIPE.get(), at(2, 0, 4), at(3, 0, 4));
        helper.setBlock(at(3, 0, 5), Blocks.CAULDRON);
        out(helper, at(2, 0, 4), Direction.WEST);
        helper.onEachTick(() -> {
            int cauldron = helper.getBlockState(at(3, 0, 5)).is(Blocks.WATER_CAULDRON) ? 1_000 : 0;
            equal(helper, from.getAmountAsLong(0) + to.getAmountAsLong(0) + cauldron, 5_000, "water");
        });
        helper.runAfterDelay(200, () -> {
            helper.assertBlockPresent(Blocks.WATER_CAULDRON, at(3, 0, 5));
            equal(helper, from.getAmountAsLong(0), 1_500, "water left");
            helper.succeed();
        });
    }

    // ---- the edge of the loaded world ----

    private static boolean there(ServerLevel level, int x, int z) {
        return level.getChunkSource().getChunkNow(x, z) != null;
    }

    /**
     * One forced chunk keeps two around it loaded. In the outermost of them: a pipe beside a double chest whose other half is in the next chunk.
     * Whoever asks such a chest for its connection loads that chunk.
     */
    private static void chunkEdge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int cx = 300, cz = 300, y = 100;
        BlockPos chest = new BlockPos((cx + 2) * 16 + 15, y, cz * 16 + 8), barrel = chest.west(2);
        long outside = ChunkPos.pack(cx + 3, cz);
        for (int i = 0; i < 4; i++) level.setChunkForced(cx + i, cz, true);
        int[] step = {0}, waited = {0};
        BlockEntity[] leaving = new BlockEntity[1];
        helper.onEachTick(() -> {
            int before = step[0];
            helper.assertTrue(++waited[0] < 10_000, "stuck in step " + step[0]); // alone, the test server runs thousands of ticks per second
            switch (step[0]) {
                case 0 -> {
                    for (int i = 0; i < 4; i++) if (!there(level, cx + i, cz)) return;
                    BlockState[] halves = doubleChest();
                    level.setBlock(chest, halves[0], Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    level.setBlock(chest.east(), halves[1], Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
                    level.setBlockAndUpdate(chest.west(), Pipes.ITEM_PIPE.get().defaultBlockState());
                    step[0]++;
                }
                case 1 -> {
                    if (waited[0] < 5) return;
                    for (int slot = 0; slot < 27; slot++) ((Container) level.getBlockEntity(chest)).setItem(slot, new ItemStack(Items.DIRT, 64));
                    for (int i = 1; i < 4; i++) level.setChunkForced(cx + i, cz, false);
                    step[0]++;
                }
                case 2 -> {
                    if (there(level, cx + 3, cz)) return;
                    helper.assertTrue(there(level, cx + 2, cz), "the outermost chunk should be there");
                    LOADED.remove(outside);
                    ((PipeBlockEntity<?>) level.getBlockEntity(chest.west())).setEnd(Direction.EAST, PipeEnd.OUT);
                    step[0]++;
                }
                case 3 -> {
                    helper.assertFalse(LOADED.contains(outside) || there(level, cx + 3, cz), "pulling loaded a chunk");
                    if (waited[0] < 80) return;
                    leaving[0] = level.getBlockEntity(chest);
                    level.setChunkForced(cx, cz, false);
                    step[0]++;
                }
                case 4 -> { // everything goes, and only the part with the pipe comes back
                    level.getChunkSource().tick(() -> true, false);
                    if (!leaving[0].isRemoved()) return;
                    LOADED.remove(outside);
                    level.setChunkForced(cx, cz, true);
                    step[0]++;
                }
                case 5 -> {
                    helper.assertFalse(LOADED.contains(outside) || there(level, cx + 3, cz), "a pipe that was loaded loaded another chunk");
                    if (waited[0] < 100 || !there(level, cx + 2, cz)) return;
                    PipeBlockEntity<?> pipe = (PipeBlockEntity<?>) level.getBlockEntity(chest.west());
                    helper.assertTrue(pipe.getBlockState().getValue(PipeBlock.EAST) && pipe.end(Direction.EAST) == PipeEnd.OUT, "still connected");
                    for (int i = 1; i < 4; i++) level.setChunkForced(cx + i, cz, true);
                    step[0]++;
                }
                case 6 -> {
                    if (!there(level, cx + 3, cz) || ((Container) level.getBlockEntity(barrel)).countItem(Items.DIRT) < 24) return;
                    for (int i = 0; i < 4; i++) level.setChunkForced(cx + i, cz, false);
                    step[0]++;
                    helper.succeed();
                }
                default -> {}
            }
            if (step[0] != before) waited[0] = 0;
        });
    }

    /** A glowing line reaches out of the loaded world. When it goes dark, the far part must not be fetched for that. */
    private static void glowEdge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int cx = 320, cz = 300, y = 100;
        BlockPos start = new BlockPos(cx * 16 + 8, y, cz * 16 + 8), end = start.east(80);
        for (int i = 0; i < 6; i++) level.setChunkForced(cx + i, cz, true);
        SimpleEnergyHandler from = new SimpleEnergyHandler(10_000_000, 10_000, 10_000, 10_000_000), to = new SimpleEnergyHandler(100_000_000);
        BATTERIES.put(start.west(), from);
        BATTERIES.put(start.south(), to);
        int[] step = {0}, waited = {0};
        helper.onEachTick(() -> {
            int before = step[0];
            helper.assertTrue(++waited[0] < 10_000, "stuck in step " + step[0]);
            switch (step[0]) {
                case 0 -> {
                    for (int i = 0; i < 6; i++) if (!there(level, cx + i, cz)) return;
                    level.setBlockAndUpdate(start.west(), Blocks.EMERALD_BLOCK.defaultBlockState());
                    level.setBlockAndUpdate(start.south(), Blocks.EMERALD_BLOCK.defaultBlockState());
                    BlockPos.betweenClosed(start, end).forEach(pos -> level.setBlockAndUpdate(pos, Machines.FLUX_CONDUIT.get().defaultBlockState()));
                    ((PipeBlockEntity<?>) level.getBlockEntity(start)).setEnd(Direction.WEST, PipeEnd.OUT);
                    step[0]++;
                }
                case 1 -> {
                    if (level.getBlockState(end).getValue(FluxConduitBlock.FLOW) != 2) return;
                    for (int i = 1; i < 6; i++) level.setChunkForced(cx + i, cz, false);
                    step[0]++;
                }
                case 2 -> {
                    if (there(level, cx + 5, cz) || there(level, cx + 3, cz)) return;
                    from.set(0);
                    step[0]++;
                }
                case 3 -> {
                    helper.assertFalse(there(level, cx + 5, cz), "the glow loaded a chunk");
                    if (waited[0] < 100) return;
                    equal(helper, level.getBlockState(start).getValue(FluxConduitBlock.FLOW), 0, "glow near by");
                    PipeBlockEntity<?> near = (PipeBlockEntity<?>) level.getBlockEntity(start);
                    near.setEnd(Direction.UP, PipeEnd.OFF); // now the line is walked again, without its far part
                    helper.assertTrue(near.networkSize() < 81, "the far part is away");
                    for (int i = 1; i < 6; i++) level.setChunkForced(cx + i, cz, true);
                    step[0]++;
                }
                case 4 -> {
                    if (!there(level, cx + 5, cz) || level.getBlockState(end).getValue(FluxConduitBlock.FLOW) != 0) return;
                    helper.assertTrue(waited[0] < 2_000, "the line stays cut although its chunks are back"); // they come back without onLoad
                    if (((PipeBlockEntity<?>) level.getBlockEntity(start)).networkSize() != 81) return;
                    for (int i = 0; i < 6; i++) level.setChunkForced(cx + i, cz, false);
                    step[0]++;
                    helper.succeed();
                }
                default -> {}
            }
            if (step[0] != before) waited[0] = 0;
        });
    }

    // ---- size ----

    /** 2,048 pipes in one block: placed, walked, used, taken away. */
    private static void huge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int cx = 340, cz = 300;
        level.setChunkForced(cx, cz, true);
        BlockPos corner = new BlockPos(cx * 16, 100, cz * 16), opposite = corner.offset(15, 7, 15), from = corner.above(8), to = opposite.above();
        int[] ticks = {0};
        helper.onEachTick(() -> {
            if (ticks[0] == 0 && !level.shouldTickBlocksAt(corner)) return;
            int tick = ticks[0]++;
            if (tick == 0) {
                for (BlockPos pos : new BlockPos[] {from, to}) level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
                for (int slot = 0; slot < 27; slot++) ((Container) level.getBlockEntity(from)).setItem(slot, new ItemStack(Items.DIRT, 64));
                BlockPos.betweenClosed(corner, opposite).forEach(pos -> level.setBlockAndUpdate(pos, Pipes.ITEM_PIPE.get().defaultBlockState()));
            } else if (tick == 5) {
                PipeBlockEntity<?> pipe = (PipeBlockEntity<?>) level.getBlockEntity(from.below());
                pipe.setEnd(Direction.UP, PipeEnd.OUT);
                equal(helper, pipe.networkSize(), 2_048, "pipes in the line");
            } else if (tick == 60) {
                int left = ((Container) level.getBlockEntity(from)).countItem(Items.DIRT), arrived = ((Container) level.getBlockEntity(to)).countItem(Items.DIRT);
                helper.assertTrue(arrived >= 24, "arrived: " + arrived);
                equal(helper, left + arrived, 27 * 64, "dirt");
                BlockPos.betweenClosed(corner, opposite).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
                level.setChunkForced(cx, cz, false);
                helper.succeed();
            }
        });
    }

    private PipesAttackTests() {}
}
