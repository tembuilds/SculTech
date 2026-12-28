package dev.scultech.gametest;

import dev.scultech.SculTech;
import dev.scultech.form.Wardrobe;
import dev.scultech.machine.Cooling;
import dev.scultech.machine.DiePressBlockEntity;
import dev.scultech.machine.FluxConduitBlock;
import dev.scultech.machine.FluxConduitBlockEntity;
import dev.scultech.machine.MachineBlock;
import dev.scultech.machine.Machines;
import dev.scultech.machine.ThermalDynamoBlockEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

@EventBusSubscriber(modid = SculTech.MODID)
final class MachineTests {
    static void add(Tests tests) {
        tests.test("machine_dynamo_totals", 1800, MachineTests::dynamoTotals);
        tests.test("machine_dynamo_wastes_nothing_when_full", 100, MachineTests::dynamoFull);
        tests.test("machine_dynamo_slots", 60, MachineTests::dynamoSlots);
        tests.test("machine_conduit_3_to_3", 100, MachineTests::threeToThree);
        tests.test("machine_conduit_loops", 100, MachineTests::loops);
        tests.test("machine_conduit_throughput", 60, MachineTests::throughput);
        tests.test("machine_conduit_cut_and_mended", 100, MachineTests::cut);
        tests.test("machine_conduit_batteries_do_not_ping_pong", 160, MachineTests::batteries);
        tests.test("machine_conduit_rollback", 20, MachineTests::rollback);
        tests.test("machine_conduit_glow", 200, MachineTests::glow);
        tests.test("machine_conduit_hundreds", 60, MachineTests::hundreds);
        tests.test("machine_conduit_chunk_border", 2500, MachineTests::chunkBorder);
        tests.test("machine_press_one_plate", 100, MachineTests::onePlate);
        tests.test("machine_press_waits_for_power", 200, MachineTests::waitsForPower);
        tests.test("machine_press_hoppers", 400, MachineTests::hoppers);
        tests.test("machine_press_sides", 20, MachineTests::sides);
        tests.test("machine_press_drops_and_saves", 40, MachineTests::dropsAndSaves);
        tests.test("machine_lost_item_keeps_the_rest", 20, MachineTests::lostItem);
    }

    // ---- a battery for tests: gold blocks at positions we name here ----

    private static final Map<BlockPos, SimpleEnergyHandler> BATTERIES = new HashMap<>();

