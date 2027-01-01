package dev.scultech.gametest;

import dev.scultech.ModConfig;
import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.Growth;
import dev.scultech.form.Strain;
import dev.scultech.form.SymbioteData;
import dev.scultech.form.Upgrade;
import dev.scultech.logistics.Ichor;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.Nodes;
import dev.scultech.logistics.Pipes;
import dev.scultech.machine.Components;
import dev.scultech.machine.CoreDrillBlockEntity;
import dev.scultech.machine.CrystalRecipe;
import dev.scultech.machine.DiePressBlockEntity;
import dev.scultech.machine.DrillingRecipe;
import dev.scultech.machine.FocusingRecipe;
import dev.scultech.machine.IchorGeodeBlockEntity;
import dev.scultech.machine.LaserFocuserBlockEntity;
import dev.scultech.machine.MachineBlock;
import dev.scultech.machine.MachineBlockEntity;
import dev.scultech.machine.Machines;
import dev.scultech.machine.PipeBlockEntity;
import dev.scultech.machine.PipeEnd;
import dev.scultech.machine.SymbioteGeneratorBlockEntity;
import dev.scultech.machine.SymbioteGeneratorMenu;
import dev.scultech.machine.TankBlockEntity;
import dev.scultech.machine.WorkBlockEntity;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Ichor from kills, the symbiote generator, laser focuser, ichor crystallarium, core drill and the two tanks. Numbers here are those of the design, never asked from the code. */
final class PhaseSixTests {
    private static final BlockPos AT = new BlockPos(4, 0, 4);

    static void add(Tests tests) {
        // Other cradles within 8 blocks would drink too.
        tests.apart("phase6_kill_amounts", 20, 12, PhaseSixTests::killAmounts);
        tests.apart("phase6_kill_shares", 20, 12, PhaseSixTests::killShares);
        tests.apart("phase6_kill_range", 20, 12, PhaseSixTests::killRange);
        tests.apart("phase6_kill_wearer", 20, 12, PhaseSixTests::killWearer);
        tests.apart("phase6_kill_broken_cradle", 20, 12, PhaseSixTests::killBroken);

        tests.test("phase6_generator_rates", 20, PhaseSixTests::generatorRates);
        tests.test("phase6_generator_full", 20, PhaseSixTests::generatorFull);
        tests.test("phase6_generator_faces", 20, PhaseSixTests::generatorFaces);
        tests.test("phase6_generator_turned", 20, PhaseSixTests::generatorTurned);
        tests.test("phase6_generator_conduits", 60, PhaseSixTests::generatorConduits);
        tests.test("phase6_generator_nodes", 100, PhaseSixTests::generatorNodes);
        tests.test("phase6_generator_symbiote_unchanged", 40, PhaseSixTests::generatorSymbiote);
        tests.test("phase6_generator_saves", 20, PhaseSixTests::generatorSaves);

        tests.test("phase6_focuser_exact", 20, PhaseSixTests::focuserExact);
        tests.test("phase6_focuser_pauses", 20, PhaseSixTests::focuserPauses);
        tests.test("phase6_focuser_last_energy", 20, PhaseSixTests::focuserLastEnergy);
        tests.test("phase6_focuser_full", 20, PhaseSixTests::focuserFull);

        tests.test("phase6_focuser_pipes", 300, PhaseSixTests::focuserPipes);

        tests.test("phase6_geode_exact", 40, PhaseSixTests::geodeExact);
        tests.test("phase6_geode_dry", 20, PhaseSixTests::geodeDry);
        tests.test("phase6_geode_full", 20, PhaseSixTests::geodeFull);
        tests.test("phase6_geode_change", 20, PhaseSixTests::geodeChange);
        tests.test("phase6_geode_sides", 20, PhaseSixTests::geodeSides);
        tests.test("phase6_geode_pipes", 200, PhaseSixTests::geodePipes);
        tests.test("phase6_geode_nodes", 200, PhaseSixTests::geodeNodes);

        tests.test("phase6_drill_exact", 20, PhaseSixTests::drillExact);
        tests.test("phase6_drill_weights", 60, PhaseSixTests::drillWeights);
        tests.test("phase6_drill_touches_nothing", 20, PhaseSixTests::drillTouchesNothing);
        tests.test("phase6_drill_full", 20, PhaseSixTests::drillFull);
        tests.test("phase6_drill_out", 200, PhaseSixTests::drillOut);

        tests.test("phase6_tank_handler", 20, PhaseSixTests::tankHandler);
        tests.test("phase6_tank_rollback", 40, PhaseSixTests::tankRollback);
        tests.test("phase6_tank_buckets", 20, PhaseSixTests::tankBuckets);
        tests.test("phase6_tank_bottles", 20, PhaseSixTests::tankBottles);
        tests.test("phase6_tank_pipes", 200, PhaseSixTests::tankPipes);
        tests.test("phase6_tank_nodes", 200, PhaseSixTests::tankNodes);
        tests.test("phase6_tank_ichor_keeps_contents", 40, helper -> tankKeeps(helper, "ichor_tank", ichor(), 12_345));
        tests.test("phase6_tank_fluid_keeps_contents", 40, helper -> tankKeeps(helper, "fluid_tank", lava(), 16_000));

        tests.test("phase6_empty_hand", 20, PhaseSixTests::emptyHand);
        tests.test("phase6_lists", 20, PhaseSixTests::lists);
        tests.test("phase6_old_press_gives_back", 20, PhaseSixTests::oldPress);
    }

    // ---- helpers ----

    private static FluidResource ichor() {
        return Ichor.resource();
    }

    private static FluidResource water() {
        return FluidResource.of(Fluids.WATER);
    }

    private static FluidResource lava() {
        return FluidResource.of(Fluids.LAVA);
    }

    private static void equal(GameTestHelper helper, long value, long expected, String what) {
        helper.assertTrue(value == expected, what + " should be " + expected + " but is " + value);
    }

    private static <T extends BlockEntity> T place(GameTestHelper helper, BlockPos pos, Block block, Class<T> type) {
        helper.setBlock(pos, block);
        return helper.getBlockEntity(pos, type);
    }

    /** Many ticks at once, by the ticker of the block itself. */
    @SuppressWarnings("unchecked")
    private static void ticks(GameTestHelper helper, BlockEntity entity, int count) {
        ServerLevel level = helper.getLevel();
        BlockState state = level.getBlockState(entity.getBlockPos());
        var ticker = (BlockEntityTicker<BlockEntity>) state.getTicker(level, (BlockEntityType<BlockEntity>) entity.getType());
        for (int i = 0; i < count; i++) ticker.tick(level, entity.getBlockPos(), entity.getBlockState(), entity);
    }

    /** The same, with a full buffer in every tick. Returns the FE it used. */
    private static long powered(GameTestHelper helper, MachineBlockEntity machine, int count) {
        long used = 0;
        int full = machine.energy.getCapacityAsInt();
        for (int i = 0; i < count; i++) {
            machine.energy.set(full);
            ticks(helper, machine, 1);
            used += full - machine.energy.getAmountAsInt();
        }
        return used;
    }

    private static <R extends Resource> int insert(ResourceHandler<R> into, R what, int amount) {
        try (Transaction transaction = Transaction.openRoot()) {
            int moved = into.insert(what, amount, transaction);
            transaction.commit();
            return moved;
        }
    }

    private static <R extends Resource> int extract(ResourceHandler<R> from, R what, int amount) {
        try (Transaction transaction = Transaction.openRoot()) {
            int moved = from.extract(what, amount, transaction);
            transaction.commit();
            return moved;
        }
    }

    private static ItemResource item(Item item) {
        return ItemResource.of(item);
    }

