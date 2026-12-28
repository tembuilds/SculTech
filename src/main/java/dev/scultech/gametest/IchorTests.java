package dev.scultech.gametest;

import dev.scultech.SculTech;
import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.CradleBlock;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.creative.CreativeSources;
import dev.scultech.logistics.Ichor;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Ichor as a fluid: every mB that leaves one place arrives in another. */
@EventBusSubscriber(modid = SculTech.MODID)
final class IchorTests {
    private static final BlockPos AT = new BlockPos(4, 0, 4);

    static void add(Tests tests) {
        tests.test("ichor_cradle_exact_amounts", 20, IchorTests::amounts);
        tests.test("ichor_cradle_rollback", 40, IchorTests::rollback);
        tests.test("ichor_cradle_growing_and_extracting", 60, IchorTests::growing);
        tests.test("ichor_cradle_buckets", 40, IchorTests::buckets);
        tests.test("ichor_bucket_in_the_world", 180, IchorTests::world);
        tests.test("ichor_dispenser", 60, IchorTests::dispenser);
        tests.test("ichor_source_fills_and_gives", 40, IchorTests::source);
        tests.test("ichor_wading_is_slow_and_harmless", 80, IchorTests::wading);
    }

    // ---- a tank for tests: diamond blocks at positions we name here ----

    private static final Map<BlockPos, FluidStacksResourceHandler> TANKS = new HashMap<>();

