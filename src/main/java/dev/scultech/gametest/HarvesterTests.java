package dev.scultech.gametest;

import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.LiftedSpawner;
import dev.scultech.cradle.ProbeItem;
import dev.scultech.logistics.Ichor;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeThings;
import dev.scultech.logistics.Nodes;
import dev.scultech.logistics.Pipes;
import dev.scultech.machine.CrystalRecipe;
import dev.scultech.machine.Harvester;
import dev.scultech.machine.IchorGeodeBlockEntity;
import dev.scultech.machine.Machines;
import dev.scultech.machine.PipeBlockEntity;
import dev.scultech.machine.PipeEnd;
import dev.scultech.machine.TankBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Spawners in the hand of a player, the harvester around them, and the Ichor Crystallarium in worlds from before it had a slot for a gem. */
final class HarvesterTests {
    private static final BlockPos AT = new BlockPos(4, 1, 4);
    /** Nothing in it is a default. */
    private static final String SPECIAL = "{Delay:77s,MinSpawnDelay:33s,MaxSpawnDelay:444s,SpawnCount:3s,MaxNearbyEntities:9s,RequiredPlayerRange:21s,SpawnRange:7s,"
            + "SpawnData:{entity:{id:\"minecraft:zombie\",IsBaby:1b,Health:7.5f},custom_spawn_rules:{block_light_limit:[0,11]}},"
            + "SpawnPotentials:[{weight:2,data:{entity:{id:\"minecraft:zombie\",IsBaby:1b}}},{weight:5,data:{entity:{id:\"minecraft:cave_spider\"}}}],"
            + "NeoForgeData:{other_mod:\"keeps this\"},components:{\"minecraft:custom_name\":\"Old Friend\"}}";

    static void add(Tests tests) {
        tests.test("probe_spawner_exact", 20, HarvesterTests::exact);
        tests.test("probe_spawner_refused", 20, HarvesterTests::refused);
        tests.test("probe_spawner_foreign", 20, HarvesterTests::foreign);
        tests.test("harvester_makes_ichor_not_mobs", 20, HarvesterTests::works);
        tests.test("harvester_on_and_off", 20, HarvesterTests::onAndOff);
        tests.test("harvester_outputs", 100, HarvesterTests::outputs);
        tests.test("harvester_falls_off", 20, HarvesterTests::fallsOff);
        tests.test("crystallarium_old_worlds", 20, HarvesterTests::oldWorlds);
        tests.test("crystallarium_gem", 20, HarvesterTests::gem);
    }

    // ---- helpers