    private static InteractionResult click(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        return player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    private static List<ItemEntity> lying(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1), entity -> entity.isAlive() && entity.getItem().is(item));
    }

    /** Points in all orbs around, which are gone then. */
    private static int orbs(GameTestHelper helper) {
        int sum = 0;
        for (ExperienceOrb orb : helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, helper.getBounds().inflate(3))) {
            var tag = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, orb.registryAccess());
            orb.saveWithoutId(tag);
            sum += orb.getValue() * Math.max(1, tag.buildResult().getIntOr("Count", 1));
            orb.discard();
        }
        return sum;
    }

    private static BaseContainerBlockEntity barrel(GameTestHelper helper, BlockPos pos) {
        return place(helper, pos, Blocks.BARREL, BaseContainerBlockEntity.class);
    }

    private static void pipe(GameTestHelper helper, BlockPos pos, Block pipe, Direction out) {
        ((PipeBlockEntity<?>) place(helper, pos, pipe, BlockEntity.class)).setEnd(out, PipeEnd.OUT);
    }

    /** Joins the faces with a channel of its own. */
    private static void nodes(GameTestHelper helper, Kind kind, Map<BlockPos, Direction> from, Map<BlockPos, Direction> to) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        Map<BlockPos, Direction> all = new HashMap<>(from);
        all.putAll(to);
        all.forEach((pos, face) -> Nodes.put(level, new Node(helper.absolutePos(pos), face, helper.getBlockState(pos).getBlock(), DyeColor.CYAN, owner, Map.of())));
        Networks networks = Networks.of(level.getServer());
        int channel = networks.addChannel(networks.get(owner), "test", DyeColor.CYAN, kind).id();
        all.forEach((pos, face) -> Nodes.put(level, Nodes.at(level, helper.absolutePos(pos), face).withLink(channel, Link.OFF.withMode(from.containsKey(pos) ? Mode.EXTRACT : Mode.INSERT))));
    }

    // ---- kills ----

    /** Killed by the player or, without one, by the world. */
    private static <T extends Mob> void kill(GameTestHelper helper, EntityType<T> type, BlockPos pos, ServerPlayer player) {
        T mob = helper.spawnWithNoFreeWill(type, pos);
        mob.setBaby(false);
        for (EquipmentSlot slot : EquipmentSlot.VALUES) mob.setItemSlot(slot, ItemStack.EMPTY); // worn things are worth more
        DamageSource source = player == null ? helper.getLevel().damageSources().genericKill() : player.damageSources().playerAttack(player);
        mob.hurtServer(helper.getLevel(), source, 100_000F);
        helper.assertTrue(mob.isDeadOrDying(), type + " lives");
        mob.discard();
    }

    private static void killAmounts(GameTestHelper helper) {
        CradleBlockEntity cradle = IchorTests.cradle(helper, new BlockPos(2, 0, 2));
        ServerPlayer player = Tests.player(helper, new BlockPos(7, 0, 7));
        Map<EntityType<? extends Mob>, Integer> amounts = Map.of(EntityTypes.ZOMBIE, 200, EntityTypes.ENDERMAN, 400, EntityTypes.BLAZE, 400, EntityTypes.RAVAGER, 1_000, EntityTypes.WITHER, 3_000, EntityTypes.WARDEN, 4_000);
        amounts.forEach((type, mb) -> {
            kill(helper, type, AT, player);
            equal(helper, cradle.ichor(), mb, "mB from " + type);
            equal(helper, orbs(helper), 0, "orbs left of " + type);
            extract(cradle.tank, ichor(), 8_000);
        });
        kill(helper, EntityTypes.COW, AT, player);
        helper.assertTrue(cradle.ichor() >= 100 && cradle.ichor() <= 120, "a cow gives 100 to 120, not " + cradle.ichor());
        extract(cradle.tank, ichor(), 8_000);
        kill(helper, EntityTypes.ZOMBIE, AT, null);
        equal(helper, cradle.ichor(), 200, "mB from a zombie nobody killed");
        for (ItemEntity drop : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1))) drop.discard();
        Tests.remove(player);
        helper.succeed();
    }

    private static void killShares(GameTestHelper helper) {
        CradleBlockEntity a = IchorTests.cradle(helper, new BlockPos(1, 0, 4)), b = IchorTests.cradle(helper, new BlockPos(7, 0, 4)), c = IchorTests.cradle(helper, new BlockPos(4, 0, 7));
        List<CradleBlockEntity> all = List.of(a, b, c);
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 1));
        kill(helper, EntityTypes.ZOMBIE, AT, player);
        for (CradleBlockEntity cradle : all) helper.assertTrue(cradle.ichor() == 66 || cradle.ichor() == 67, "a third of 200 is not " + cradle.ichor());
        equal(helper, all.stream().mapToInt(CradleBlockEntity::ichor).sum(), 200, "all three together");
        equal(helper, orbs(helper), 0, "orbs");
        // One full, one with room for 10, one empty.
        for (CradleBlockEntity cradle : all) extract(cradle.tank, ichor(), 8_000);
        a.fill(8_000);
        b.fill(7_990);
        kill(helper, EntityTypes.ZOMBIE, AT, player);
        helper.assertTrue(a.ichor() == 8_000 && b.ichor() == 8_000 && c.ichor() == 190, "what does not fit goes to the others: " + a.ichor() + ", " + b.ichor() + ", " + c.ichor());
        equal(helper, orbs(helper), 0, "orbs while one has room");
        // Room for a quarter of it: 50 of 200 mB are a point and a quarter of 5.
        c.fill(7_760);
        kill(helper, EntityTypes.ZOMBIE, AT, player);
        equal(helper, c.ichor(), 8_000, "the last one");
        equal(helper, orbs(helper), 3, "orbs for what is left, never rounded up");
        kill(helper, EntityTypes.ZOMBIE, AT, player);
        equal(helper, orbs(helper), 5, "orbs when all are full");
        Tests.remove(player);
        helper.succeed();
    }

    private static void killRange(GameTestHelper helper) {
        CradleBlockEntity cradle = IchorTests.cradle(helper, new BlockPos(0, 0, 0));
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        kill(helper, EntityTypes.ZOMBIE, new BlockPos(8, 0, 0), player); // 8.06 blocks from its glass
        equal(helper, cradle.ichor(), 0, "mB from too far away");
        equal(helper, orbs(helper), 5, "its experience");
        kill(helper, EntityTypes.ZOMBIE, new BlockPos(7, 0, 3), player); // 7.7 blocks
        equal(helper, cradle.ichor(), 200, "mB from just near enough");
        equal(helper, orbs(helper), 0, "its experience");
        Tests.remove(player);
        helper.succeed();
    }

    private static int reserve(ServerPlayer player) {
        return ModAttachments.form(player).genome().orElseThrow().growth().reserve();
    }

    private static void drained(ServerPlayer player, int ichor) {
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withIchor(ichor));
    }

    private static void killWearer(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 1));
        Forms.wear(player, FormType.REAVER);
        int before = reserve(player);
        // Nobody else there: 20 mB for each point, and what is not drunk stays experience.
        drained(player, 500);
        kill(helper, EntityTypes.ZOMBIE, AT, player);
        equal(helper, ModAttachments.vitals(player).ichor(), 600, "the wearer alone");
        equal(helper, reserve(player) - before, 100, "the reserve of the wearer alone");
        equal(helper, orbs(helper), 0, "orbs");
        drained(player, 1_960);
        kill(helper, EntityTypes.ZOMBIE, AT, player);
        equal(helper, ModAttachments.vitals(player).ichor(), 2_000, "a nearly full wearer alone");
        equal(helper, orbs(helper), 3, "orbs for the 60 mB that did not fit");
        // With a cradle: half each.
        CradleBlockEntity cradle = IchorTests.cradle(helper, new BlockPos(1, 0, 4));
        drained(player, 500);
        before = reserve(player);
        kill(helper, EntityTypes.ZOMBIE, AT, player);
        equal(helper, ModAttachments.vitals(player).ichor(), 600, "the wearer beside a cradle");
        equal(helper, reserve(player) - before, 100, "the reserve beside a cradle");
        equal(helper, cradle.ichor(), 100, "the cradle beside a wearer");
        equal(helper, orbs(helper), 0, "orbs beside a cradle");
        // What the cradle has no room for is the wearer's.
        cradle.fill(7_870);
        drained(player, 500);
        kill(helper, EntityTypes.ZOMBIE, AT, player);
        helper.assertTrue(cradle.ichor() == 8_000 && ModAttachments.vitals(player).ichor() == 670, "30 and 170: " + cradle.ichor() + ", " + ModAttachments.vitals(player).ichor());
        equal(helper, orbs(helper), 0, "orbs beside a nearly full cradle");
        // A full cradle counts as none.
        drained(player, 500);
        kill(helper, EntityTypes.ZOMBIE, AT, player);
        equal(helper, ModAttachments.vitals(player).ichor(), 600, "the wearer beside a full cradle");
        Tests.remove(player);
        helper.succeed();
    }

    /** Seven zombies are 35 points of experience, with or without a cradle. */
    private static void killBroken(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 1));
        for (int i = 0; i < 7; i++) kill(helper, EntityTypes.ZOMBIE, AT, player);
        equal(helper, orbs(helper), 35, "without a cradle");
        BlockPos pos = new BlockPos(1, 0, 4);
        CradleBlockEntity cradle = IchorTests.cradle(helper, pos);
        for (int i = 0; i < 7; i++) kill(helper, EntityTypes.ZOMBIE, AT, player);
        equal(helper, cradle.ichor(), 1_400, "drunk");
        equal(helper, orbs(helper), 0, "orbs beside the cradle");
        cradle.fill(39); // not a whole point
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        equal(helper, orbs(helper), 35, "back from the broken cradle");
        Tests.remove(player);
        helper.succeed();
    }

    // ---- generator ----

    private static ItemStack symbiote(int upgrades) {
        ItemStack stack = new ItemStack(Cradle.SYMBIOTE.get());
        Growth growth = new Growth(List.of(Upgrade.values()).subList(0, upgrades), 777, Optional.empty());
        stack.set(ModComponents.SYMBIOTE, new SymbioteData(new Genome(Strain.STALKER, 1, 0xFF3B30, growth), 1_234));
        return stack;
    }

    private static SymbioteGeneratorBlockEntity generator(GameTestHelper helper, BlockPos pos, Direction facing, ItemStack symbiote) {
        helper.setBlock(pos, Machines.SYMBIOTE_GENERATOR.get().defaultBlockState().setValue(MachineBlock.FACING, facing));
        SymbioteGeneratorBlockEntity generator = helper.getBlockEntity(pos, SymbioteGeneratorBlockEntity.class);
        if (!symbiote.isEmpty()) generator.items.set(0, ItemResource.of(symbiote), 1);
        return generator;
    }

    private static void generatorRates(GameTestHelper helper) {
        SymbioteGeneratorBlockEntity empty = generator(helper, new BlockPos(1, 0, 1), Direction.NORTH, ItemStack.EMPTY);
        insert(empty.ichor, ichor(), 100);
        ticks(helper, empty, 50);
        helper.assertTrue(empty.energy.getAmountAsInt() == 0 && empty.ichor.amount() == 100 && empty.rate() == 0, "nothing runs in it, but it made " + empty.energy.getAmountAsInt());
        int[][] rates = {{0, 240}, {1, 264}, {3, 312}, {9, 456}, {10, 480}, {15, 480}}; // upgrades, FE per tick
        for (int[] rate : rates) {
            SymbioteGeneratorBlockEntity generator = generator(helper, AT, Direction.NORTH, symbiote(rate[0]));
            ticks(helper, generator, 100);
            equal(helper, generator.energy.getAmountAsInt(), 100 * 40, "FE of 100 ticks unfed with " + rate[0] + " upgrades");
            equal(helper, generator.rate(), 40, "rate unfed");
            generator.energy.set(0);
            equal(helper, insert(generator.ichor, ichor(), 70), 70, "ichor in");
            ticks(helper, generator, 50);
            equal(helper, generator.ichor.amount(), 20, "mB left after 50 ticks");
            equal(helper, generator.energy.getAmountAsInt(), 50 * rate[1], "FE of 50 ticks fed with " + rate[0] + " upgrades");
            equal(helper, generator.rate(), rate[1], "rate fed");
            ticks(helper, generator, 30); // 20 fed, 10 not
            equal(helper, generator.energy.getAmountAsInt(), 70 * rate[1] + 10 * 40, "FE after the last mB");
            helper.assertBlockProperty(AT, MachineBlock.LIT, true);
            helper.setBlock(AT, Blocks.AIR);
        }
        orbs(helper);
        for (ItemEntity drop : lying(helper, Cradle.SYMBIOTE.get())) drop.discard();
        helper.succeed();
    }

    private static void generatorFull(GameTestHelper helper) {
        SymbioteGeneratorBlockEntity generator = generator(helper, AT, Direction.NORTH, symbiote(0));
        insert(generator.ichor, ichor(), 1_000);
        generator.energy.set(49_400);
        ticks(helper, generator, 200);
        equal(helper, generator.energy.getAmountAsInt(), 49_880, "two more ticks fit");
        equal(helper, generator.ichor.amount(), 998, "mB left: none is used without room");
        equal(helper, generator.rate(), 0, "rate when full");
        helper.assertBlockProperty(AT, MachineBlock.LIT, false);
        equal(helper, generator.signal(), 14, "comparator nearly full");
        generator.energy.set(10_000);
        ticks(helper, generator, 10);
        equal(helper, generator.energy.getAmountAsInt(), 12_400, "goes on when there is room");
        equal(helper, generator.ichor.amount(), 988, "mB left then");
        helper.succeed();
    }

    /** Nodes remember what a face gave them. */
    private static void generatorTurned(GameTestHelper helper) {
        SymbioteGeneratorBlockEntity generator = generator(helper, AT, Direction.SOUTH, symbiote(0));
        generator.energy.set(5_000);
        var north = BlockCapabilityCache.create(Capabilities.Energy.BLOCK, helper.getLevel(), helper.absolutePos(AT), Direction.NORTH);
        var east = BlockCapabilityCache.create(Capabilities.Energy.BLOCK, helper.getLevel(), helper.absolutePos(AT), Direction.EAST);
        helper.assertTrue(north.getCapability() != null && east.getCapability() == null, "the back is north");
        try (Transaction transaction = Transaction.openRoot()) {
            equal(helper, north.getCapability().extract(4_800, transaction), 4_800, "FE a node takes at once, for 480 FE per tick");
        }
        helper.setBlock(AT, generator.getBlockState().setValue(MachineBlock.FACING, Direction.WEST));
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(AT)) == generator, "the same generator");
        helper.assertTrue(north.getCapability() == null && east.getCapability() != null, "the back is east now");
        helper.succeed();
    }

    private static void generatorFaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            helper.setBlock(AT, Blocks.AIR);
            SymbioteGeneratorBlockEntity generator = generator(helper, AT, facing, symbiote(0));
            generator.energy.set(5_000);
            for (Direction side : Direction.values()) {
                boolean back = side == facing.getOpposite();
                String where = side + " when it looks " + facing;
                var energy = level.getCapability(Capabilities.Energy.BLOCK, at, side);
                var ichor = level.getCapability(Capabilities.Fluid.BLOCK, at, side);
                helper.assertTrue(back == (energy != null), "energy at " + where);
                helper.assertTrue(back == (ichor == null), "ichor at " + where);
                helper.assertTrue(level.getCapability(Capabilities.Item.BLOCK, at, side) == null, "a pipe could take the symbiote at " + where);
                if (back) {
                    try (Transaction transaction = Transaction.openRoot()) {
                        equal(helper, energy.insert(100, transaction), 0, "FE in");
                        equal(helper, energy.extract(100, transaction), 100, "FE out");
                    }
                } else {
                    equal(helper, insert(ichor, water(), 100), 0, "water at " + where);
                    equal(helper, insert(ichor, ichor(), 100), 100, "ichor at " + where);
                    equal(helper, extract(ichor, ichor(), 100), 0, "ichor out at " + where);
                }
            }
            equal(helper, generator.ichor.amount(), 500, "mB from five faces");
        }
        for (ItemEntity drop : lying(helper, Cradle.SYMBIOTE.get())) drop.discard();
        orbs(helper);
        helper.succeed();
    }

    /** Conduits at four faces with a press behind each: only the one at the back gets something. */
    private static void generatorConduits(GameTestHelper helper) {
        SymbioteGeneratorBlockEntity generator = generator(helper, AT, Direction.EAST, symbiote(0));
        generator.energy.set(6_000);
        Map<Direction, DiePressBlockEntity> presses = new HashMap<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(AT.relative(side), Machines.FLUX_CONDUIT.get());
            presses.put(side, place(helper, AT.relative(side, 2), Machines.DIE_PRESS.get(), DiePressBlockEntity.class));
        }
        helper.runAfterDelay(30, () -> {
            presses.forEach((side, press) -> {
                int got = press.energy.getAmountAsInt();
                helper.assertTrue(side == Direction.WEST ? got >= 6_000 + 20 * 40 && got <= 6_000 + 32 * 40 : got == 0, "the press at " + side + " got " + got);
            });
            equal(helper, generator.energy.getAmountAsInt(), 0, "FE that stayed");
            helper.succeed();
        });
    }

    private static void generatorNodes(GameTestHelper helper) {
        BlockPos good = new BlockPos(1, 0, 1), wrong = new BlockPos(7, 0, 1), one = new BlockPos(1, 0, 4), two = new BlockPos(7, 0, 4), tank = new BlockPos(4, 0, 7);
        SymbioteGeneratorBlockEntity a = generator(helper, good, Direction.SOUTH, symbiote(0)), b = generator(helper, wrong, Direction.SOUTH, symbiote(0));
        a.energy.set(5_000);
        b.energy.set(5_000);
        DiePressBlockEntity first = place(helper, one, Machines.DIE_PRESS.get(), DiePressBlockEntity.class), second = place(helper, two, Machines.DIE_PRESS.get(), DiePressBlockEntity.class);
        nodes(helper, Kind.ENERGY, Map.of(good, Direction.NORTH), Map.of(one, Direction.UP)); // at the back
        nodes(helper, Kind.ENERGY, Map.of(wrong, Direction.EAST), Map.of(two, Direction.UP));
        TankBlockEntity ichor = place(helper, tank, Machines.ICHOR_TANK.get(), TankBlockEntity.class);
        insert(ichor.fluid, ichor(), 9_000);
        nodes(helper, Kind.ICHOR, Map.of(tank, Direction.UP), Map.of(good, Direction.UP, wrong, Direction.WEST));
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(first.energy.getAmountAsInt() >= 5_000, "the node at the back gave only " + first.energy.getAmountAsInt());
            equal(helper, second.energy.getAmountAsInt(), 0, "FE from a node at the side");
            helper.assertTrue(b.energy.getAmountAsInt() > 5_000, "it has some, but nowhere to go");
            helper.assertTrue(a.ichor.amount() > 0 && b.ichor.amount() > 0, "both get ichor: " + a.ichor.amount() + ", " + b.ichor.amount());
            helper.succeed();
        });
    }

    private static void generatorSymbiote(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        ItemStack mine = symbiote(12);
        mine.set(DataComponents.CUSTOM_NAME, Component.literal("Edgar"));
        ItemStack before = mine.copy();
        SymbioteGeneratorBlockEntity generator = generator(helper, AT, Direction.NORTH, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Ichor.BUCKET.get()));
        click(helper, player, AT);
        equal(helper, generator.ichor.amount(), 1_000, "mB from a bucket");
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "an empty bucket stays");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        click(helper, player, AT);
        helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "water is not taken");
        player.setItemInHand(InteractionHand.MAIN_HAND, mine);
        player.openMenu(generator);
        helper.assertTrue(player.containerMenu instanceof SymbioteGeneratorMenu, "no screen");
        int hand = 1 + 27 + player.getInventory().getSelectedSlot();
        player.containerMenu.clicked(hand, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertTrue(player.getMainHandItem().isEmpty() && ItemStack.matches(generator.symbiote(), before), "put in: " + generator.symbiote());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
        player.containerMenu.clicked(hand, 0, ContainerInput.QUICK_MOVE, player);
        equal(helper, player.getInventory().countItem(Items.DIRT), 1, "dirt that stays outside");
        player.getInventory().clearContent();
        ticks(helper, generator, 100);
        equal(helper, generator.ichor.amount(), 900, "mB after 100 ticks");
        player.containerMenu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
        List<ItemStack> back = player.getInventory().getNonEquipmentItems().stream().filter(stack -> !stack.isEmpty()).toList();
        helper.assertTrue(back.size() == 1 && ItemStack.matches(back.getFirst(), before) && generator.symbiote().isEmpty(), "taken out changed: " + back);
        player.closeContainer();
        // Once more, and then the block breaks.
        generator.items.set(0, ItemResource.of(back.getFirst()), 1);
        generator.energy.set(0);
        ticks(helper, generator, 100);
        helper.getLevel().destroyBlock(helper.absolutePos(AT), true);
        List<ItemEntity> dropped = lying(helper, Cradle.SYMBIOTE.get());
        helper.assertTrue(dropped.size() == 1 && ItemStack.matches(dropped.getFirst().getItem(), before), "dropped changed: " + dropped);
        equal(helper, lying(helper, Machines.SYMBIOTE_GENERATOR_ITEM.get()).size(), 1, "the generator itself");
        equal(helper, orbs(helper), 800 / 40, "points for the 800 mB in it");
        Tests.remove(player);
        helper.succeed();
    }

    /** Saved, gone, and back at the same place. */
    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> T reload(GameTestHelper helper, T entity) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = entity.saveWithFullMetadata(registries);
        BlockEntity copy = BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(), saved, registries);
        helper.getLevel().setBlockEntity(copy);
        helper.assertTrue(copy != entity && helper.getLevel().getBlockEntity(copy.getBlockPos()) == copy, "not loaded");
        return (T) copy;
    }

    private static void generatorSaves(GameTestHelper helper) {
        ItemStack before = symbiote(5);
        SymbioteGeneratorBlockEntity generator = generator(helper, AT, Direction.NORTH, before.copy());
        insert(generator.ichor, ichor(), 500);
        ticks(helper, generator, 10);
        SymbioteGeneratorBlockEntity loaded = reload(helper, generator);
        helper.assertTrue(ItemStack.matches(loaded.symbiote(), before), "the symbiote changed: " + loaded.symbiote());
        helper.assertTrue(loaded.energy.getAmountAsInt() == 3_600 && loaded.ichor.amount() == 490 && loaded.rate() == 360, "loaded " + loaded.energy.getAmountAsInt() + " FE, " + loaded.ichor.amount() + " mB, " + loaded.rate() + " FE/t");
        ticks(helper, loaded, 10);
        helper.assertTrue(loaded.energy.getAmountAsInt() == 7_200 && loaded.ichor.amount() == 480, "goes on");
        helper.succeed();
    }

    // ---- focuser ----

    private static LaserFocuserBlockEntity focuser(GameTestHelper helper, int plates, int cores, int stars) {
        LaserFocuserBlockEntity focuser = place(helper, AT, Machines.LASER_FOCUSER.get(), LaserFocuserBlockEntity.class);
        ResourceHandler<ItemResource> top = focuser.itemsFor(Direction.UP);
        equal(helper, insert(top, item(Items.NETHER_STAR), stars), stars, "stars in");
        equal(helper, insert(top, item(Components.FLUX_CORE.get()), cores), cores, "flux cores in");
        equal(helper, insert(top, item(Components.CINDERSTEEL_PLATE.get()), plates), plates, "plates in");
        return focuser;
    }

    private static int inside(MachineBlockEntity machine, Item item) {
        return machine.items.copyToList().stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void focused(GameTestHelper helper, LaserFocuserBlockEntity focuser, int stars, String when) {
        equal(helper, focuser.items.getAmountAsInt(LaserFocuserBlockEntity.OUTPUT), stars, "star cores " + when);
        equal(helper, inside(focuser, Components.STAR_CORE.get()), stars, "star cores in any slot " + when);
    }

    private static void focuserExact(GameTestHelper helper) {
        LaserFocuserBlockEntity focuser = focuser(helper, 5, 6, 2);
        long used = powered(helper, focuser, 1_499);
        focused(helper, focuser, 0, "a tick early");
        equal(helper, inside(focuser, Items.NETHER_STAR), 2, "nothing is used up before the end: stars");
        used += powered(helper, focuser, 1);
        focused(helper, focuser, 1, "after 75 seconds");
        equal(helper, used, 3_000_000, "FE");
        equal(helper, inside(focuser, Components.CINDERSTEEL_PLATE.get()), 1, "plates left");
        equal(helper, inside(focuser, Components.FLUX_CORE.get()), 2, "flux cores left");
        equal(helper, inside(focuser, Items.NETHER_STAR), 1, "stars left");
        equal(helper, powered(helper, focuser, 100), 0, "FE without enough items");
        helper.assertTrue(focuser.status() == WorkBlockEntity.Status.IDLE, "status " + focuser.status());
        // One flux core short of the next one is not enough, one more is.
        insert(focuser.itemsFor(Direction.UP), item(Components.CINDERSTEEL_PLATE.get()), 3);
        insert(focuser.itemsFor(Direction.UP), item(Components.FLUX_CORE.get()), 1);
        equal(helper, powered(helper, focuser, 100), 0, "FE with three flux cores");
        insert(focuser.itemsFor(Direction.UP), item(Components.FLUX_CORE.get()), 1);
        equal(helper, powered(helper, focuser, 1_500), 3_000_000, "FE of the second");
        focused(helper, focuser, focuser.items.getResource(LaserFocuserBlockEntity.OUTPUT).toStack().getMaxStackSize() > 1 ? 2 : 1, "after the second");
        helper.succeed();
    }

    private static void focuserPauses(GameTestHelper helper) {
        LaserFocuserBlockEntity focuser = focuser(helper, 4, 4, 1);
        long used = powered(helper, focuser, 700);
        focuser.energy.set(0);
        ticks(helper, focuser, 300);
        equal(helper, focuser.progress(), 700, "progress without power");
        helper.assertTrue(focuser.status() == WorkBlockEntity.Status.STARVED, "status " + focuser.status());
        helper.assertBlockProperty(AT, MachineBlock.LIT, false);
        focuser = reload(helper, focuser);
        equal(helper, focuser.progress(), 700, "progress after loading");
        used += powered(helper, focuser, 799);
        focused(helper, focuser, 0, "a tick early");
        used += powered(helper, focuser, 1);
        focused(helper, focuser, 1, "after the break");
        equal(helper, used, 3_000_000, "FE with a break in between");
        helper.succeed();
    }

    /** Exactly enough energy is enough, also when the last of it comes late. */
    private static void focuserLastEnergy(GameTestHelper helper) {
        LaserFocuserBlockEntity focuser = focuser(helper, 4, 4, 1);
        powered(helper, focuser, 1_490);
        focuser.energy.set(10 * 2_000 - 1);
        ticks(helper, focuser, 50);
        focused(helper, focuser, 0, "one FE short");
        focuser.energy.set(focuser.energy.getAmountAsInt() + 1);
        ticks(helper, focuser, 50);
        focused(helper, focuser, 1, "with the last FE");
        equal(helper, focuser.energy.getAmountAsInt(), 0, "FE left");
        helper.succeed();
    }

    private static void focuserFull(GameTestHelper helper) {
        LaserFocuserBlockEntity focuser = focuser(helper, 4, 4, 1);
        ItemStack core = new ItemStack(Components.STAR_CORE.get());
        focuser.items.set(LaserFocuserBlockEntity.OUTPUT, ItemResource.of(core), core.getMaxStackSize());
        equal(helper, powered(helper, focuser, 200), 0, "FE while the output is full");
        helper.assertTrue(focuser.status() == WorkBlockEntity.Status.FULL, "status " + focuser.status());
        equal(helper, inside(focuser, Items.NETHER_STAR), 1, "the star waits");
        equal(helper, extract(focuser.itemsFor(Direction.DOWN), ItemResource.of(core), 1), 1, "one out below");
        equal(helper, powered(helper, focuser, 1_500), 3_000_000, "FE when there is room");
        focused(helper, focuser, core.getMaxStackSize(), "full again");
        helper.succeed();
    }


    /** More plates than one slot holds must not block the others. Out it goes below. */
    private static void focuserPipes(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 1, 4), from = at.west(2), pipe = at.west();
        BaseContainerBlockEntity chest = barrel(helper, from);
        chest.setItem(0, new ItemStack(Components.CINDERSTEEL_PLATE.get(), 64));
        chest.setItem(1, new ItemStack(Components.CINDERSTEEL_PLATE.get(), 6));
        chest.setItem(2, new ItemStack(Items.DIRT, 3));
        chest.setItem(3, new ItemStack(Components.FLUX_CORE.get(), 5));
        chest.setItem(4, new ItemStack(Items.NETHER_STAR, 1));
        LaserFocuserBlockEntity focuser = place(helper, at, Machines.LASER_FOCUSER.get(), LaserFocuserBlockEntity.class);
        HopperBlockEntity hopper = place(helper, at.below(), Blocks.HOPPER, HopperBlockEntity.class);
        pipe(helper, pipe, Pipes.ITEM_PIPE.get(), Direction.WEST);
        for (Direction side : Direction.values()) equal(helper, insert(focuser.itemsFor(side), item(Items.DIRT), 1), 0, "dirt at " + side);
        equal(helper, insert(focuser.itemsFor(Direction.DOWN), item(Items.NETHER_STAR), 1), 0, "a star from below");
        helper.runAfterDelay(200, () -> {
            equal(helper, inside(focuser, Components.CINDERSTEEL_PLATE.get()), 64, "plates in");
            equal(helper, inside(focuser, Components.FLUX_CORE.get()), 5, "flux cores in");
            equal(helper, inside(focuser, Items.NETHER_STAR), 1, "stars in");
            equal(helper, chest.countItem(Components.CINDERSTEEL_PLATE.get()), 6, "plates that stay in the chest");
            equal(helper, chest.countItem(Items.DIRT), 3, "dirt that stays in the chest");
            helper.assertTrue(hopper.isEmpty(), "the hopper took something it should not");
            equal(helper, powered(helper, focuser, 1_500), 3_000_000, "FE");
        });
        helper.runAfterDelay(230, () -> {
            equal(helper, hopper.countItem(Components.STAR_CORE.get()), 1, "star cores in the hopper");
            equal(helper, inside(focuser, Components.CINDERSTEEL_PLATE.get()) + chest.countItem(Components.CINDERSTEEL_PLATE.get()), 66, "plates left");
            helper.succeed();
        });
    }

    // ---- geode ----

    private record Crystal(Item item, int ichor, int ticks) {}

    private static List<Crystal> crystals() { // our own item exists only later than this class
        return List.of(new Crystal(Items.AMETHYST_SHARD, 100, 1_200), new Crystal(Items.QUARTZ, 100, 1_200), new Crystal(Items.REDSTONE, 100, 1_200),
            new Crystal(Items.GLOWSTONE_DUST, 100, 1_200), new Crystal(Items.LAPIS_LAZULI, 150, 1_800), new Crystal(Items.EMERALD, 1_000, 9_600), new Crystal(Items.DIAMOND, 1_500, 12_000),
            new Crystal(Items.ECHO_SHARD, 2_000, 18_000), new Crystal(dev.scultech.machine.Components.LATTICE_CRYSTAL.get(), 3_000, 12_000));
    }

    private static IchorGeodeBlockEntity geode(GameTestHelper helper, Item crystal) {
        IchorGeodeBlockEntity geode = place(helper, AT, Machines.ICHOR_GEODE.get(), IchorGeodeBlockEntity.class);
        choose(helper, geode, crystal);
        return geode;
    }

    /** By hand, with more than one: only one goes in. */
    private static void choose(GameTestHelper helper, IchorGeodeBlockEntity geode, Item crystal) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        player.openMenu(geode);
        player.containerMenu.clicked(IchorGeodeBlockEntity.GEM, 0, ContainerInput.PICKUP, player); // the old one comes out
        player.containerMenu.setCarried(new ItemStack(crystal, 6));
        player.containerMenu.clicked(IchorGeodeBlockEntity.GEM, 0, ContainerInput.PICKUP, player);
        equal(helper, player.containerMenu.getCarried().getCount(), 5, "gems left in the hand");
        helper.assertTrue(geode.items.getResource(IchorGeodeBlockEntity.GEM).is(crystal) && geode.items.getAmountAsInt(IchorGeodeBlockEntity.GEM) == 1, "the gem is not in its slot");
        player.closeContainer();
        Tests.remove(player);
    }

    private static int copies(IchorGeodeBlockEntity geode, Item item) {
        return geode.items.getResource(IchorGeodeBlockEntity.OUTPUT).is(item) ? geode.items.getAmountAsInt(IchorGeodeBlockEntity.OUTPUT) : 0;
    }

    private static void geodeExact(GameTestHelper helper) {
        IchorGeodeBlockEntity geode = place(helper, AT, Machines.ICHOR_GEODE.get(), IchorGeodeBlockEntity.class);
        insert(geode.ichor, ichor(), 50);
        ticks(helper, geode, 2_000);
        helper.assertTrue(geode.items.getAmountAsInt(1) == 0 && geode.ichor.amount() == 50, "there is no gem in it");
        extractAll(geode);
        for (Crystal crystal : crystals()) {
            choose(helper, geode, crystal.item);
            equal(helper, insert(geode.ichor, ichor(), crystal.ichor), crystal.ichor, "ichor in");
            ticks(helper, geode, crystal.ticks - 1);
            equal(helper, geode.items.getAmountAsInt(1), 0, crystal.item + " a tick early");
            helper.assertTrue(geode.ichor.amount() > 0, crystal.item + " needs its last mB in the last tick");
            ticks(helper, geode, 1);
            equal(helper, copies(geode, crystal.item), 1, crystal.item.toString());
            equal(helper, geode.ichor.amount(), 0, "mB left by " + crystal.item);
            geode.items.set(1, ItemResource.EMPTY, 0);
        }
        helper.succeed();
    }

    /** Nobody else may take it out. */
    private static void extractAll(IchorGeodeBlockEntity geode) {
        geode.ichor.set(net.neoforged.neoforge.fluids.FluidStack.EMPTY);
    }

    private static void geodeDry(GameTestHelper helper) {
        IchorGeodeBlockEntity geode = geode(helper, Items.DIAMOND);
        insert(geode.ichor, ichor(), 700);
        ticks(helper, geode, 12_000);
        int half = geode.progress();
        helper.assertTrue(geode.ichor.amount() == 0 && half >= 5_600 && half < 5_608, "700 of 1,500 mB last for 5,600 of 12,000 ticks, not " + half);
        helper.assertTrue(geode.status() == WorkBlockEntity.Status.STARVED, "status " + geode.status());
        helper.assertBlockProperty(AT, MachineBlock.LIT, false);
        geode = reload(helper, geode);
        ticks(helper, geode, 500);
        equal(helper, geode.progress(), half, "progress after a dry while and loading");
        insert(geode.ichor, ichor(), 800);
        ticks(helper, geode, 12_000 - half - 1);
        equal(helper, copies(geode, Items.DIAMOND), 0, "diamonds a tick early");
        ticks(helper, geode, 1);
        equal(helper, copies(geode, Items.DIAMOND), 1, "diamonds");
        equal(helper, geode.ichor.amount(), 0, "mB left");
        helper.succeed();
    }

    private static void geodeFull(GameTestHelper helper) {
        IchorGeodeBlockEntity geode = geode(helper, Items.QUARTZ);
        insert(geode.ichor, ichor(), 1_000);
        geode.items.set(1, item(Items.QUARTZ), 63);
        ticks(helper, geode, 5_000);
        equal(helper, copies(geode, Items.QUARTZ), 64, "quartz");
        equal(helper, geode.ichor.amount(), 900, "mB left when full");
        helper.assertTrue(geode.status() == WorkBlockEntity.Status.FULL, "status " + geode.status());
        extract(geode.itemsFor(Direction.DOWN), item(Items.QUARTZ), 64);
        ticks(helper, geode, 1_200);
        equal(helper, copies(geode, Items.QUARTZ), 1, "goes on when there is room");
        helper.succeed();
    }

    private static void geodeChange(GameTestHelper helper) {
        IchorGeodeBlockEntity geode = geode(helper, Items.QUARTZ);
        insert(geode.ichor, ichor(), 1_000);
        ticks(helper, geode, 600);
        equal(helper, geode.ichor.amount(), 950, "mB after half a quartz");
        choose(helper, geode, Items.QUARTZ);
        ticks(helper, geode, 1);
        equal(helper, geode.progress(), 601, "the same crystal again changes nothing");
        choose(helper, geode, Items.LAPIS_LAZULI);
        ticks(helper, geode, 1_799);
        equal(helper, copies(geode, Items.LAPIS_LAZULI), 0, "starts from the beginning");
        ticks(helper, geode, 1);
        equal(helper, copies(geode, Items.LAPIS_LAZULI), 1, "lapis");
        equal(helper, copies(geode, Items.QUARTZ), 0, "quartz");
        int left = geode.ichor.amount();
        helper.assertTrue(left == 799 || left == 800, "50 for the lost quartz and 150 for the lapis, but left are " + left);
        // Another kind in the only slot: it waits.
        choose(helper, geode, Items.REDSTONE);
        ticks(helper, geode, 2_000);
        helper.assertTrue(copies(geode, Items.LAPIS_LAZULI) == 1 && geode.ichor.amount() == left && geode.status() == WorkBlockEntity.Status.FULL, "it should wait for its slot");
        extract(geode.itemsFor(Direction.UP), item(Items.LAPIS_LAZULI), 1);
        ticks(helper, geode, 1_200);
        equal(helper, copies(geode, Items.REDSTONE), 1, "redstone");
        helper.succeed();
    }

    private static void geodeSides(GameTestHelper helper) {
        IchorGeodeBlockEntity geode = geode(helper, Items.QUARTZ);
        geode.items.set(1, item(Items.QUARTZ), 6);
        int filled = 0;
        for (Direction side : Direction.values()) {
            var fluid = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(AT), side);
            var items = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(AT), side);
            equal(helper, insert(fluid, water(), 100), 0, "water at " + side);
            equal(helper, insert(fluid, ichor(), 100), 100, "ichor at " + side);
            filled += 100;
            equal(helper, extract(fluid, ichor(), 100), 0, "ichor pulled out at " + side);
            equal(helper, geode.ichor.amount(), filled, "mB inside");
            equal(helper, insert(items, item(Items.QUARTZ), 1), 0, "quartz put in at " + side);
            equal(helper, extract(items, item(Items.QUARTZ), 1), 1, "quartz out at " + side);
        }
        equal(helper, insert(geode.ichor, ichor(), 20_000), 8_000 - filled, "what still fits");
        helper.succeed();
    }

    private static void geodePipes(GameTestHelper helper) {
        TankBlockEntity tank = place(helper, AT.west(2), Machines.ICHOR_TANK.get(), TankBlockEntity.class), thief = place(helper, AT.north(2), Machines.ICHOR_TANK.get(), TankBlockEntity.class);
        insert(tank.fluid, ichor(), 1_000);
        IchorGeodeBlockEntity geode = geode(helper, Items.QUARTZ);
        pipe(helper, AT.west(), Pipes.FLUID_PIPE.get(), Direction.WEST);
        pipe(helper, AT.north(), Pipes.FLUID_PIPE.get(), Direction.SOUTH); // wants to pull from the geode
        BaseContainerBlockEntity chest = barrel(helper, AT.east(2));
        pipe(helper, AT.east(), Pipes.ITEM_PIPE.get(), Direction.WEST);
        helper.runAfterDelay(60, () -> {
            equal(helper, tank.fluid.amount(), 0, "mB left in the tank");
            helper.assertTrue(geode.ichor.amount() > 980, "mB in the geode: " + geode.ichor.amount());
            equal(helper, thief.fluid.amount(), 0, "mB pulled out");
            ticks(helper, geode, 1_200);
        });
        helper.runAfterDelay(100, () -> {
            equal(helper, chest.countItem(Items.QUARTZ), 1, "quartz in the chest");
            helper.succeed();
        });
    }

    private static void geodeNodes(GameTestHelper helper) {
        BlockPos from = new BlockPos(1, 0, 1), to = new BlockPos(7, 0, 7), thief = new BlockPos(1, 0, 7);
        TankBlockEntity tank = place(helper, from, Machines.ICHOR_TANK.get(), TankBlockEntity.class), other = place(helper, thief, Machines.ICHOR_TANK.get(), TankBlockEntity.class);
        insert(tank.fluid, ichor(), 1_000);
        IchorGeodeBlockEntity geode = geode(helper, Items.QUARTZ);
        BaseContainerBlockEntity chest = barrel(helper, to);
        nodes(helper, Kind.ICHOR, Map.of(from, Direction.UP), Map.of(AT, Direction.UP));
        nodes(helper, Kind.ICHOR, Map.of(AT, Direction.NORTH), Map.of(thief, Direction.UP));
        nodes(helper, Kind.ITEM, Map.of(AT, Direction.EAST), Map.of(to, Direction.UP));
        helper.runAfterDelay(60, () -> {
            equal(helper, tank.fluid.amount(), 0, "mB left in the tank");
            equal(helper, other.fluid.amount(), 0, "mB pulled out");
            ticks(helper, geode, 1_200);
        });
        helper.runAfterDelay(120, () -> {
            equal(helper, chest.countItem(Items.QUARTZ), 1, "quartz in the chest");
            helper.succeed();
        });
    }

    // ---- drill ----

    private static final Map<Item, Integer> ORES = Map.of(Items.COPPER_ORE, 34, Items.IRON_ORE, 34, Items.REDSTONE_ORE, 14, Items.GOLD_ORE, 10, Items.LAPIS_ORE, 5, Items.DIAMOND_ORE, 2, Items.EMERALD_ORE, 1);

    private static CoreDrillBlockEntity drill(GameTestHelper helper, BlockPos pos) {
        return place(helper, pos, Machines.CORE_DRILL.get(), CoreDrillBlockEntity.class);
    }

    private static int ores(MachineBlockEntity drill) {
        return ORES.keySet().stream().mapToInt(ore -> inside(drill, ore)).sum();
    }

    private static void drillExact(GameTestHelper helper) {
        CoreDrillBlockEntity drill = drill(helper, AT);
        long used = powered(helper, drill, 599);
        equal(helper, ores(drill), 0, "ores a tick early");
        used += powered(helper, drill, 1);
        equal(helper, ores(drill), 1, "ores after 30 seconds");
        equal(helper, used, 120_000, "FE for one");
        // A break in the middle, also over saving: the same ore, no FE more.
        used = powered(helper, drill, 250);
        ItemStack next = drill.result().copy();
        int had = inside(drill, next.getItem());
        drill.energy.set(0);
        ticks(helper, drill, 100);
        equal(helper, drill.progress(), 250, "progress without power");
        helper.assertTrue(drill.status() == WorkBlockEntity.Status.STARVED, "status " + drill.status());
        drill = reload(helper, drill);
        used += powered(helper, drill, 340);
        // The last ten ticks with exactly what they need, and the last FE late.
        drill.energy.set(1_999);
        ticks(helper, drill, 30);
        equal(helper, ores(drill), 1, "ores one FE short");
        used += 1_999 - drill.energy.getAmountAsInt();
        drill.energy.set(drill.energy.getAmountAsInt() + 1);
        used += drill.energy.getAmountAsInt();
        ticks(helper, drill, 30);
        equal(helper, ores(drill), 2, "ores with the last FE");
        equal(helper, used, 120_000, "FE for the second");
        equal(helper, inside(drill, next.getItem()), had + 1, "the ore it had begun: " + next);
        helper.succeed();
    }

    private static void drillWeights(GameTestHelper helper) {
        CoreDrillBlockEntity drill = drill(helper, AT);
        int draws = 20_000;
        Map<Item, Integer> found = new HashMap<>();
        int before = ModConfig.SYNCED.drillTicks.get();
        ModConfig.SYNCED.drillTicks.set(1); // no other test runs until it is back
        try {
            for (int i = 0; i < draws; i++) {
                powered(helper, drill, 1);
                ItemStack ore = drill.items.copyToList().getFirst();
                found.merge(ore.getItem(), ore.getCount(), Integer::sum);
                drill.items.set(0, ItemResource.EMPTY, 0);
            }
        } finally {
            ModConfig.SYNCED.drillTicks.set(before);
        }
        helper.assertTrue(found.keySet().equals(ORES.keySet()), "brought up " + found);
        equal(helper, found.values().stream().mapToInt(Integer::intValue).sum(), draws, "ores from " + draws + " draws");
        ORES.forEach((ore, percent) -> {
            double chance = percent / 100.0, off = Math.abs(found.get(ore) - draws * chance);
            helper.assertTrue(off < 5.5 * Math.sqrt(draws * chance * (1 - chance)), ore + ": " + found.get(ore) + " of " + draws + " is not " + percent + " percent");
        });
        helper.succeed();
    }

    private static void drillTouchesNothing(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 2, 4);
        Block[] ground = {Blocks.IRON_ORE, Blocks.DIAMOND_ORE, Blocks.DIRT, Blocks.STONE, Blocks.COPPER_ORE};
        int next = 0;
        for (BlockPos pos : BlockPos.betweenClosed(2, 0, 2, 6, 4, 6)) helper.setBlock(pos.immutable(), ground[next++ % ground.length]);
        CoreDrillBlockEntity drill = drill(helper, at);
        Map<BlockPos, BlockState> before = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(0, -1, 0, 8, 5, 8)) if (!pos.equals(at)) before.put(pos.immutable(), helper.getBlockState(pos));
        powered(helper, drill, 10 * 600);
        equal(helper, ores(drill), 10, "ores");
        before.forEach((pos, state) -> helper.assertTrue(helper.getBlockState(pos).equals(state), "changed at " + pos + ": " + helper.getBlockState(pos)));
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1)).isEmpty(), "something lies around");
        helper.succeed();
    }

    private static void drillFull(GameTestHelper helper) {
        CoreDrillBlockEntity drill = drill(helper, AT);
        for (int slot = 0; slot < 9; slot++) drill.items.set(slot, item(Items.COBBLESTONE), 1);
        equal(helper, powered(helper, drill, 700), 0, "FE while every slot is taken");
        helper.assertTrue(drill.status() == WorkBlockEntity.Status.FULL, "status " + drill.status());
        ItemStack waiting = drill.result().copy();
        drill.items.set(4, ItemResource.of(waiting), 64);
        equal(helper, powered(helper, drill, 700), 0, "FE while its stack is full");
        drill.items.set(4, ItemResource.of(waiting), 63);
        equal(helper, powered(helper, drill, 600), 120_000, "FE when one more fits");
        equal(helper, inside(drill, waiting.getItem()), 64, "the ore it had waited with: " + waiting);
        helper.succeed();
    }

    private static void drillOut(GameTestHelper helper) {
        BlockPos one = new BlockPos(2, 1, 2), two = new BlockPos(6, 1, 2), three = new BlockPos(2, 0, 7), chest = new BlockPos(6, 0, 7);
        HopperBlockEntity hopper = place(helper, one.below(), Blocks.HOPPER, HopperBlockEntity.class);
        CoreDrillBlockEntity a = drill(helper, one), b = drill(helper, two), c = drill(helper, three);
        BaseContainerBlockEntity piped = barrel(helper, two.east(2)), noded = barrel(helper, chest);
        pipe(helper, two.east(), Pipes.ITEM_PIPE.get(), Direction.WEST);
        nodes(helper, Kind.ITEM, Map.of(three, Direction.UP), Map.of(chest, Direction.UP));
        for (CoreDrillBlockEntity drill : List.of(a, b, c)) {
            for (Direction side : Direction.values()) equal(helper, insert(drill.itemsFor(side), item(Items.IRON_ORE), 1), 0, "ore put in at " + side);
            powered(helper, drill, 1_800);
            equal(helper, ores(drill), 3, "ores");
            drill.energy.set(0);
        }
        helper.runAfterDelay(100, () -> {
            for (var target : List.of(hopper, piped, noded)) equal(helper, ORES.keySet().stream().mapToInt(target::countItem).sum(), 3, "ores in " + target.getBlockState());
            for (CoreDrillBlockEntity drill : List.of(a, b, c)) equal(helper, ores(drill), 0, "ores left");
            helper.succeed();
        });
    }

    // ---- tanks ----

    private static TankBlockEntity tank(GameTestHelper helper, BlockPos pos, boolean ichor) {
        return place(helper, pos, (ichor ? Machines.ICHOR_TANK : Machines.FLUID_TANK).get(), TankBlockEntity.class);
    }

    private static void holds(GameTestHelper helper, TankBlockEntity tank, FluidResource fluid, int amount, String when) {
        helper.assertTrue(tank.fluid.amount() == amount && (amount == 0 || tank.fluid.getResource(0).equals(fluid)), when + ": should hold " + amount + " of " + fluid + " but holds " + tank.fluid.stack());
    }

    private static void tankHandler(GameTestHelper helper) {
        TankBlockEntity ichor = tank(helper, new BlockPos(2, 0, 4), true), fluid = tank(helper, new BlockPos(6, 0, 4), false);
        for (Direction side : Direction.values()) {
            var a = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, ichor.getBlockPos(), side);
            var b = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, fluid.getBlockPos(), side);
            helper.assertFalse(a.isValid(0, water()) || a.isValid(0, lava()) || b.isValid(0, ichor()), "says it takes what it does not at " + side);
            helper.assertTrue(insert(a, water(), 1_000) == 0 && insert(a, lava(), 1_000) == 0, "the ichor tank took something else at " + side);
            equal(helper, insert(b, ichor(), 1_000), 0, "ichor in the fluid tank at " + side);
            equal(helper, insert(a, ichor(), 1_000), 1_000, "ichor in at " + side);
            equal(helper, insert(b, water(), 1_000), 1_000, "water in at " + side);
            equal(helper, insert(b, lava(), 1_000), 0, "lava onto water at " + side);
        }
        holds(helper, ichor, ichor(), 6_000, "after six sides");
        holds(helper, fluid, water(), 6_000, "after six sides");
        equal(helper, insert(ichor.fluid, ichor(), 20_000), 10_000, "ichor that still fits");
        equal(helper, insert(fluid.fluid, water(), 20_000), 10_000, "water that still fits");
        equal(helper, extract(fluid.fluid, lava(), 100), 0, "lava out of water");
        equal(helper, extract(fluid.fluid, water(), 20_000), 16_000, "water out");
        equal(helper, insert(fluid.fluid, lava(), 300), 300, "lava into the empty one");
        equal(helper, extract(ichor.fluid, ichor(), 1), 1, "ichor out");
        // Whoever still holds the tank of a broken block.
        ResourceHandler<FluidResource> old = fluid.fluid;
        helper.setBlock(new BlockPos(6, 0, 4), Blocks.AIR);
        helper.assertTrue(insert(old, lava(), 100) == 0 && extract(old, lava(), 100) == 0, "a broken tank still works");
        helper.succeed();
    }

    private static void tankRollback(GameTestHelper helper) {
        TankBlockEntity tank = tank(helper, AT, false);
        BlockPos beside = AT.east();
        helper.setBlock(beside.below(), Blocks.STONE);
        helper.setBlock(beside, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST));
        ComparatorBlockEntity comparator = helper.getBlockEntity(beside, ComparatorBlockEntity.class);
        insert(tank.fluid, water(), 1);
        helper.runAfterDelay(8, () -> {
            equal(helper, comparator.getOutputSignal(), 1, "comparator at 1 mB");
            insert(tank.fluid, water(), 7_999);
        });
        helper.runAfterDelay(16, () -> {
            equal(helper, comparator.getOutputSignal(), 8, "comparator half full");
            try (Transaction outer = Transaction.openRoot()) {
                equal(helper, tank.fluid.insert(water(), 5_000, outer), 5_000, "inserted");
                try (Transaction inner = Transaction.open(outer)) {
                    equal(helper, tank.fluid.extract(water(), 20_000, inner), 13_000, "extracted");
                    equal(helper, tank.fluid.insert(lava(), 1_000, inner), 1_000, "lava instead");
                }
                equal(helper, tank.fluid.amount(), 13_000, "after the inner one");
            }
            holds(helper, tank, water(), 8_000, "all rolled back");
        });
        helper.runAfterDelay(24, () -> {
            equal(helper, comparator.getOutputSignal(), 8, "comparator after a rollback");
            insert(tank.fluid, water(), 8_000);
        });
        helper.runAfterDelay(32, () -> {
            equal(helper, comparator.getOutputSignal(), 15, "comparator when full");
            helper.succeed();
        });
    }

    /** What the player has in the hand after a click, and what the tank then holds. */
    private static void hand(GameTestHelper helper, ServerPlayer player, TankBlockEntity tank, ItemStack with, Item after, FluidResource fluid, int amount) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, with.copy());
        InteractionResult result = click(helper, player, helper.relativePos(tank.getBlockPos()));
        String what = with + " on " + tank.getBlockState().getBlock();
        helper.assertTrue(result.consumesAction(), what + ": the click goes on, and would pour it out beside the tank");
        helper.assertTrue(player.getMainHandItem().is(after) && player.getMainHandItem().getCount() == 1, what + " left " + player.getMainHandItem());
        equal(helper, player.getInventory().getNonEquipmentItems().stream().mapToInt(ItemStack::getCount).sum(), 1, what + ": items afterwards");
        holds(helper, tank, fluid, amount, what);
    }

    private static void tankBuckets(GameTestHelper helper) {
        TankBlockEntity ichor = tank(helper, new BlockPos(3, 0, 4), true), fluid = tank(helper, new BlockPos(5, 0, 4), false);
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        ItemStack bucket = new ItemStack(Items.BUCKET), water = new ItemStack(Items.WATER_BUCKET), lava = new ItemStack(Items.LAVA_BUCKET), drink = new ItemStack(Ichor.BUCKET.get());
        hand(helper, player, ichor, water, Items.WATER_BUCKET, ichor(), 0);
        hand(helper, player, ichor, lava, Items.LAVA_BUCKET, ichor(), 0);
        hand(helper, player, ichor, bucket, Items.BUCKET, ichor(), 0);
        hand(helper, player, ichor, drink, Items.BUCKET, ichor(), 1_000);
        hand(helper, player, ichor, water, Items.WATER_BUCKET, ichor(), 1_000);
        hand(helper, player, ichor, bucket, Ichor.BUCKET.get(), ichor(), 0);
        hand(helper, player, fluid, drink, Ichor.BUCKET.get(), water(), 0);
        hand(helper, player, fluid, water, Items.BUCKET, water(), 1_000);
        hand(helper, player, fluid, lava, Items.LAVA_BUCKET, water(), 1_000);
        hand(helper, player, fluid, drink, Ichor.BUCKET.get(), water(), 1_000);
        hand(helper, player, fluid, bucket, Items.WATER_BUCKET, water(), 0);
        hand(helper, player, fluid, lava, Items.BUCKET, lava(), 1_000);
        insert(fluid.fluid, lava(), 14_500); // half a bucket of room
        hand(helper, player, fluid, lava, Items.LAVA_BUCKET, lava(), 15_500);
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 8, 5, 8)) helper.assertTrue(helper.getBlockState(pos).getFluidState().isEmpty(), "spilled at " + pos);
        Tests.remove(player);
        helper.succeed();
    }

    private static void tankBottles(GameTestHelper helper) {
        TankBlockEntity ichor = tank(helper, new BlockPos(3, 0, 4), true), fluid = tank(helper, new BlockPos(5, 0, 4), false);
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE), water = PotionContents.createItemStack(Items.POTION, Potions.WATER), swiftness = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
        hand(helper, player, ichor, water, Items.POTION, ichor(), 0);
        insert(ichor.fluid, ichor(), 1_000);
        hand(helper, player, ichor, bottle, Items.GLASS_BOTTLE, ichor(), 1_000);
        hand(helper, player, fluid, bottle, Items.GLASS_BOTTLE, water(), 0);
        hand(helper, player, fluid, water, Items.GLASS_BOTTLE, water(), 250);
        hand(helper, player, fluid, water, Items.GLASS_BOTTLE, water(), 500);
        hand(helper, player, fluid, bottle, Items.POTION, water(), 250);
        helper.assertTrue(player.getMainHandItem().get(DataComponents.POTION_CONTENTS).is(Potions.WATER), "a bottle of water: " + player.getMainHandItem());
        extract(fluid.fluid, water(), 100);
        hand(helper, player, fluid, bottle, Items.GLASS_BOTTLE, water(), 150);
        // From a stack only one, and other potions are drunk, not poured.
        extract(fluid.fluid, water(), 150);
        insert(fluid.fluid, water(), 16_000);
        hand(helper, player, fluid, water, Items.POTION, water(), 16_000);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 5));
        click(helper, player, new BlockPos(5, 0, 4));
        helper.assertTrue(player.getInventory().countItem(Items.GLASS_BOTTLE) == 4 && player.getInventory().countItem(Items.POTION) == 1 && fluid.fluid.amount() == 15_750, "one of five bottles");
        player.setItemInHand(InteractionHand.MAIN_HAND, swiftness.copy());
        click(helper, player, new BlockPos(5, 0, 4));
        helper.assertTrue(ItemStack.matches(player.getMainHandItem(), swiftness) && fluid.fluid.amount() == 15_750, "a potion is not water");
        Tests.remove(player);
        helper.succeed();
    }

    /** One line to both kinds of tank: each fluid only finds its own. */
    private static void tankPipes(GameTestHelper helper) {
        for (int z : new int[] {2, 6}) {
            boolean ichor = z == 6;
            FluidResource what = ichor ? ichor() : water();
            TankBlockEntity from = tank(helper, new BlockPos(2, 0, z), ichor), right = tank(helper, new BlockPos(4, 0, z), ichor), wrong = tank(helper, new BlockPos(3, 0, z + 1), !ichor);
            insert(from.fluid, what, 3_000);
            pipe(helper, new BlockPos(3, 0, z), Pipes.FLUID_PIPE.get(), Direction.WEST);
            helper.onEachTick(() -> equal(helper, from.fluid.amount() + right.fluid.amount(), 3_000, "mB of " + what));
            helper.runAfterDelay(150, () -> {
                holds(helper, right, what, 3_000, "at the end of the pipe");
                holds(helper, wrong, what, 0, "the other kind of tank");
            });
        }
        helper.runAfterDelay(151, helper::succeed);
    }

    private static void tankNodes(GameTestHelper helper) {
        for (int z : new int[] {1, 6}) {
            boolean ichor = z == 6;
            FluidResource what = ichor ? ichor() : water();
            BlockPos a = new BlockPos(1, 0, z), b = new BlockPos(4, 0, z), c = new BlockPos(7, 0, z);
            TankBlockEntity from = tank(helper, a, ichor), right = tank(helper, b, ichor), wrong = tank(helper, c, !ichor);
            insert(from.fluid, what, 9_000);
            nodes(helper, ichor ? Kind.ICHOR : Kind.FLUID, Map.of(a, Direction.UP), Map.of(b, Direction.UP, c, Direction.UP));
            helper.onEachTick(() -> equal(helper, from.fluid.amount() + right.fluid.amount(), 9_000, "mB of " + what));
            helper.runAfterDelay(100, () -> {
                holds(helper, right, what, 9_000, "at the other node");
                holds(helper, wrong, what, 0, "the other kind of tank");
            });
        }
        helper.runAfterDelay(101, helper::succeed);
    }

    private static TankBlockEntity placed(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return helper.getBlockEntity(pos, TankBlockEntity.class);
    }

    private static ItemStack mined(GameTestHelper helper, ServerPlayer player, BlockPos pos, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(pos)), "not mined");
        List<ItemEntity> drops = lying(helper, item);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1, "dropped " + drops);
        ItemStack stack = drops.getFirst().getItem().copy();
        drops.getFirst().discard();
        return stack;
    }

    private static void tankKeeps(GameTestHelper helper, String name, FluidResource fluid, int amount) {
        Item item = BuiltInRegistries.ITEM.getValue(dev.scultech.SculTech.id(name));
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        TankBlockEntity tank = placed(helper, player, new ItemStack(item), AT);
        ItemStack empty = mined(helper, player, AT, item);
        helper.assertTrue(ItemStack.matches(empty, new ItemStack(item)), "an empty one stacks with new ones: " + empty.getComponents());
        tank = placed(helper, player, empty, AT);
        insert(tank.fluid, fluid, amount);
        holds(helper, reload(helper, tank), fluid, amount, "saved and loaded");
        for (int round = 0; round < 2; round++) {
            ItemStack full = mined(helper, player, AT, item);
            helper.assertFalse(ItemStack.isSameItemSameComponents(full, new ItemStack(item)), "it forgot what it held");
            tank = placed(helper, player, full, AT);
            holds(helper, tank, fluid, amount, "placed again");
        }
        equal(helper, insert(tank.fluid, fluid, 20_000), 16_000 - amount, "what still fits");
        helper.assertTrue(insert(tank.fluid, fluid.equals(ichor()) ? water() : ichor(), 1) == 0, "it still refuses the other kind");
        Tests.remove(player);
        helper.succeed();
    }

    // ---- lists and old worlds ----

    /** Every file is there with the numbers of the design, and comes through the network unchanged. */
    /** An empty hand opens the screen of a machine and does nothing to a tank. It crashed the game once. */
    private static void emptyHand(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        for (var block : List.of(Machines.SYMBIOTE_GENERATOR, Machines.LASER_FOCUSER, Machines.ICHOR_GEODE, Machines.CORE_DRILL, Machines.ICHOR_TANK, Machines.FLUID_TANK)) {
            helper.setBlock(AT, Blocks.AIR);
            helper.setBlock(AT, block.get());
            player.closeContainer();
            click(helper, player, AT);
            boolean tank = block == Machines.ICHOR_TANK || block == Machines.FLUID_TANK;
            helper.assertTrue(tank == (player.containerMenu == player.inventoryMenu), "screen of " + block.getId());
        }
        Tests.remove(player);
        helper.succeed();
    }

    private static void lists(GameTestHelper helper) {
        var recipes = helper.getLevel().recipeAccess().recipeMap();
        Consumer<RegistryFriendlyByteBuf> empty = wire -> equal(helper, wire.readableBytes(), 0, "bytes left over");
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess(), net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);

        Map<Item, Crystal> crystals = new HashMap<>();
        for (var holder : recipes.byType(Machines.CRYSTAL_GROWING.get())) {
            CrystalRecipe.STREAM_CODEC.encode(wire, holder.value());
            CrystalRecipe read = CrystalRecipe.STREAM_CODEC.decode(wire);
            ItemStack made = read.result().create();
            equal(helper, made.getCount(), 1, "count of " + made);
            crystals.put(made.getItem(), new Crystal(made.getItem(), read.ichor(), read.ticks()));
        }
        empty.accept(wire);
        helper.assertTrue(crystals.size() == crystals().size() && crystals.values().containsAll(crystals()), "crystals: " + crystals.values());

        Map<Item, Integer> ores = new HashMap<>();
        for (var holder : recipes.byType(Machines.DRILLING.get())) {
            DrillingRecipe.STREAM_CODEC.encode(wire, holder.value());
            DrillingRecipe read = DrillingRecipe.STREAM_CODEC.decode(wire);
            ores.put(read.result().create().getItem(), read.weight());
        }
        empty.accept(wire);
        helper.assertTrue(ores.equals(ORES), "ores: " + ores);

        var focusing = recipes.byType(Machines.FOCUSING.get());
        equal(helper, focusing.size(), 3, "focusing recipes");
        for (var holder : focusing) {
            FocusingRecipe.STREAM_CODEC.encode(wire, holder.value());
            FocusingRecipe read = FocusingRecipe.STREAM_CODEC.decode(wire);
            int ticks = switch (BuiltInRegistries.ITEM.getKey(read.result().create().getItem()).getPath()) {
                case "nanobot_canister", "living_circuit" -> 750;
                case "star_core" -> 1_500;
                default -> -1;
            };
            helper.assertTrue(read.ticks() == ticks && read.energyPerTick() == 2_000, "focusing: " + read);
        }
        empty.accept(wire);
        for (Item item : new Item[] {Components.CINDERSTEEL_PLATE.get(), Components.FLUX_CORE.get(), Items.NETHER_STAR}) {
            helper.assertTrue(LaserFocuserBlockEntity.isFocusable(helper.getLevel(), new ItemStack(item)), item + " does not go in");
        }
        helper.assertFalse(LaserFocuserBlockEntity.isFocusable(helper.getLevel(), new ItemStack(Items.DIAMOND)), "diamonds go in");

        helper.succeed();
    }

    private static CompoundTag renamed(CompoundTag tag, String from, String to) {
        try {
            return TagParser.parseCompoundFully(tag.toString().replace(from, to));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /** As the old version saved it: a star core half done under the press. The dormant core in it loads as a star core. */
    private static void oldPress(GameTestHelper helper) {
        DiePressBlockEntity press = place(helper, AT, Machines.DIE_PRESS.get(), DiePressBlockEntity.class);
        press.items.set(0, item(Components.THRUSTER.get()), 1);
        press.energy.set(12_000);
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = renamed(press.saveWithFullMetadata(registries), "scultech:thruster", "scultech:dormant_star_core");
        saved.putInt("progress", 700);
        saved.putInt("total", 1_500);
        saved.putBoolean("working", true);
        saved.putString("recipe", "scultech:pressing/star_core");
        CompoundTag result = new CompoundTag();
        result.putString("id", "scultech:star_core");
        result.putInt("count", 1);
        saved.put("result", result);
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        for (boolean broken : new boolean[] {false, true}) {
            helper.setBlock(AT, Blocks.AIR);
            for (ItemEntity drop : lying(helper, Components.STAR_CORE.get())) drop.discard();
            helper.setBlock(AT, Machines.DIE_PRESS.get());
            press = (DiePressBlockEntity) BlockEntity.loadStatic(helper.absolutePos(AT), helper.getBlockState(AT), saved.copy(), registries);
            helper.getLevel().setBlockEntity(press);
            ticks(helper, press, 2_000);
            equal(helper, press.energy.getAmountAsInt(), 12_000, "FE: it does not work on it any more");

            equal(helper, inside(press, Components.STAR_CORE.get()), 1, "the old core inside");
            if (broken) {
                helper.getLevel().destroyBlock(helper.absolutePos(AT), true);
                equal(helper, lying(helper, Components.STAR_CORE.get()).size(), 1, "old cores dropped");
            } else {
                player.openMenu(press);
                player.containerMenu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
                equal(helper, player.getInventory().countItem(Components.STAR_CORE.get()), 1, "old cores taken out by hand");
                equal(helper, inside(press, Components.STAR_CORE.get()), 0, "old cores left inside");
                player.closeContainer();
            }
        }
        Tests.remove(player);
        helper.succeed();
    }

    private PhaseSixTests() {}
}
