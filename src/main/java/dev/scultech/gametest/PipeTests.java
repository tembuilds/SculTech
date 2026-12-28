package dev.scultech.gametest;

import dev.scultech.SculTech;
import dev.scultech.logistics.NodeThings;
import dev.scultech.logistics.Pipes;
import dev.scultech.machine.FluxConduitBlockEntity;
import dev.scultech.machine.Machines;
import dev.scultech.machine.PipeBlockEntity;
import dev.scultech.machine.PipeEnd;
import dev.scultech.machine.ResourcePipeBlockEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

@EventBusSubscriber(modid = SculTech.MODID)
final class PipeTests {
    static void add(Tests tests) {
        tests.test("pipe_chest_to_chest_without_wrench", 300, PipeTests::chestToChest);
        tests.test("pipe_partial_space_loses_nothing", 200, PipeTests::partialSpace);
        tests.test("pipe_two_targets_share", 200, PipeTests::share);
        tests.test("pipe_both_pulling_moves_nothing", 120, PipeTests::bothPull);
        tests.test("pipe_double_chest_does_not_go_round", 120, PipeTests::doubleChest);
        tests.test("pipe_broken_splits", 300, PipeTests::broken);
        tests.test("pipe_wrench", 300, PipeTests::wrench);
        tests.test("pipe_hoppers", 300, PipeTests::hoppers);
        tests.test("pipe_push_rollback_and_limit", 20, PipeTests::push);
        tests.test("pipe_fluid_tanks", 300, PipeTests::tanks);
        tests.test("pipe_fluid_never_mixes", 400, PipeTests::neverMixes);
        tests.test("pipe_fluid_cauldrons", 200, PipeTests::cauldrons);
        tests.test("pipe_conduit_pulls_only_when_told", 300, PipeTests::conduit);
        tests.test("pipe_drops", 60, PipeTests::drops);
        tests.test("pipe_unloaded_chunk", 2500, PipeTests::chunkBorder);
    }

    // ---- tanks and batteries for tests: blocks at positions we name here ----

    private static final Map<BlockPos, FluidStacksResourceHandler> TANKS = new HashMap<>();
    private static final Map<BlockPos, SimpleEnergyHandler> BATTERIES = new HashMap<>();