    @SubscribeEvent
    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, be, side) -> TANKS.get(pos), Blocks.DIAMOND_BLOCK);
    }

    private static FluidStacksResourceHandler tank(GameTestHelper helper, BlockPos pos, int capacity) {
        FluidStacksResourceHandler tank = new FluidStacksResourceHandler(1, capacity);
        TANKS.put(helper.absolutePos(pos), tank);
        helper.setBlock(pos, Blocks.DIAMOND_BLOCK);
        return tank;
    }

    // ---- helpers ----

    static CradleBlockEntity cradle(GameTestHelper helper, BlockPos pos) {
        BlockState state = Cradle.INCUBATION_CRADLE.get().defaultBlockState();
        helper.getLevel().setBlock(helper.absolutePos(pos), state, 2 | 16);
        helper.getLevel().setBlock(helper.absolutePos(pos.above()), state.setValue(CradleBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        return helper.getBlockEntity(pos, CradleBlockEntity.class);
    }

    private static ResourceHandler<FluidResource> fluids(GameTestHelper helper, BlockPos pos, Direction side) {
        ResourceHandler<FluidResource> found = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), side);
        helper.assertTrue(found != null, "no connection at " + pos + " " + side);
        return found;
    }

    private static int insert(ResourceHandler<FluidResource> into, FluidResource what, int amount) {
        try (Transaction transaction = Transaction.openRoot()) {
            int moved = into.insert(what, amount, transaction);
            transaction.commit();
            return moved;
        }
    }

    private static int extract(ResourceHandler<FluidResource> from, FluidResource what, int amount) {
        try (Transaction transaction = Transaction.openRoot()) {
            int moved = from.extract(what, amount, transaction);
            transaction.commit();
            return moved;
        }
    }

    private static void equal(GameTestHelper helper, int expected, int actual, String what) {
        helper.assertTrue(expected == actual, what + ": " + actual + " instead of " + expected);
    }

    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    private static void holds(GameTestHelper helper, ServerPlayer player, Item item, int count) {
        equal(helper, count, player.getInventory().countItem(item), "how many " + item);
    }

    // ---- the tests ----

    private static void amounts(GameTestHelper helper) {
        CradleBlockEntity cradle = cradle(helper, AT);
        FluidResource ichor = Ichor.resource();
        helper.assertTrue(Ichor.is(ichor) && !Ichor.is(FluidResource.of(Fluids.WATER)), "the tag");
        for (BlockPos half : new BlockPos[] {AT, AT.above()}) {
            for (Direction side : Direction.values()) helper.assertTrue(fluids(helper, half, side) == cradle.tank, "one tank for both halves and all sides");
        }
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(AT), null) == cradle.tank, "without a side too");
        ResourceHandler<FluidResource> glass = fluids(helper, AT.above(), Direction.UP), basin = fluids(helper, AT, Direction.DOWN);
        equal(helper, 0, insert(basin, FluidResource.of(Fluids.WATER), 1_000), "water");
        equal(helper, 0, insert(basin, FluidResource.of(Fluids.LAVA), 1_000), "lava");
        helper.assertFalse(basin.isValid(0, FluidResource.of(Fluids.WATER)), "water is not valid");
        equal(helper, 0, extract(basin, ichor, 1_000), "from an empty one");
        equal(helper, 1_234, insert(basin, ichor, 1_234), "inserted");
        equal(helper, 1_234, cradle.ichor(), "the same number");
        equal(helper, 0, extract(glass, FluidResource.of(Fluids.WATER), 1_000), "water out");
        equal(helper, 234, extract(glass, ichor, 234), "extracted");
        equal(helper, 1_000, glass.getAmountAsInt(0), "the same tank");
        equal(helper, 0, cradle.fill(6_500), "fill still works");
        equal(helper, 500, insert(glass, ichor, 600), "only what fits");
        equal(helper, 8_000, cradle.ichor(), "full");
        equal(helper, 0, insert(glass, ichor, 1), "into a full one");
        equal(helper, 8_000, extract(basin, ichor, 9_000), "never more than there is");
        helper.assertTrue(basin.getResource(0).isEmpty(), "an empty tank holds nothing");
        // Whoever still holds the tank of a cradle that is gone can lose nothing in it.
        helper.setBlock(AT, Blocks.AIR);
        equal(helper, 0, insert(basin, ichor, 100), "into a broken one");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(AT.above()), null) == null, "no connection left");
        helper.succeed();
    }

    private static void rollback(GameTestHelper helper) {
        CradleBlockEntity cradle = cradle(helper, AT);
        BlockPos beside = AT.east();
        helper.setBlock(beside.below(), Blocks.STONE);
        helper.setBlock(beside, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST));
        cradle.fill(2_000);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(10, () -> {
            int signal = helper.getBlockEntity(beside, ComparatorBlockEntity.class).getOutputSignal();
            equal(helper, 1 + 2_000 * 14 / 8_000, signal, "comparator");
            var chunk = level.getChunkAt(helper.absolutePos(AT));
            chunk.tryMarkSaved();
            try (Transaction outer = Transaction.openRoot()) {
                equal(helper, 5_000, cradle.tank.insert(Ichor.resource(), 5_000, outer), "inserted");
                try (Transaction inner = Transaction.open(outer)) {
                    equal(helper, 7_000, cradle.tank.extract(Ichor.resource(), 9_000, inner), "extracted");
                }
                equal(helper, 7_000, cradle.ichor(), "the inner one rolled back");
            }
            equal(helper, 2_000, cradle.ichor(), "all rolled back");
            helper.assertFalse(chunk.isUnsaved(), "nothing to save after a rollback");
            helper.runAfterDelay(5, () -> {
                equal(helper, signal, helper.getBlockEntity(beside, ComparatorBlockEntity.class).getOutputSignal(), "comparator after a rollback");
                equal(helper, 6_000, insert(cradle.tank, Ichor.resource(), 7_000), "committed");
                helper.assertTrue(chunk.isUnsaved(), "a commit is saved");
                helper.runAfterDelay(5, () -> {
                    equal(helper, 15, helper.getBlockEntity(beside, ComparatorBlockEntity.class).getOutputSignal(), "comparator when full");
                    helper.succeed();
                });
            });
        });
    }

    private static void growing(GameTestHelper helper) {
        CradleBlockEntity cradle = cradle(helper, AT);
        cradle.fill(1_000);
        cradle.insert(new ItemStack(Cradle.SYMBIOTE_SPORE.get()));
        int[] taken = {0};
        helper.onEachTick(() -> {
            taken[0] += extract(cradle.tank, Ichor.resource(), 30);
            equal(helper, 1_000, cradle.ichor() + taken[0] + cradle.culture().growth() * 4 / 3, "left + taken + eaten");
        });
        helper.runAfterDelay(50, () -> {
            equal(helper, 0, cradle.ichor(), "drained");
            helper.assertTrue(taken[0] > 750 && cradle.culture().growth() > 0, "both had some: " + taken[0] + ", " + cradle.culture().growth());
            helper.succeed();
        });
    }

    private static void buckets(GameTestHelper helper) {
        CradleBlockEntity cradle = cradle(helper, AT);
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Ichor.BUCKET.get()));
        click(helper, player, AT);
        equal(helper, 1_000, cradle.ichor(), "poured in");
        holds(helper, player, Items.BUCKET, 1);
        holds(helper, player, Ichor.BUCKET.get(), 0);
        // From a stack, at the glass.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET, 3));
        cradle.fill(1_500);
        click(helper, player, AT.above());
        click(helper, player, AT.above());
        equal(helper, 500, cradle.ichor(), "two buckets taken");
        holds(helper, player, Items.BUCKET, 1);
        holds(helper, player, Ichor.BUCKET.get(), 2);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "no screen while a bucket works");
        // Less than a bucket, or no room for one: nothing moves, the click opens the screen as it always did.
        click(helper, player, AT);
        equal(helper, 500, cradle.ichor(), "half a bucket stays");
        holds(helper, player, Items.BUCKET, 1);
        helper.assertTrue(player.containerMenu != player.inventoryMenu, "opens the screen");
        player.closeContainer();
        cradle.fill(6_600);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Ichor.BUCKET.get()));
        click(helper, player, AT);
        equal(helper, 7_100, cradle.ichor(), "no room for a whole bucket");
        helper.assertTrue(player.getMainHandItem().is(Ichor.BUCKET), "the bucket stays full");
        player.closeContainer();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        click(helper, player, AT);
        helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET) && cradle.ichor() == 7_100, "water stays in its bucket");
        Tests.remove(player);
        helper.succeed();
    }

    private static void world(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BucketItem bucket = Ichor.BUCKET.get();
        BlockPos a = new BlockPos(3, 0, 4), b = new BlockPos(5, 0, 4);
        for (BlockPos pos : new BlockPos[] {a, b}) {
            helper.assertTrue(bucket.emptyContents(null, level, helper.absolutePos(pos), null, new ItemStack(bucket)), "placed");
            helper.assertTrue(level.getFluidState(helper.absolutePos(pos)).isSourceOfType(Ichor.TAG), "a source of ichor");
        }
        helper.runAfterDelay(120, () -> {
            FluidState between = level.getFluidState(helper.absolutePos(new BlockPos(4, 0, 4)));
            helper.assertTrue(between.is(Ichor.TAG) && !between.isSource(), "it flows, but two sources make no third: " + between);
            helper.setBlock(a.above(), Blocks.WATER);
        });
        helper.runAfterDelay(150, () -> {
            helper.assertTrue(level.getFluidState(helper.absolutePos(a)).isSourceOfType(Ichor.TAG), "water from above does not wash it away");
            ItemStack taken = Ichor.BLOCK.get().pickupBlock(null, level, helper.absolutePos(b), level.getBlockState(helper.absolutePos(b)));
            helper.assertTrue(taken.is(bucket) && taken.getCount() == 1, "back in the bucket: " + taken);
            helper.assertFalse(level.getFluidState(helper.absolutePos(b)).isSource(), "and gone from the world");
            helper.succeed();
        });
    }

    private static void dispenser(GameTestHelper helper) {
        helper.setBlock(AT, Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING, Direction.EAST));
        var dispenser = helper.getBlockEntity(AT, net.minecraft.world.level.block.entity.DispenserBlockEntity.class);
        dispenser.setItem(0, new ItemStack(Ichor.BUCKET.get()));
        helper.setBlock(AT.above(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(AT.east())).isSourceOfType(Ichor.TAG), "poured out");
            helper.assertTrue(dispenser.countItem(Items.BUCKET) == 1 && dispenser.countItem(Ichor.BUCKET.get()) == 0, "an empty bucket is left");
            helper.succeed();
        });
    }

    private static void source(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 1, 4);
        FluidStacksResourceHandler empty = tank(helper, at.east(), 5_000), water = tank(helper, at.west(), 5_000);
        insert(water, FluidResource.of(Fluids.WATER), 700);
        helper.setBlock(at.below(), Blocks.CAULDRON);
        helper.setBlock(at.above(), CreativeSources.ICHOR.get()); // two next to each other leave each other alone
        CradleBlockEntity cradle = cradle(helper, at.north());
        helper.setBlock(at, CreativeSources.ICHOR.get());
        ResourceHandler<FluidResource> source = fluids(helper, at, Direction.UP);
        for (int i = 0; i < 3; i++) equal(helper, 1_000_000_000, extract(source, Ichor.resource(), 1_000_000_000), "never runs dry");
        equal(helper, 0, insert(source, Ichor.resource(), 1_000), "takes nothing");
        equal(helper, 0, extract(source, FluidResource.of(Fluids.WATER), 1_000), "gives only ichor");
        helper.runAfterDelay(10, () -> {
            equal(helper, 5_000, empty.getAmountAsInt(0), "the tank");
            helper.assertTrue(empty.getResource(0).equals(Ichor.resource()), "holds ichor");
            equal(helper, 700, water.getAmountAsInt(0), "the tank with water");
            helper.assertTrue(water.getResource(0).is(Fluids.WATER), "still holds water");
            equal(helper, CradleBlockEntity.CAPACITY, cradle.ichor(), "the cradle");
            helper.assertBlockPresent(Blocks.CAULDRON, at.below());
            // A new tank at the same place is noticed too.
            helper.setBlock(at.east(), Blocks.AIR);
            helper.runAfterDelay(5, () -> {
                CradleBlockEntity second = cradle(helper, at.east().below()); // touches with its glass only
                helper.runAfterDelay(5, () -> {
                    equal(helper, CradleBlockEntity.CAPACITY, second.ichor(), "through the glass");
                    helper.succeed();
                });
            });
        });
    }

    /** Two lanes side by side, ichor and water, and the same push in both. */
    private static void wading(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 5; z++) {
            boolean wall = x == 0 || x == 8 || z % 2 == 0;
            helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.GLASS.defaultBlockState() : z == 1 ? Ichor.BLOCK.get().defaultBlockState() : Blocks.WATER.defaultBlockState());
        }
        ServerPlayer player = Tests.player(helper, new BlockPos(1, 0, 1)), swimmer = Tests.player(helper, new BlockPos(1, 0, 3));
        player.setRemainingFireTicks(200);
        double from = player.getX();
        helper.onEachTick(() -> {
            for (ServerPlayer each : new ServerPlayer[] {player, swimmer}) {
                each.travel(new Vec3(1, 0, 0)); // sideways, looking south: towards the far wall
                each.doTick();
            }
        });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(player.isEyeInFluid(Ichor.TAG), "under the surface");
            helper.assertTrue(player.getHealth() == player.getMaxHealth() && player.getAirSupply() == player.getMaxAirSupply(), "neither hurt nor out of breath");
            helper.assertFalse(player.isOnFire(), "put out");
            double way = player.getX() - from, inWater = swimmer.getX() - from;
            helper.assertTrue(way > 0.5 && way < inWater * 0.7, "slower than water, but went " + way + " against " + inWater);
            Tests.remove(player);
            Tests.remove(swimmer);
            helper.succeed();
        });
    }

    private IchorTests() {}
}