    @SubscribeEvent
    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, be, side) -> BATTERIES.get(pos), Blocks.GOLD_BLOCK);
    }

    private static SimpleEnergyHandler battery(GameTestHelper helper, BlockPos pos, int energy) {
        SimpleEnergyHandler battery = new SimpleEnergyHandler(100_000, 1_000, 1_000, energy);
        BATTERIES.put(helper.absolutePos(pos), battery);
        helper.setBlock(pos, Blocks.GOLD_BLOCK);
        return battery;
    }

    // ---- helpers ----

    private static ThermalDynamoBlockEntity dynamo(GameTestHelper helper, int x, int y, int z, int energy) {
        BlockPos pos = new BlockPos(x, y, z);
        helper.setBlock(pos, Machines.THERMAL_DYNAMO.get());
        ThermalDynamoBlockEntity dynamo = helper.getBlockEntity(pos, ThermalDynamoBlockEntity.class);
        dynamo.energy.set(energy);
        return dynamo;
    }

    private static DiePressBlockEntity press(GameTestHelper helper, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        helper.setBlock(pos, Machines.DIE_PRESS.get());
        return helper.getBlockEntity(pos, DiePressBlockEntity.class);
    }

    private static void conduits(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1) {
        BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1).forEach(pos -> helper.setBlock(pos.immutable(), Machines.FLUX_CONDUIT.get()));
    }

    private static int sum(List<? extends dev.scultech.machine.MachineBlockEntity> machines) {
        return machines.stream().mapToInt(machine -> machine.energy.getAmountAsInt()).sum();
    }

    private static ItemResource item(Item item) {
        return ItemResource.of(item);
    }

    private static void equal(GameTestHelper helper, int value, int expected, String what) {
        helper.assertTrue(value == expected, what + " should be " + expected + " but is " + value);
    }

    // ---- dynamo ----

    /** One coal each, with all four kinds of cooling. Everything they make is taken out in every tick and counted. */
    private static void dynamoTotals(GameTestHelper helper) {
        List<ThermalDynamoBlockEntity> dynamos = new ArrayList<>();
        int[][] at = {{1, 1}, {7, 1}, {1, 7}, {7, 7}};
        for (Cooling cooling : Cooling.values()) {
            int x = at[cooling.ordinal()][0], z = at[cooling.ordinal()][1];
            switch (cooling) {
                case NONE -> {}
                case WATER -> { // in a basin, so that it stays there
                    helper.setBlock(x - 1, 0, z, Blocks.STONE);
                    helper.setBlock(x + 1, 0, z, Blocks.STONE);
                    helper.setBlock(x, 0, z - 1, Blocks.STONE);
                    helper.setBlock(x, 0, z + 1, Blocks.STONE);
                    helper.setBlock(x, 0, z, Blocks.WATER);
                }
                case PACKED_ICE -> helper.setBlock(x, 0, z, Blocks.PACKED_ICE);
                case BLUE_ICE -> {
                    helper.setBlock(x, 0, z, Blocks.PACKED_ICE); // the worse one must not add anything
                    helper.setBlock(x, 2, z, Blocks.BLUE_ICE);
                }
            }
            ThermalDynamoBlockEntity dynamo = dynamo(helper, x, 1, z, 0);
            dynamo.items.set(0, item(Items.COAL), 1);
            dynamos.add(dynamo);
        }
        int[] made = new int[4], ticks = new int[4];
        helper.onEachTick(() -> {
            for (int i = 0; i < 4; i++) {
                try (Transaction tx = Transaction.openRoot()) {
                    int got = dynamos.get(i).energy.extract(2_000, tx);
                    tx.commit();
                    made[i] += got;
                    if (got > 0) ticks[i]++;
                }
            }
        });
        helper.runAfterDelay(1700, () -> {
            int[] rates = {40, 60, 80, 120};
            for (int i = 0; i < 4; i++) {
                String who = Cooling.values()[i].name();
                equal(helper, ticks[i], 1600, "burn time with " + who);
                equal(helper, made[i], 1600 * rates[i], "FE from one coal with " + who);
                helper.assertTrue(!dynamos.get(i).isRunning(), "should be out by now");
            }
            helper.succeed();
        });
    }

    private static void dynamoFull(GameTestHelper helper) {
        ThermalDynamoBlockEntity full = dynamo(helper, 2, 0, 2, 49_990), nearly = dynamo(helper, 6, 0, 6, 49_800);
        full.items.set(0, item(Items.COAL), 3);
        nearly.items.set(0, item(Items.COAL), 3);
        helper.runAfterDelay(60, () -> {
            equal(helper, full.items.getAmountAsInt(0), 3, "coal in the full one");
            equal(helper, full.energy.getAmountAsInt(), 49_990, "energy of the full one");
            equal(helper, nearly.items.getAmountAsInt(0), 2, "coal in the other one");
            equal(helper, nearly.energy.getAmountAsInt(), 50_000, "energy of the other one");
            helper.assertTrue(!nearly.isRunning(), "should pause when full");
            equal(helper, nearly.signal(), 15, "comparator");
            helper.succeed();
        });
    }

    private static void dynamoSlots(GameTestHelper helper) {
        ThermalDynamoBlockEntity dynamo = dynamo(helper, 4, 1, 4, 0);
        try (Transaction tx = Transaction.openRoot()) {
            equal(helper, dynamo.itemsFor(Direction.UP).insert(item(Items.DIRT), 1, tx), 0, "dirt taken");
            equal(helper, dynamo.itemsFor(Direction.UP).insert(item(Items.LAVA_BUCKET), 1, tx), 1, "lava taken");
            equal(helper, dynamo.itemsFor(Direction.DOWN).extract(item(Items.LAVA_BUCKET), 1, tx), 0, "fuel given back below");
            tx.commit();
        }
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(dynamo.isRunning(), "should burn lava");
            try (Transaction tx = Transaction.openRoot()) {
                equal(helper, dynamo.itemsFor(Direction.DOWN).extract(item(Items.BUCKET), 1, tx), 1, "empty bucket out below");
            }
            helper.succeed();
        });
    }

    // ---- conduits ----

    private static void threeToThree(GameTestHelper helper) {
        List<ThermalDynamoBlockEntity> from = List.of(dynamo(helper, 1, 0, 3, 10_000), dynamo(helper, 4, 0, 3, 7_001), dynamo(helper, 7, 0, 3, 5_002));
        List<DiePressBlockEntity> to = List.of(press(helper, 0, 0, 5), press(helper, 4, 0, 5), press(helper, 8, 0, 5));
        conduits(helper, 0, 0, 4, 8, 0, 4);
        helper.onEachTick(() -> equal(helper, sum(from) + sum(to), 22_003, "energy in all machines"));
        helper.runAfterDelay(60, () -> {
            equal(helper, sum(from), 0, "energy left behind");
            for (DiePressBlockEntity press : to) helper.assertValueInBetween(7_300, press.energy.getAmountAsInt(), 7_370, "fair share");
            helper.succeed();
        });
    }

    /** Two rings that share a side, and a machine that touches the network with two sides. */
    private static void loops(GameTestHelper helper) {
        conduits(helper, 1, 0, 1, 7, 0, 1);
        conduits(helper, 1, 0, 5, 7, 0, 5);
        for (int x : new int[] {1, 4, 7}) conduits(helper, x, 0, 2, x, 0, 4);
        List<ThermalDynamoBlockEntity> from = List.of(dynamo(helper, 0, 0, 1, 9_000), dynamo(helper, 2, 0, 2, 9_000));
        List<DiePressBlockEntity> to = List.of(press(helper, 8, 0, 5), press(helper, 6, 0, 4));
        helper.onEachTick(() -> equal(helper, sum(from) + sum(to), 18_000, "energy in all machines"));
        helper.runAfterDelay(60, () -> {
            equal(helper, sum(to), 18_000, "energy that arrived");
            helper.succeed();
        });
    }

    private static void throughput(GameTestHelper helper) {
        List<ThermalDynamoBlockEntity> from = List.of(dynamo(helper, 1, 0, 3, 50_000), dynamo(helper, 7, 0, 3, 50_000));
        List<DiePressBlockEntity> to = List.of(press(helper, 0, 0, 5), press(helper, 4, 0, 5), press(helper, 8, 0, 5));
        conduits(helper, 0, 0, 4, 8, 0, 4);
        int[] last = {-1}, moving = {0};
        helper.onEachTick(() -> {
            int now = sum(to);
            if (last[0] >= 0 && now < 60_000 && now > last[0]) {
                helper.assertTrue(now - last[0] <= 2_000, "moved " + (now - last[0]) + " FE in one tick");
                if (now - last[0] == 2_000) moving[0]++;
            }
            last[0] = now;
        });
        helper.runAfterDelay(45, () -> {
            equal(helper, sum(to), 60_000, "all presses full");
            equal(helper, sum(from), 40_000, "the rest stays in the dynamos");
            helper.assertTrue(moving[0] >= 25, "2,000 FE/t in only " + moving[0] + " ticks");
            helper.succeed();
        });
    }

    private static void cut(GameTestHelper helper) {
        ThermalDynamoBlockEntity from = dynamo(helper, 0, 0, 4, 50_000);
        DiePressBlockEntity to = press(helper, 8, 0, 4);
        conduits(helper, 1, 0, 4, 7, 0, 4);
        helper.onEachTick(() -> equal(helper, from.energy.getAmountAsInt() + to.energy.getAmountAsInt(), 50_000, "energy"));
        int[] atCut = new int[1];
        helper.runAfterDelay(4, () -> {
            helper.setBlock(4, 0, 4, Blocks.AIR);
            atCut[0] = to.energy.getAmountAsInt();
            helper.assertTrue(atCut[0] > 0 && atCut[0] < 20_000, "should be cut in the middle of it, not at " + atCut[0]);
            helper.assertBlockProperty(new BlockPos(3, 0, 4), FluxConduitBlock.EAST, false);
        });
        helper.runAfterDelay(20, () -> {
            equal(helper, to.energy.getAmountAsInt(), atCut[0], "energy behind the cut");
            helper.setBlock(4, 0, 4, Machines.FLUX_CONDUIT.get());
        });
        helper.runAfterDelay(50, () -> {
            equal(helper, to.energy.getAmountAsInt(), 20_000, "energy after mending");
            helper.assertBlockProperty(new BlockPos(3, 0, 4), FluxConduitBlock.EAST, true);
            helper.succeed();
        });
    }

    /** Batteries push whatever they have in every tick, as many mods do. */
    private static void batteries(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 0, 3), b = new BlockPos(4, 0, 3), c = new BlockPos(7, 0, 3);
        List<SimpleEnergyHandler> batteries = List.of(battery(helper, a, 60_000), battery(helper, b, 20_000), battery(helper, c, 0));
        conduits(helper, 0, 0, 4, 8, 0, 4);
        DiePressBlockEntity press = press(helper, 0, 0, 5);
        int[] traffic = new int[1];
        helper.onEachTick(() -> {
            int i = 0;
            for (BlockPos at : List.of(a, b, c)) {
                EnergyHandler conduit = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(at.south()), Direction.NORTH);
                int moved = EnergyHandlerUtil.move(batteries.get(i++), conduit, 1_000, null);
                if (press.energy.getAmountAsInt() == 20_000) traffic[0] += moved;
            }
            equal(helper, batteries.stream().mapToInt(SimpleEnergyHandler::getAmountAsInt).sum() + press.energy.getAmountAsInt(), 80_000, "energy");
        });
        helper.runAfterDelay(120, () -> {
            equal(helper, press.energy.getAmountAsInt(), 20_000, "the consumer");
            helper.assertTrue(traffic[0] <= 100_000, "batteries passed on " + traffic[0] + " FE among each other");
            int before = traffic[0];
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(traffic[0] == before, "still moving energy in a circle");
                for (BlockPos at : List.of(a, b, c)) BATTERIES.remove(helper.absolutePos(at));
                helper.succeed();
            });
        });
    }

    /** Asking "how much would you take" must change nothing. */
    private static void rollback(GameTestHelper helper) {
        DiePressBlockEntity to = press(helper, 5, 0, 4);
        conduits(helper, 3, 0, 4, 4, 0, 4);
        helper.runAfterDelay(3, () -> {
            EnergyHandler end = helper.getBlockEntity(new BlockPos(3, 0, 4), FluxConduitBlockEntity.class).port(Direction.WEST);
            for (int i = 0; i < 5; i++) {
                try (Transaction tx = Transaction.openRoot()) {
                    equal(helper, end.insert(5_000, tx), 2_000, "would take");
                }
            }
            equal(helper, to.energy.getAmountAsInt(), 0, "energy after only asking");
            try (Transaction tx = Transaction.openRoot()) {
                equal(helper, end.insert(1_500, tx), 1_500, "first");
                equal(helper, end.insert(1_500, tx), 500, "second in the same tick");
                tx.commit();
            }
            equal(helper, to.energy.getAmountAsInt(), 2_000, "energy after giving");
            helper.succeed();
        });
    }

    private static void glow(GameTestHelper helper) {
        ThermalDynamoBlockEntity from = dynamo(helper, 1, 0, 4, 0);
        from.items.set(0, item(Items.STICK), 1); // 100 ticks
        press(helper, 7, 0, 4);
        conduits(helper, 2, 0, 4, 6, 0, 4);
        helper.runAfterDelay(50, () -> helper.assertBlockProperty(new BlockPos(4, 0, 4), FluxConduitBlock.FLOW, 1));
        helper.runAfterDelay(60, () -> helper.setBlock(1, 0, 4, Blocks.AIR)); // the producer disappears
        helper.runAfterDelay(120, () -> {
            helper.assertBlockProperty(new BlockPos(2, 0, 4), FluxConduitBlock.FLOW, 0);
            helper.assertBlockProperty(new BlockPos(6, 0, 4), FluxConduitBlock.FLOW, 0);
            helper.succeed();
        });
    }

    /** A solid block of conduits, the worst kind of network: 405 of them, each joined on up to six sides. */
    private static void hundreds(GameTestHelper helper) {
        conduits(helper, 0, 0, 0, 8, 4, 8);
        List<DiePressBlockEntity> to = List.of(press(helper, 0, 5, 0), press(helper, 4, 5, 4), press(helper, 8, 5, 8));
        List<ThermalDynamoBlockEntity> from = List.of(dynamo(helper, 8, 5, 0, 5_000), dynamo(helper, 0, 5, 8, 5_000), dynamo(helper, 4, 5, 0, 5_000));
        helper.runAfterDelay(30, () -> {
            equal(helper, sum(to), 15_000, "energy that arrived");
            FluxConduitBlockEntity corner = helper.getBlockEntity(BlockPos.ZERO, FluxConduitBlockEntity.class);
            equal(helper, corner.networkSize(), 405, "conduits in the network");
            EnergyHandler port = corner.port(Direction.DOWN);
            long[] best = {Long.MAX_VALUE, Long.MAX_VALUE};
            for (int round = 0; round < 20; round++) {
                corner.onLoad(); // throws the network away
                for (int i = 0; i < 2; i++) { // first with walking all conduits, then without
                    long start = System.nanoTime();
                    try (Transaction tx = Transaction.openRoot()) {
                        port.insert(100, tx);
                    }
                    best[i] = Math.min(best[i], System.nanoTime() - start);
                }
            }
            SculTech.LOGGER.info("405 conduits: {} us to walk them once, {} us per push", best[0] / 1000, best[1] / 1000F);
            helper.assertTrue(best[0] < 5_000_000 && best[1] < 200_000, "too slow: " + best[0] + " ns and " + best[1] + " ns");
            helper.succeed();
        });
    }

    /**
     * Dynamo and press three chunks apart, far away. The press's chunk is really unloaded and loaded again. That takes letting go of both: one
     * forced chunk keeps two around it loaded, and a wide ring beyond that in memory with everything in it.
     */
    private static boolean ticks(ServerLevel level, BlockPos pos) {
        return level.isPositionTickingWithEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(pos));
    }

    private static void chunkBorder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int cx = 200, cz = 200, y = 100;
        BlockPos left = new BlockPos(cx * 16 + 12, y, cz * 16 + 8), right = new BlockPos(cx * 16 + 51, y, cz * 16 + 8);
        for (int i = 0; i < 4; i++) level.setChunkForced(cx + i, cz, true);
        int[] step = {0}, noted = {0}, waited = {0}, alive = {0};
        net.minecraft.world.level.block.entity.BlockEntity[] leaving = new net.minecraft.world.level.block.entity.BlockEntity[1];
        helper.onEachTick(() -> {
            boolean near = level.getChunkSource().getChunkNow(cx, cz) != null, far = level.getChunkSource().getChunkNow(cx + 3, cz) != null;
            helper.assertTrue(++waited[0] < 1000, "stuck in step " + step[0] + ", far chunk there: " + far);
            switch (step[0]) {
                case 0 -> {
                    if (!near || !far) return;
                    level.setBlockAndUpdate(left, Machines.THERMAL_DYNAMO.get().defaultBlockState());
                    level.setBlockAndUpdate(right, Machines.DIE_PRESS.get().defaultBlockState());
                    for (int x = left.getX() + 1; x < right.getX(); x++) {
                        level.setBlockAndUpdate(new BlockPos(x, y, left.getZ()), Machines.FLUX_CONDUIT.get().defaultBlockState());
                    }
                    energy(level, left, handler -> handler.set(3_000));
                    next(step, waited);
                }
                case 1 -> {
                    // Chunks come alive in their own time, while this server ticks as fast as it can.
                    if (!ticks(level, left) || !ticks(level, right)) return;
                    if (alive[0]++ < 300 && energy(level, right) < 3_000) return;
                    equal(helper, energy(level, right), 3_000, "energy across the border");
                    leaving[0] = level.getBlockEntity(right);
                    for (int i = 1; i < 4; i++) level.setChunkForced(cx + i, cz, false);
                    next(step, waited);
                }
                case 2 -> { // the chunk is on its way out, but its machines are still there and may still be given something
                    if (far) return;
                    energy(level, left, handler -> handler.set(1_000));
                    next(step, waited);
                }
                case 3 -> { // now everything goes, then only the dynamo comes back
                    if (waited[0] == 1) level.setChunkForced(cx, cz, false);
                    level.getChunkSource().tick(() -> true, false); // the test server is always late and would put unloading off for ever
                    if (!leaving[0].isRemoved()) return;
                    if (!near) {
                        level.setChunkForced(cx, cz, true);
                        return;
                    }
                    noted[0] = energy(level, left);
                    energy(level, left, handler -> handler.set(noted[0] + 5_000));
                    next(step, waited);
                }
                case 4 -> {
                    if (waited[0] < 20) return;
                    helper.assertTrue(!far, "the walk along the conduits must not load the chunk");
                    equal(helper, energy(level, left), noted[0] + 5_000, "energy that waits for the other chunk");
                    for (int i = 1; i < 4; i++) level.setChunkForced(cx + i, cz, true);
                    next(step, waited);
                }
                case 5 -> {
                    if (!far || waited[0] < 300 && energy(level, right) < 9_000) return;
                    equal(helper, energy(level, left), 0, "energy left behind");
                    equal(helper, energy(level, right), 9_000, "energy in the reloaded press");
                    for (int i = 0; i < 4; i++) level.setChunkForced(cx + i, cz, false);
                    next(step, waited);
                    helper.succeed();
                }
                default -> {}
            }
        });
    }

    private static void next(int[] step, int[] waited) {
        step[0]++;
        waited[0] = 0;
    }

    private static int energy(ServerLevel level, BlockPos pos) {
        return ((dev.scultech.machine.MachineBlockEntity) level.getBlockEntity(pos)).energy.getAmountAsInt();
    }

    private static void energy(ServerLevel level, BlockPos pos, Consumer<SimpleEnergyHandler> action) {
        action.accept(((dev.scultech.machine.MachineBlockEntity) level.getBlockEntity(pos)).energy);
    }

    // ---- press ----

    private static void onePlate(GameTestHelper helper) {
        DiePressBlockEntity press = press(helper, 4, 0, 4);
        press.energy.set(3_000);
        press.items.set(0, item(Items.IRON_INGOT), 2);
        long start = helper.getTick();
        helper.onEachTick(() -> {
            int used = 3_000 - press.energy.getAmountAsInt();
            boolean done = press.items.getAmountAsInt(1) > 0;
            helper.assertTrue(done == used >= 2_400, "a plate should cost exactly 2,400 FE, used so far " + used);
            if (done && press.items.getAmountAsInt(0) == 1 && used == 2_400) helper.assertValueInBetween(59L, helper.getTick() - start, 61L, "ticks for one plate");
        });
        helper.runAfterDelay(90, () -> { // 600 FE are 15 more ticks, then it waits
            helper.assertTrue(press.items.getResource(1).equals(item(Machines.IRON_PLATE.get())), "should be an iron plate");
            equal(helper, press.items.getAmountAsInt(1), 1, "plates");
            equal(helper, press.items.getAmountAsInt(0), 1, "ingots");
            equal(helper, press.energy.getAmountAsInt(), 0, "energy");
            helper.assertBlockProperty(new BlockPos(4, 0, 4), MachineBlock.LIT, false);
            helper.succeed();
        });
    }

    private static void waitsForPower(GameTestHelper helper) {
        DiePressBlockEntity press = press(helper, 4, 0, 4);
        press.energy.set(2_399);
        press.items.set(0, item(Items.IRON_INGOT), 1);
        helper.runAfterDelay(80, () -> {
            equal(helper, press.items.getAmountAsInt(1), 0, "plates");
            equal(helper, press.energy.getAmountAsInt(), 39, "energy left");
            press.energy.set(40);
        });
        helper.runAfterDelay(90, () -> {
            equal(helper, press.items.getAmountAsInt(1), 1, "plates after one more FE");
            equal(helper, press.energy.getAmountAsInt(), 0, "energy");
            helper.succeed();
        });
    }

    private static void hoppers(GameTestHelper helper) {
        BlockPos above = new BlockPos(4, 2, 4), beside = new BlockPos(3, 1, 4), below = new BlockPos(4, 0, 4);
        BlockState hopper = Blocks.HOPPER.defaultBlockState();
        helper.setBlock(below, hopper);
        DiePressBlockEntity press = press(helper, 4, 1, 4);
        press.energy.set(20_000);
        helper.setBlock(above, hopper);
        helper.setBlock(beside, hopper.setValue(HopperBlock.FACING, Direction.EAST));
        helper.getBlockEntity(above, HopperBlockEntity.class).setItem(0, new ItemStack(Items.IRON_INGOT, 2));
        helper.getBlockEntity(above, HopperBlockEntity.class).setItem(1, new ItemStack(Items.DIRT, 1));
        helper.getBlockEntity(beside, HopperBlockEntity.class).setItem(0, new ItemStack(Items.IRON_INGOT, 1));
        helper.runAfterDelay(300, () -> {
            HopperBlockEntity out = helper.getBlockEntity(below, HopperBlockEntity.class);
            equal(helper, out.countItem(Machines.IRON_PLATE.get()), 3, "plates in the hopper below");
            equal(helper, out.countItem(Items.IRON_INGOT), 0, "ingots in the hopper below");
            equal(helper, helper.getBlockEntity(above, HopperBlockEntity.class).countItem(Items.DIRT), 1, "dirt that was refused");
            equal(helper, press.energy.getAmountAsInt(), 20_000 - 3 * 2_400, "energy");
            helper.succeed();
        });
    }

    private static void sides(GameTestHelper helper) {
        DiePressBlockEntity press = press(helper, 4, 1, 4);
        press.items.set(1, item(Machines.IRON_PLATE.get()), 5);
        try (Transaction tx = Transaction.openRoot()) {
            for (Direction side : Direction.values()) {
                boolean down = side == Direction.DOWN;
                equal(helper, press.itemsFor(side).extract(item(Machines.IRON_PLATE.get()), 1, tx), down ? 1 : 0, "plates out at " + side);
                equal(helper, press.itemsFor(side).insert(item(Items.IRON_INGOT), 1, tx), down ? 0 : 1, "ingots in at " + side);
                equal(helper, press.itemsFor(side).insert(item(Items.DIRT), 1, tx), 0, "dirt in at " + side);
                equal(helper, press.itemsFor(side).extract(item(Items.IRON_INGOT), 1, tx), down ? 0 : 1, "ingots out again at " + side);
            }
            equal(helper, press.energy.extract(100, tx), 0, "energy out of a consumer");
        }
        helper.succeed();
    }

    /** A mod was removed and its items with it: slots keep their place, and a worn suit survives lost armour. */
    private static void lostItem(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        DiePressBlockEntity press = press(helper, 4, 0, 4);
        press.items.set(0, item(Items.IRON_INGOT), 7);
        press.items.set(1, item(Machines.IRON_PLATE.get()), 3);
        CompoundTag saved = press.saveWithFullMetadata(registries);
        saved.getCompoundOrEmpty("items").getListOrEmpty("stacks").getCompoundOrEmpty(0).putString("id", "removed:ingot");
        DiePressBlockEntity copy = (DiePressBlockEntity) BlockEntity.loadStatic(press.getBlockPos(), press.getBlockState(), saved, registries);
        equal(helper, copy.items.size(), 2, "slots");
        equal(helper, copy.items.getAmountAsInt(0), 0, "lost ingots");
        equal(helper, copy.items.getAmountAsInt(1), 3, "plates kept");

        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        Wardrobe worn = new Wardrobe(new ItemStack(Items.DIAMOND), List.of(new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_BOOTS)));
        CompoundTag wardrobe = (CompoundTag) Wardrobe.CODEC.codec().encodeStart(ops, worn).getOrThrow();
        wardrobe.getListOrEmpty("armour").getCompoundOrEmpty(0).putString("id", "removed:helmet");
        Wardrobe loaded = Wardrobe.CODEC.codec().parse(ops, wardrobe).getOrThrow();
        helper.assertTrue(loaded.suit().is(Items.DIAMOND) && loaded.armour().getLast().is(Items.IRON_BOOTS), "suit and other armour should survive: " + loaded);
        helper.succeed();
    }

    private static void dropsAndSaves(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 0, 4);
        DiePressBlockEntity press = press(helper, 4, 0, 4);
        press.energy.set(5_000);
        press.items.set(0, item(Items.IRON_INGOT), 7);
        press.items.set(1, item(Machines.IRON_PLATE.get()), 3);
        helper.runAfterDelay(20, () -> {
            CompoundTag saved = press.saveWithoutMetadata(helper.getLevel().registryAccess());
            helper.setBlock(at, Blocks.AIR);
            int ingots = 0, plates = 0;
            for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(2))) {
                if (entity.getItem().is(Items.IRON_INGOT)) ingots += entity.getItem().getCount();
                if (entity.getItem().is(Machines.IRON_PLATE.get())) plates += entity.getItem().getCount();
                entity.discard();
            }
            equal(helper, ingots, 7, "ingots dropped");
            equal(helper, plates, 3, "plates dropped");
            helper.assertTrue(saved.getIntOr("progress", 0) > 10 && saved.getIntOr("energy", 0) < 5_000, "progress and energy should be saved: " + saved);
            helper.succeed();
        });
    }

    private MachineTests() {}
}