    private static SpawnerBlockEntity spawner(GameTestHelper helper, BlockPos pos, String data) {
        helper.setBlock(pos, Blocks.SPAWNER);
        SpawnerBlockEntity spawner = helper.getBlockEntity(pos, SpawnerBlockEntity.class);
        try {
            spawner.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), TagParser.parseCompoundFully(data)));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        return spawner;
    }

    private static CompoundTag saved(GameTestHelper helper, BlockEntity entity) {
        return entity.saveWithoutMetadata(helper.getLevel().registryAccess());
    }

    private static ServerPlayer player(GameTestHelper helper, ItemStack hand) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        player.setItemInHand(InteractionHand.MAIN_HAND, hand);
        return player;
    }

    private static ProbeItem.Result probe(GameTestHelper helper, ServerPlayer player) {
        return ProbeItem.probe(player, helper.absolutePos(AT), InteractionHand.MAIN_HAND, false);
    }

    /** As a click does it, all events included. */
    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos at, Direction face) {
        BlockPos pos = helper.absolutePos(at);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false));
    }

    private static void ticks(GameTestHelper helper, SpawnerBlockEntity spawner, int count) {
        for (int i = 0; i < count; i++) SpawnerBlockEntity.serverTick(helper.getLevel(), spawner.getBlockPos(), spawner.getBlockState(), spawner);
    }

    private static int dropped(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(AT)).inflate(3), drop -> drop.getItem().is(item)).stream().mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    private static void equal(GameTestHelper helper, Object value, Object expected, String what) {
        helper.assertTrue(value.equals(expected), what + " should be " + expected + " but is " + value);
    }

    private static Harvester attach(GameTestHelper helper, SpawnerBlockEntity spawner) {
        helper.assertTrue(Harvester.attach(helper.getLevel(), spawner), "not attached");
        return Harvester.on(spawner);
    }

    // ---- the probe

    private static void exact(GameTestHelper helper) {
        CompoundTag before = saved(helper, spawner(helper, AT, SPECIAL));
        helper.assertTrue(before.toString().contains("keeps this") && before.toString().contains("Old Friend") && before.toString().contains("block_light_limit"), "the spawner of the test is not special: " + before);
        ServerPlayer player = player(helper, new ItemStack(Cradle.BIOPSY_PROBE.get()));
        ExtractionTests.win(helper, player, AT);
        helper.assertBlockPresent(Blocks.AIR, AT);
        equal(helper, probe(helper, player), ProbeItem.Result.NOTHING, "probe once more");
        equal(helper, player.getInventory().countItem(Cradle.LIFTED_SPAWNER.get()), 1, "spawners in the inventory");
        ItemStack stack = player.getInventory().getItem(player.getInventory().findSlotMatchingItem(player.getInventory().getNonEquipmentItems().stream().filter(any -> any.is(Cradle.LIFTED_SPAWNER)).findFirst().orElseThrow()));
        equal(helper, stack.getHoverName().getString(), "Zombie Spawner", "name");
        equal(helper, stack.get(Cradle.LIFTED_SPAWNER_DATA).mobs().size(), 2, "kinds of mobs");
        // Through the network and back, as in creative mode, and through a saved chest.
        var registries = helper.getLevel().registryAccess();
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), registries, net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        ItemStack.STREAM_CODEC.encode(wire, stack);
        ItemStack sent = ItemStack.STREAM_CODEC.decode(wire);
        var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, sent).getOrThrow()).getOrThrow();
        helper.assertTrue(ItemStack.matches(stack, loaded), "another stack after sending and saving");
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, loaded);
        // Somebody forbids it: nothing may be lost.
        BlockPos floor = AT.below(), pos = helper.absolutePos(floor);
        helper.setBlock(floor.below(), Blocks.STONE);
        Consumer<BlockEvent.EntityPlaceEvent> guard = event -> { if (event.getPos().equals(pos)) event.setCanceled(true); };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, guard);
        click(helper, player, floor.below(), Direction.UP);
        NeoForge.EVENT_BUS.unregister(guard);
        helper.assertTrue(helper.getBlockState(floor).isAir() && ItemStack.matches(player.getMainHandItem(), loaded), "a forbidden click used up " + player.getMainHandItem());
        click(helper, player, floor.below(), Direction.UP);
        helper.assertBlockPresent(Blocks.SPAWNER, floor);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "still in the hand: " + player.getMainHandItem());
        equal(helper, saved(helper, helper.getBlockEntity(floor, SpawnerBlockEntity.class)), before, "the placed spawner");
        helper.assertTrue(Items.SPAWNER == Blocks.SPAWNER.asItem(), "the item of the block is no longer the vanilla one");
        Tests.remove(player);
        helper.succeed();
    }

    private static void refused(GameTestHelper helper) {
        CompoundTag before = saved(helper, spawner(helper, AT, SPECIAL));
        ServerPlayer player = player(helper, new ItemStack(Cradle.BIOPSY_PROBE.get()));
        BlockPos pos = helper.absolutePos(AT);
        Consumer<BreakBlockEvent> guard = event -> { if (event.getPos().equals(pos)) event.setCanceled(true); };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, guard);
        equal(helper, probe(helper, player), ProbeItem.Result.FORBIDDEN, "probe on protected land");
        NeoForge.EVENT_BUS.unregister(guard);
        for (int i = 0; i < 36; i++) if (player.getInventory().getItem(i).isEmpty()) player.getInventory().setItem(i, new ItemStack(Items.STONE));
        equal(helper, probe(helper, player), ProbeItem.Result.NO_ROOM, "probe with a full inventory");
        player.getInventory().setItem(20, ItemStack.EMPTY);
        player.setGameMode(net.minecraft.world.level.GameType.ADVENTURE);
        equal(helper, probe(helper, player), ProbeItem.Result.NOTHING, "probe in adventure mode");
        equal(helper, saved(helper, helper.getBlockEntity(AT, SpawnerBlockEntity.class)), before, "the spawner afterwards");
        equal(helper, player.getInventory().countItem(Cradle.LIFTED_SPAWNER.get()) + dropped(helper, Cradle.LIFTED_SPAWNER.get()), 0, "spawners as items");
        Tests.remove(player);
        helper.succeed();
    }

    /** What a changed client might send. */
    private static void foreign(GameTestHelper helper) {
        ItemStack stack = new ItemStack(Cradle.LIFTED_SPAWNER.get());
        CompoundTag data = new CompoundTag();
        data.putShort("Delay", (short) 1);
        stack.set(Cradle.LIFTED_SPAWNER_DATA, new LiftedSpawner(data, 12_345));
        ServerPlayer player = player(helper, stack);
        helper.setBlock(AT.below(), Blocks.STONE);
        click(helper, player, AT.below(), Direction.UP);
        helper.assertTrue(helper.getBlockState(AT).isAir() && player.getMainHandItem().getCount() == 1, "a spawner nobody lifted was placed");
        Tests.remove(player);
        helper.succeed();
    }

    // ---- the harvester

    private static void works(GameTestHelper helper) {
        SpawnerBlockEntity spawner = spawner(helper, AT, "{Delay:0s,SpawnCount:4s,SpawnData:{entity:{id:\"minecraft:pig\"}}}");
        ServerPlayer player = player(helper, ItemStack.EMPTY);
        Harvester harvester = attach(helper, spawner);
        int already = harvester.tank.amount();
        ticks(helper, spawner, 500);
        equal(helper, harvester.tank.amount() - already, 100, "mB after 500 ticks");
        try (Transaction transaction = Transaction.openRoot()) {
            equal(helper, harvester.tank.insert(0, Ichor.resource(), 100, transaction), 0, "mB put in");
        }
        ticks(helper, spawner, 20_000);
        equal(helper, harvester.tank.amount(), 4_000, "mB when full");
        helper.assertFalse(harvester.working(), "works on although it is full");
        try (Transaction transaction = Transaction.openRoot()) {
            equal(helper, harvester.tank.extract(0, Ichor.resource(), 1_000, transaction), 1_000, "mB taken out");
            transaction.commit();
        }
        ticks(helper, spawner, 200);
        helper.assertTrue(harvester.working() && harvester.tank.amount() == 3_040, "does not go on: " + harvester.tank.amount());
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(spawner.getBlockPos()).inflate(6)).isEmpty(), "it still makes mobs");
        // After loading.
        BlockEntity copy = BlockEntity.loadStatic(spawner.getBlockPos(), spawner.getBlockState(), spawner.saveWithFullMetadata(helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        equal(helper, Harvester.on(copy).tank.amount(), 3_040, "mB after loading");
        // Nothing in the cage, nothing to draw from.
        SpawnerBlockEntity empty = spawner(helper, AT.above(3), "{SpawnData:{entity:{}}}");
        Harvester idle = attach(helper, empty);
        ticks(helper, empty, 500);
        helper.assertTrue(!idle.working() && idle.tank.amount() == 0, "ichor from an empty spawner");
        Tests.remove(player);
        helper.succeed();
    }

    private static void onAndOff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SpawnerBlockEntity spawner = spawner(helper, AT, SPECIAL);
        CompoundTag before = saved(helper, spawner);
        BlockPos pos = spawner.getBlockPos();
        helper.assertTrue(level.getCapability(Capabilities.Fluid.BLOCK, pos, Direction.UP) == null, "a spawner alone has a tank");
        ServerPlayer player = player(helper, new ItemStack(Machines.SPAWNER_HARVESTER.get(), 2));
        click(helper, player, AT, Direction.NORTH);
        helper.assertTrue(Harvester.on(spawner) != null && player.getMainHandItem().getCount() == 1, "not attached");
        var tank = level.getCapability(Capabilities.Fluid.BLOCK, pos, Direction.UP);
        helper.assertTrue(tank != null, "no tank");
        click(helper, player, AT, Direction.NORTH);
        equal(helper, player.getMainHandItem().getCount(), 1, "harvesters left after a second click");
        ticks(helper, spawner, 300);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NodeThings.RESONATOR.get()));
        click(helper, player, AT, Direction.NORTH);
        helper.assertTrue(Harvester.on(spawner) != null, "came off without sneaking");
        player.setShiftKeyDown(true);
        click(helper, player, AT, Direction.NORTH);
        helper.assertTrue(Harvester.on(spawner) == null, "did not come off");
        equal(helper, player.getInventory().countItem(Machines.SPAWNER_HARVESTER.get()), 1, "harvesters given back");
        try (Transaction transaction = Transaction.openRoot()) {
            equal(helper, tank.extract(0, Ichor.resource(), 100, transaction), 0, "mB out of a tank that is gone");
        }
        helper.assertTrue(level.getCapability(Capabilities.Fluid.BLOCK, pos, Direction.UP) == null, "the tank is still there");
        equal(helper, saved(helper, spawner), before, "the spawner afterwards");
        ticks(helper, spawner, 1);
        equal(helper, saved(helper, spawner).getShortOr("Delay", (short) 0), (short) 76, "delay: the spawner does not go on");
        Tests.remove(player);
        helper.succeed();
    }

    private static void outputs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SpawnerBlockEntity spawner = spawner(helper, AT, SPECIAL);
        helper.setBlock(AT.west(), Machines.ICHOR_TANK.get());
        helper.setBlock(AT.east(), Pipes.FLUID_PIPE.get());
        helper.setBlock(AT.east(2), Machines.ICHOR_TANK.get());
        helper.assertFalse(helper.getBlockState(AT.east()).getValue(PipeBlock.WEST), "a pipe holds on to a spawner alone");
        Harvester harvester = attach(helper, spawner);
        helper.assertTrue(helper.getBlockState(AT.east()).getValue(PipeBlock.WEST), "the pipe did not notice the harvester");
        helper.assertTrue(Nodes.accepts(level, spawner.getBlockPos(), Direction.UP), "no node fits on it");
        Nodes.put(level, new Node(spawner.getBlockPos(), Direction.UP, Blocks.SPAWNER, DyeColor.CYAN, java.util.UUID.randomUUID(), Map.of()));
        ticks(helper, spawner, 1_000);
        helper.runAfterDelay(20, () -> {
            int beside = helper.getBlockEntity(AT.west(), TankBlockEntity.class).fluid.amount(), piped = helper.getBlockEntity(AT.east(2), TankBlockEntity.class).fluid.amount();
            helper.assertTrue(beside > 0 && piped > 0 && beside + piped + harvester.tank.amount() >= 200, "beside " + beside + ", through the pipe " + piped + ", left " + harvester.tank.amount());
            helper.assertTrue(Nodes.at(level, spawner.getBlockPos(), Direction.UP) != null, "the node fell off too early");
            Harvester.detach(level, spawner);
            helper.assertFalse(helper.getBlockState(AT.east()).getValue(PipeBlock.WEST), "the pipe still holds on");
        });
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(Nodes.at(level, spawner.getBlockPos(), Direction.UP) == null, "the node still sits on a spawner alone");
            equal(helper, dropped(helper, NodeThings.SCULK_NODE.get()), 1, "nodes dropped");
            helper.succeed();
        });
    }

    /** Mined, and lifted by the probe. */
    private static void fallsOff(GameTestHelper helper) {
        ServerPlayer player = player(helper, new ItemStack(Items.IRON_PICKAXE));
        attach(helper, spawner(helper, AT, SPECIAL));
        helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(AT)), "not mined");
        equal(helper, dropped(helper, Machines.SPAWNER_HARVESTER.get()), 1, "harvesters after mining");
        SpawnerBlockEntity spawner = spawner(helper, AT, SPECIAL);
        CompoundTag before = saved(helper, spawner);
        attach(helper, spawner);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Cradle.BIOPSY_PROBE.get()));
        ExtractionTests.win(helper, player, AT);
        equal(helper, dropped(helper, Machines.SPAWNER_HARVESTER.get()), 2, "harvesters after lifting");
        ItemStack stack = player.getInventory().getNonEquipmentItems().stream().filter(any -> any.is(Cradle.LIFTED_SPAWNER)).findFirst().orElseThrow();
        equal(helper, stack.get(Cradle.LIFTED_SPAWNER_DATA).data(), before, "what the item remembers");
        Tests.remove(player);
        helper.succeed();
    }

    // ---- the crystallarium

    private static IchorGeodeBlockEntity load(GameTestHelper helper, String data) {
        helper.setBlock(AT, Machines.ICHOR_GEODE.get());
        IchorGeodeBlockEntity machine = helper.getBlockEntity(AT, IchorGeodeBlockEntity.class);
        try {
            machine.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), TagParser.parseCompoundFully(data)));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        return machine;
    }

    private static void run(GameTestHelper helper, IchorGeodeBlockEntity machine, int ticks) {
        @SuppressWarnings("unchecked")
        var ticker = (net.minecraft.world.level.block.entity.BlockEntityTicker<IchorGeodeBlockEntity>) machine.getBlockState().getTicker(helper.getLevel(), machine.getType());
        for (int i = 0; i < ticks; i++) ticker.tick(helper.getLevel(), machine.getBlockPos(), helper.getBlockState(AT), machine);
    }

    /** As the last version saved it: one slot, and a crystal chosen from a list, half grown. */
    private static void oldWorlds(GameTestHelper helper) {
        String key = "scultech:crystal_growing/quartz";
        IchorGeodeBlockEntity machine = load(helper, "{items:{stacks:[{id:\"minecraft:quartz\",count:17}]},ichor:{stacks:[{id:\"scultech:ichor\",amount:500}]},chosen:\"" + key + "\",recipe:\"" + key
                + "\",progress:600,total:1200,status:1,result:{id:\"minecraft:quartz\",count:1}}");
        equal(helper, machine.ichor.amount(), 500, "mB");
        helper.assertTrue(machine.items.getResource(IchorGeodeBlockEntity.GEM).isEmpty() && machine.items.getAmountAsInt(IchorGeodeBlockEntity.OUTPUT) == 17, "the quartz is not in the output");
        run(helper, machine, 600);
        equal(helper, machine.items.getAmountAsInt(IchorGeodeBlockEntity.OUTPUT), 18, "quartz: what was growing is finished");
        run(helper, machine, 3_000);
        equal(helper, machine.items.getAmountAsInt(IchorGeodeBlockEntity.OUTPUT), 18, "quartz: now it needs a gem");
        equal(helper, machine.ichor.amount(), 450, "mB left");
        // Loaded again nothing moves.
        CompoundTag saved = machine.saveWithoutMetadata(helper.getLevel().registryAccess());
        IchorGeodeBlockEntity again = load(helper, saved.toString());
        equal(helper, again.items.getAmountAsInt(IchorGeodeBlockEntity.OUTPUT), 18, "quartz after loading again");
        helper.succeed();
    }

    private static void gem(GameTestHelper helper) {
        IchorGeodeBlockEntity machine = load(helper, "{ichor:{stacks:[{id:\"scultech:ichor\",amount:8000}]},gem_slot:1b}");
        ServerPlayer player = player(helper, ItemStack.EMPTY);
        player.openMenu(machine);
        player.getInventory().setItem(9, new ItemStack(Items.DIRT, 3));
        player.getInventory().setItem(10, new ItemStack(Items.QUARTZ, 5));
        player.containerMenu.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
        player.containerMenu.clicked(3, 0, ContainerInput.QUICK_MOVE, player);
        equal(helper, player.getInventory().countItem(Items.DIRT), 3, "dirt");
        equal(helper, player.getInventory().countItem(Items.QUARTZ), 4, "quartz left after a shift-click");
        equal(helper, machine.items.getAmountAsInt(IchorGeodeBlockEntity.GEM), 1, "gems in the slot");
        for (Direction side : Direction.values()) {
            var items = helper.getLevel().getCapability(Capabilities.Item.BLOCK, machine.getBlockPos(), side);
            try (Transaction transaction = Transaction.openRoot()) {
                equal(helper, items.extract(ItemResource.of(Items.QUARTZ), 1, transaction), 0, "gems pulled out at " + side);
            }
        }
        run(helper, machine, 600);
        equal(helper, machine.signal(), 0, "comparator with only a gem");
        // Out at any time: it waits. Back in: it goes on.
        player.containerMenu.clicked(IchorGeodeBlockEntity.GEM, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(player.containerMenu.getCarried().is(Items.QUARTZ) && player.containerMenu.getCarried().getCount() == 1, "the gem did not come out");
        int ichor = machine.ichor.amount();
        run(helper, machine, 2_000);
        helper.assertTrue(machine.progress() == 600 && machine.ichor.amount() == ichor, "does not wait without its gem");
        player.containerMenu.clicked(IchorGeodeBlockEntity.GEM, 0, ContainerInput.PICKUP, player);
        run(helper, machine, 600);
        equal(helper, machine.items.getAmountAsInt(IchorGeodeBlockEntity.OUTPUT), 1, "copies");
        equal(helper, machine.items.getAmountAsInt(IchorGeodeBlockEntity.GEM), 1, "the gem afterwards");
        equal(helper, machine.ichor.amount(), 7_900, "mB left");
        var recipes = helper.getLevel().recipeAccess().recipeMap();
        List<Integer> prices = CrystalRecipe.all(recipes).stream().map(any -> any.value().ichor()).toList();
        helper.assertTrue(prices.size() == 9 && prices.equals(prices.stream().sorted().toList()), "prices " + prices);
        helper.assertTrue(CrystalRecipe.of(recipes, new ItemStack(Items.DIRT)) == null, "dirt is a gem");
        Tests.remove(player);
        helper.succeed();
    }

    private HarvesterTests() {}
}