    @SubscribeEvent
    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, be, side) -> TANKS.get(pos), Blocks.DIAMOND_BLOCK);
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, be, side) -> BATTERIES.get(pos), Blocks.EMERALD_BLOCK);
    }

    private static FluidStacksResourceHandler tank(GameTestHelper helper, int x, int z, int slots, int capacity, Fluid fluid, int amount) {
        FluidStacksResourceHandler tank = new FluidStacksResourceHandler(slots, capacity);
        if (amount > 0) tank.set(0, FluidResource.of(fluid), amount);
        TANKS.put(helper.absolutePos(new BlockPos(x, 0, z)), tank);
        helper.setBlock(x, 0, z, Blocks.DIAMOND_BLOCK);
        return tank;
    }

    private static SimpleEnergyHandler battery(GameTestHelper helper, int x, int z, int energy) {
        SimpleEnergyHandler battery = new SimpleEnergyHandler(100_000, 1_000, 1_000, energy);
        BATTERIES.put(helper.absolutePos(new BlockPos(x, 0, z)), battery);
        helper.setBlock(x, 0, z, Blocks.EMERALD_BLOCK);
        return battery;
    }

    // ---- helpers ----

    private static Container chest(GameTestHelper helper, int x, int z, Item item, int count) {
        BlockPos pos = new BlockPos(x, 0, z);
        helper.setBlock(pos, Blocks.BARREL);
        Container chest = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        for (int slot = 0; count > 0; slot++, count -= 64) chest.setItem(slot, new ItemStack(item, Math.min(64, count)));
        return chest;
    }

    private static void pipes(GameTestHelper helper, Block pipe, int x0, int z0, int x1, int z1) {
        BlockPos.betweenClosed(x0, 0, z0, x1, 0, z1).forEach(pos -> helper.setBlock(pos.immutable(), pipe));
    }

    private static PipeBlockEntity<?> pipe(GameTestHelper helper, int x, int z) {
        return (PipeBlockEntity<?>) helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(x, 0, z)));
    }

    private static void out(GameTestHelper helper, int x, int z, Direction side) {
        pipe(helper, x, z).setEnd(side, PipeEnd.OUT);
    }

    /** What a right click of a player does, checks of the server included. */
    private static void click(GameTestHelper helper, ServerPlayer player, ItemStack stack, int x, int z, Direction side) {
        BlockPos pos = helper.absolutePos(new BlockPos(x, 0, z));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(0.45)), side, pos, false));
    }

    private static void wrench(GameTestHelper helper, ServerPlayer player, int x, int z, Direction side) {
        click(helper, player, new ItemStack(NodeThings.RESONATOR.get()), x, z, side);
    }

    private static void equal(GameTestHelper helper, long value, long expected, String what) {
        helper.assertTrue(value == expected, what + " should be " + expected + " but is " + value);
    }

    private static List<ItemStack> contents(Container chest) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) stacks.add(chest.getItem(slot).copy());
        return stacks;
    }

    private static boolean same(List<ItemStack> a, List<ItemStack> b) {
        for (int i = 0; i < a.size(); i++) if (!ItemStack.matches(a.get(i), b.get(i))) return false;
        return true;
    }

    // ---- items ----

    /** Placed by hand: the first pipe onto the full chest, the second onto the first, then the other chest. */
    private static void chestToChest(GameTestHelper helper) {
        Container from = chest(helper, 2, 4, Items.IRON_INGOT, 70);
        from.setItem(20, new ItemStack(Items.DIRT, 3));
        ServerPlayer player = Tests.player(helper, new BlockPos(3, 0, 6));
        player.setShiftKeyDown(true); // or the chest opens
        click(helper, player, new ItemStack(Pipes.ITEM_PIPE_ITEM.get()), 2, 4, Direction.EAST);
        click(helper, player, new ItemStack(Pipes.ITEM_PIPE_ITEM.get()), 3, 4, Direction.EAST);
        Container to = chest(helper, 5, 4, Items.AIR, 0);
        Tests.remove(player);
        helper.assertTrue(pipe(helper, 3, 4).end(Direction.WEST) == PipeEnd.OUT, "the first pipe should take out");
        helper.assertTrue(pipe(helper, 4, 4).end(Direction.EAST) == PipeEnd.IN, "the last pipe should put in");
        long start = helper.getTick();
        helper.onEachTick(() -> {
            equal(helper, from.countItem(Items.IRON_INGOT) + to.countItem(Items.IRON_INGOT), 70, "ingots");
            equal(helper, from.countItem(Items.DIRT) + to.countItem(Items.DIRT), 3, "dirt");
            int moved = to.countItem(Items.IRON_INGOT) + to.countItem(Items.DIRT);
            helper.assertTrue(moved <= 8 * (1 + (helper.getTick() - start) / 10), moved + " items are too many after " + (helper.getTick() - start) + " ticks");
        });
        helper.runAfterDelay(140, () -> helper.assertTrue(from.isEmpty(), "everything should have arrived"));
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(from.isEmpty(), "nothing may come back");
            helper.succeed();
        });
    }

    private static void partialSpace(GameTestHelper helper) {
        Container from = chest(helper, 2, 4, Items.COBBLESTONE, 40), to = chest(helper, 5, 4, Items.STICK, 27 * 64);
        to.setItem(7, new ItemStack(Items.COBBLESTONE, 53));
        pipes(helper, Pipes.ITEM_PIPE.get(), 3, 4, 4, 4);
        out(helper, 3, 4, Direction.WEST);
        helper.onEachTick(() -> equal(helper, from.countItem(Items.COBBLESTONE) + to.countItem(Items.COBBLESTONE), 93, "cobblestone"));
        helper.runAfterDelay(120, () -> {
            equal(helper, to.countItem(Items.COBBLESTONE), 64, "cobblestone that fits");
            equal(helper, to.countItem(Items.STICK), 26 * 64, "sticks");
            to.removeItemNoUpdate(0); // room again: it must wake up by itself
        });
        helper.runAfterDelay(180, () -> {
            equal(helper, from.countItem(Items.COBBLESTONE), 0, "cobblestone left");
            helper.succeed();
        });
    }

    private static void share(GameTestHelper helper) {
        Container from = chest(helper, 1, 4, Items.COBBLESTONE, 63);
        Container[] to = {chest(helper, 4, 4, Items.AIR, 0), chest(helper, 3, 5, Items.AIR, 0), chest(helper, 3, 3, Items.AIR, 0)};
        pipes(helper, Pipes.ITEM_PIPE.get(), 2, 4, 3, 4);
        out(helper, 2, 4, Direction.WEST);
        helper.runAfterDelay(130, () -> {
            equal(helper, from.countItem(Items.COBBLESTONE), 0, "left");
            for (Container chest : to) equal(helper, chest.countItem(Items.COBBLESTONE), 21, "a third");
            helper.succeed();
        });
    }

    private static void bothPull(GameTestHelper helper) {
        Container a = chest(helper, 2, 4, Items.COBBLESTONE, 10), b = chest(helper, 5, 4, Items.DIRT, 10);
        pipes(helper, Pipes.ITEM_PIPE.get(), 3, 4, 4, 4);
        out(helper, 3, 4, Direction.WEST);
        out(helper, 4, 4, Direction.EAST);
        helper.runAfterDelay(100, () -> {
            equal(helper, a.countItem(Items.COBBLESTONE), 10, "cobblestone");
            equal(helper, b.countItem(Items.DIRT), 10, "dirt");
            helper.succeed();
        });
    }

    private static void doubleChest(GameTestHelper helper) {
        var chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        for (ChestType type : new ChestType[] {ChestType.LEFT, ChestType.RIGHT}) {
            var half = chest.setValue(ChestBlock.TYPE, type);
            BlockPos first = new BlockPos(3, 0, 4);
            if (ChestBlock.getConnectedBlockPos(first, half).getX() == 4) {
                helper.setBlock(first, half);
                helper.setBlock(new BlockPos(4, 0, 4), chest.setValue(ChestBlock.TYPE, type.getOpposite()));
            }
        }
        helper.assertTrue(helper.getBlockState(new BlockPos(3, 0, 4)).getValue(ChestBlock.TYPE) != ChestType.SINGLE, "this should be a double chest");
        Container left = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(3, 0, 4))), right = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(4, 0, 4)));
        left.setItem(5, new ItemStack(Items.COBBLESTONE, 40));
        right.setItem(5, new ItemStack(Items.DIRT, 40));
        List<ItemStack> a = contents(left), b = contents(right);
        pipes(helper, Pipes.ITEM_PIPE.get(), 3, 5, 4, 5);
        out(helper, 3, 5, Direction.NORTH);
        helper.onEachTick(() -> helper.assertTrue(same(a, contents(left)) && same(b, contents(right)), "things go round in the double chest"));
        helper.runAfterDelay(100, helper::succeed);
    }

    private static void broken(GameTestHelper helper) {
        Container from = chest(helper, 1, 4, Items.COBBLESTONE, 640), to = chest(helper, 7, 4, Items.AIR, 0);
        pipes(helper, Pipes.ITEM_PIPE.get(), 2, 4, 6, 4);
        out(helper, 2, 4, Direction.WEST);
        int[] arrived = new int[1];
        helper.runAfterDelay(50, () -> {
            equal(helper, pipe(helper, 2, 4).networkSize(), 5, "pipes in the line");
            helper.setBlock(4, 0, 4, Blocks.AIR);
            arrived[0] = to.countItem(Items.COBBLESTONE);
            helper.assertTrue(arrived[0] > 0, "nothing arrived");
            equal(helper, pipe(helper, 2, 4).networkSize(), 2, "pipes on the left");
            equal(helper, pipe(helper, 6, 4).networkSize(), 2, "pipes on the right");
        });
        helper.runAfterDelay(120, () -> {
            equal(helper, to.countItem(Items.COBBLESTONE), arrived[0], "arrived through a gap");
            equal(helper, from.countItem(Items.COBBLESTONE), 640 - arrived[0], "left");
            helper.setBlock(4, 0, 4, Pipes.ITEM_PIPE.get());
        });
        helper.runAfterDelay(170, () -> {
            helper.assertTrue(to.countItem(Items.COBBLESTONE) > arrived[0], "it should go on after mending");
            equal(helper, from.countItem(Items.COBBLESTONE) + to.countItem(Items.COBBLESTONE), 640, "all");
            helper.succeed();
        });
    }

    /** One click turns an end; off stops it; between two pipes a click separates the lines, seen from both of them. */
    private static void wrench(GameTestHelper helper) {
        Container from = chest(helper, 2, 4, Items.COBBLESTONE, 640), to = chest(helper, 5, 4, Items.AIR, 0);
        pipes(helper, Pipes.ITEM_PIPE.get(), 3, 4, 4, 4);
        ServerPlayer player = Tests.player(helper, new BlockPos(3, 0, 6));
        int[] arrived = new int[1];
        helper.runAfterDelay(30, () -> {
            equal(helper, from.countItem(Items.COBBLESTONE), 640, "nothing moves before anybody says so");
            wrench(helper, player, 3, 4, Direction.WEST);
            helper.assertTrue(pipe(helper, 3, 4).end(Direction.WEST) == PipeEnd.OUT, "first click: out");
        });
        helper.runAfterDelay(70, () -> {
            arrived[0] = to.countItem(Items.COBBLESTONE);
            helper.assertTrue(arrived[0] > 0, "one click should be enough");
            wrench(helper, player, 3, 4, Direction.WEST);
            helper.assertTrue(pipe(helper, 3, 4).end(Direction.WEST) == PipeEnd.OFF, "second click: off");
            helper.assertBlockProperty(new BlockPos(3, 0, 4), PipeBlock.WEST, false);
            BlockPos at = helper.absolutePos(new BlockPos(3, 0, 4));
            helper.assertTrue(helper.getLevel().getBlockState(at).getShape(helper.getLevel(), at).min(Direction.Axis.X) < 0.25, "the cap should be there to click on");
        });
        helper.runAfterDelay(130, () -> {
            equal(helper, to.countItem(Items.COBBLESTONE), arrived[0], "arrived while off");
            wrench(helper, player, 3, 4, Direction.WEST);
            helper.assertTrue(pipe(helper, 3, 4).end(Direction.WEST) == PipeEnd.IN, "third click: in");
            helper.assertBlockProperty(new BlockPos(3, 0, 4), PipeBlock.WEST, true);
            wrench(helper, player, 3, 4, Direction.WEST);
            wrench(helper, player, 4, 4, Direction.WEST);
            helper.assertBlockProperty(new BlockPos(3, 0, 4), PipeBlock.EAST, false);
            helper.assertBlockProperty(new BlockPos(4, 0, 4), PipeBlock.WEST, false);
            equal(helper, pipe(helper, 3, 4).networkSize(), 1, "pipes after the split");
        });
        helper.runAfterDelay(190, () -> {
            equal(helper, to.countItem(Items.COBBLESTONE), arrived[0], "arrived while split");
            wrench(helper, player, 3, 4, Direction.EAST); // from the other side
            equal(helper, pipe(helper, 3, 4).networkSize(), 2, "pipes joined again");
        });
        helper.runAfterDelay(230, () -> {
            helper.assertTrue(to.countItem(Items.COBBLESTONE) > arrived[0], "it should go on");
            equal(helper, from.countItem(Items.COBBLESTONE) + to.countItem(Items.COBBLESTONE), 640, "all");
            Tests.remove(player);
            helper.succeed();
        });
    }

    /** Left: a hopper with nowhere to go, then a target. Right: two hoppers push into the same pipe and must not feed each other for ever. */
    private static void hoppers(GameTestHelper helper) {
        var hopper = Blocks.HOPPER.defaultBlockState();
        helper.setBlock(1, 0, 4, hopper.setValue(HopperBlock.FACING, Direction.EAST));
        helper.setBlock(2, 0, 4, Pipes.ITEM_PIPE.get());
        Container one = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(1, 0, 4)));
        one.setItem(0, new ItemStack(Items.COBBLESTONE, 5));
        helper.setBlock(5, 0, 1, hopper.setValue(HopperBlock.FACING, Direction.EAST));
        helper.setBlock(6, 0, 1, Pipes.ITEM_PIPE.get());
        helper.setBlock(7, 0, 1, hopper.setValue(HopperBlock.FACING, Direction.WEST));
        Container a = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(5, 0, 1))), b = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(7, 0, 1)));
        a.setItem(0, new ItemStack(Items.DIRT, 6));
        int[] settled = new int[1];
        helper.onEachTick(() -> equal(helper, a.countItem(Items.DIRT) + b.countItem(Items.DIRT), 6, "dirt"));
        helper.runAfterDelay(60, () -> {
            equal(helper, one.countItem(Items.COBBLESTONE), 5, "cobblestone with nowhere to go");
            chest(helper, 3, 4, Items.AIR, 0);
        });
        helper.runAfterDelay(150, () -> settled[0] = a.countItem(Items.DIRT));
        helper.onEachTick(() -> {
            if (helper.getTick() > 160) equal(helper, a.countItem(Items.DIRT), settled[0], "dirt in the first hopper, which should be at rest");
        });
        helper.runAfterDelay(220, () -> {
            Container to = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(3, 0, 4)));
            equal(helper, to.countItem(Items.COBBLESTONE), 5, "cobblestone from the hopper");
            equal(helper, one.countItem(Items.COBBLESTONE), 0, "cobblestone left in the hopper");
            helper.succeed();
        });
    }

    private static void push(GameTestHelper helper) {
        Container to = chest(helper, 4, 4, Items.AIR, 0);
        pipes(helper, Pipes.ITEM_PIPE.get(), 2, 4, 3, 4);
        helper.runAfterDelay(5, () -> {
            var port = ((ResourcePipeBlockEntity<?>) pipe(helper, 2, 4)).port(Direction.WEST);
            @SuppressWarnings("unchecked")
            var items = (net.neoforged.neoforge.transfer.ResourceHandler<ItemResource>) port;
            ItemResource dirt = ItemResource.of(Items.DIRT);
            try (Transaction tx = Transaction.openRoot()) {
                equal(helper, items.insert(dirt, 64, tx), 8, "pushed at once");
                equal(helper, items.insert(dirt, 64, tx), 0, "pushed after that");
            }
            equal(helper, to.countItem(Items.DIRT), 0, "after the rollback");
            try (Transaction tx = Transaction.openRoot()) {
                equal(helper, items.insert(dirt, 3, tx), 3, "pushed for real");
                equal(helper, items.extract(dirt, 3, tx), 0, "taken out of a pipe");
                tx.commit();
            }
            equal(helper, to.countItem(Items.DIRT), 3, "arrived");
            helper.succeed();
        });
    }

    // ---- fluids ----

    private static void tanks(GameTestHelper helper) {
        FluidStacksResourceHandler from = tank(helper, 1, 4, 1, 10_000, Fluids.WATER, 5_300);
        FluidStacksResourceHandler a = tank(helper, 4, 4, 1, 10_000, Fluids.WATER, 0), b = tank(helper, 3, 5, 1, 1_234, Fluids.WATER, 0);
        pipes(helper, Pipes.FLUID_PIPE.get(), 2, 4, 3, 4);
        out(helper, 2, 4, Direction.WEST);
        long start = helper.getTick();
        helper.onEachTick(() -> {
            equal(helper, from.getAmountAsLong(0) + a.getAmountAsLong(0) + b.getAmountAsLong(0), 5_300, "water");
            helper.assertTrue(5_300 - from.getAmountAsLong(0) <= 500 * (1 + (helper.getTick() - start) / 10), "too fast");
        });
        helper.runAfterDelay(160, () -> {
            equal(helper, from.getAmountAsLong(0), 0, "water left");
            equal(helper, b.getAmountAsLong(0), 1_234, "water in the small tank");
            helper.succeed();
        });
    }

    /** Water and lava at one line. The target could hold both, but only after the water has run dry the lava may come. */
    private static void neverMixes(GameTestHelper helper) {
        FluidStacksResourceHandler water = tank(helper, 1, 4, 1, 10_000, Fluids.WATER, 2_000), lava = tank(helper, 2, 5, 1, 10_000, Fluids.LAVA, 2_000);
        FluidStacksResourceHandler to = tank(helper, 4, 4, 2, 10_000, Fluids.WATER, 0);
        pipes(helper, Pipes.FLUID_PIPE.get(), 2, 4, 3, 4);
        out(helper, 2, 4, Direction.WEST);
        out(helper, 2, 4, Direction.SOUTH);
        long[] before = {2_000, 2_000}, last = {-1_000, -1_000};
        helper.onEachTick(() -> {
            long[] now = {water.getAmountAsLong(0), lava.getAmountAsLong(0)};
            for (int i = 0; i < 2; i++) {
                if (now[i] == before[i]) continue;
                last[i] = helper.getTick();
                helper.assertTrue(last[i] - last[1 - i] >= 40, "two fluids in one line at the same time");
            }
            System.arraycopy(now, 0, before, 0, 2);
            equal(helper, now[0] + now[1] + to.getAmountAsLong(0) + to.getAmountAsLong(1), 4_000, "all fluid");
        });
        helper.runAfterDelay(350, () -> {
            equal(helper, water.getAmountAsLong(0) + lava.getAmountAsLong(0), 0, "fluid left");
            helper.succeed();
        });
    }

    /** They only know whole buckets. */
    private static void cauldrons(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 0, 4), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        FluidStacksResourceHandler to = tank(helper, 3, 4, 1, 10_000, Fluids.WATER, 0);
        helper.setBlock(2, 0, 4, Pipes.FLUID_PIPE.get());
        out(helper, 2, 4, Direction.WEST);
        FluidStacksResourceHandler from = tank(helper, 5, 4, 1, 10_000, Fluids.LAVA, 2_500);
        helper.setBlock(6, 0, 4, Pipes.FLUID_PIPE.get());
        helper.setBlock(7, 0, 4, Blocks.CAULDRON);
        helper.setBlock(6, 0, 5, Blocks.CAULDRON);
        out(helper, 6, 4, Direction.WEST);
        helper.runAfterDelay(140, () -> {
            helper.assertBlockPresent(Blocks.CAULDRON, new BlockPos(1, 0, 4));
            equal(helper, to.getAmountAsLong(0), 1_000, "water from the cauldron");
            helper.assertBlockPresent(Blocks.LAVA_CAULDRON, new BlockPos(7, 0, 4));
            helper.assertBlockPresent(Blocks.LAVA_CAULDRON, new BlockPos(6, 0, 5));
            equal(helper, from.getAmountAsLong(0), 500, "lava left");
            helper.succeed();
        });
    }

    // ---- energy ----

    private static void conduit(GameTestHelper helper) {
        SimpleEnergyHandler from = battery(helper, 2, 4, 30_000), to = battery(helper, 5, 4, 0);
        pipes(helper, Machines.FLUX_CONDUIT.get(), 3, 4, 4, 4);
        ServerPlayer player = Tests.player(helper, new BlockPos(3, 0, 6));
        helper.onEachTick(() -> equal(helper, from.getAmountAsInt() + to.getAmountAsInt(), 30_000, "energy"));
        helper.runAfterDelay(40, () -> {
            equal(helper, to.getAmountAsInt(), 0, "a conduit does not pull by itself");
            wrench(helper, player, 3, 4, Direction.WEST);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(to.getAmountAsInt() >= 15_000, "1,000 FE per tick should flow, not " + to.getAmountAsInt());
            wrench(helper, player, 3, 4, Direction.WEST);
            FluxConduitBlockEntity conduit = (FluxConduitBlockEntity) pipe(helper, 3, 4);
            helper.assertTrue(conduit.port(Direction.WEST) == null, "a side that is off should take nothing");
            helper.assertBlockProperty(new BlockPos(3, 0, 4), PipeBlock.WEST, false);
        });
        int[] then = new int[1];
        helper.runAfterDelay(61, () -> then[0] = to.getAmountAsInt());
        helper.runAfterDelay(110, () -> {
            equal(helper, to.getAmountAsInt(), then[0], "energy that came while off");
            Tests.remove(player);
            helper.succeed();
        });
    }

    private static void drops(GameTestHelper helper) {
        helper.setBlock(2, 0, 4, Pipes.ITEM_PIPE.get());
        helper.setBlock(6, 0, 4, Pipes.FLUID_PIPE.get());
        for (int x : new int[] {2, 6}) helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(x, 0, 4)), true);
        helper.succeedWhen(() -> {
            helper.assertItemEntityPresent(Pipes.ITEM_PIPE_ITEM.get());
            helper.assertItemEntityPresent(Pipes.FLUID_PIPE_ITEM.get());
        });
    }

    // ---- chunks ----

    /** As in the test of the conduits: two chests three chunks apart, the far one is really unloaded, and both come back from the disk. */
    private static void chunkBorder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int cx = 240, cz = 200, y = 100;
        BlockPos left = new BlockPos(cx * 16 + 12, y, cz * 16 + 8), right = new BlockPos(cx * 16 + 51, y, cz * 16 + 8);
        for (int i = 0; i < 4; i++) level.setChunkForced(cx + i, cz, true);
        int[] step = {0}, waited = {0}, noted = {0};
        BlockEntity[] leaving = new BlockEntity[1];
        helper.onEachTick(() -> {
            boolean near = level.getChunkSource().getChunkNow(cx, cz) != null, far = level.getChunkSource().getChunkNow(cx + 3, cz) != null;
            helper.assertTrue(++waited[0] < 1000, "stuck in step " + step[0] + ", far chunk there: " + far);
            int before = step[0];
            switch (step[0]) {
                case 0 -> {
                    if (!near || !far) return;
                    level.setBlockAndUpdate(left, Blocks.BARREL.defaultBlockState());
                    level.setBlockAndUpdate(right, Blocks.BARREL.defaultBlockState());
                    for (int x = left.getX() + 1; x < right.getX(); x++) level.setBlockAndUpdate(new BlockPos(x, y, left.getZ()), Pipes.ITEM_PIPE.get().defaultBlockState());
                    ((PipeBlockEntity<?>) level.getBlockEntity(left.east())).setEnd(Direction.WEST, PipeEnd.OUT);
                    ((Container) level.getBlockEntity(left)).setItem(0, new ItemStack(Items.DIRT, 20));
                    step[0]++;
                }
                case 1 -> {
                    if (count(level, right) < 20) return;
                    equal(helper, count(level, left), 0, "dirt left");
                    leaving[0] = level.getBlockEntity(right);
                    for (int i = 0; i < 4; i++) level.setChunkForced(cx + i, cz, false);
                    step[0]++;
                }
                case 2 -> { // everything goes, then only the near chest comes back
                    level.getChunkSource().tick(() -> true, false);
                    if (!leaving[0].isRemoved()) return;
                    if (!near) {
                        level.setChunkForced(cx, cz, true);
                        return;
                    }
                    if (far) return;
                    noted[0] = count(level, left);
                    ((Container) level.getBlockEntity(left)).setItem(3, new ItemStack(Items.DIRT, 30));
                    step[0]++;
                }
                case 3 -> {
                    if (waited[0] < 60) return;
                    helper.assertTrue(!far, "the line must not load the chunk");
                    helper.assertTrue(((PipeBlockEntity<?>) level.getBlockEntity(left.east())).end(Direction.WEST) == PipeEnd.OUT, "the end should be saved");
                    equal(helper, count(level, left), noted[0] + 30, "dirt that waits for the other chunk");
                    for (int i = 1; i < 4; i++) level.setChunkForced(cx + i, cz, true);
                    step[0]++;
                }
                case 4 -> {
                    if (!far || count(level, right) < 50) return;
                    equal(helper, count(level, left), 0, "dirt left behind");
                    equal(helper, count(level, right), 50, "dirt in the reloaded chest");
                    for (int i = 0; i < 4; i++) level.setChunkForced(cx + i, cz, false);
                    step[0]++;
                    helper.succeed();
                }
                default -> waited[0] = 0;
            }
            if (step[0] != before) waited[0] = 0;
        });
    }

    private static int count(ServerLevel level, BlockPos chest) {
        return ((Container) level.getBlockEntity(chest)).countItem(Items.DIRT);
    }
}
