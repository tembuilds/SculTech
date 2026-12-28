package dev.scultech.gametest;

import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.CradleBlock;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.cradle.CradleMenu;
import dev.scultech.cradle.Culture;
import dev.scultech.cradle.ProbeItem;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.Strain;
import dev.scultech.form.SymbioteData;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.research.Researcher;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class CradleTests {
    private static final BlockPos AT = new BlockPos(4, 0, 4);
    private static final Culture GROWN = new Culture(Culture.GROWN, 0xFF3B30, Set.of());

    static void add(Tests tests) {
        tests.test("cradle_growth_eats_exactly", 700, helper -> {
            CradleBlockEntity cradle = place(helper);
            cradle.fill(2_400);
            int[] filled = {2_400};
            helper.assertTrue(cradle.insert(new ItemStack(Cradle.SYMBIOTE_SPORE.get())), "takes a spore");
            helper.assertFalse(cradle.insert(new ItemStack(Cradle.SYMBIOTE_SPORE.get())), "only one");
            helper.onEachTick(() -> equal(helper, filled[0], cradle.ichor() + cradle.culture().growth() * 4 / 3, "ichor left + eaten"));
            helper.runAfterDelay(100, () -> helper.assertTrue(Math.abs(cradle.culture().growth() - 100 * CradleBlockEntity.GROWS) <= CradleBlockEntity.GROWS,
                    "5 per tick, but it is " + cradle.culture().growth()));
            helper.runAfterDelay(160, () -> equal(helper, 1, cradle.culture().stage(), "stage after a quarter"));
            helper.runAfterDelay(380, () -> { // out of food at 60%
                equal(helper, 0, cradle.ichor(), "all eaten");
                helper.assertFalse(cradle.culture().grown(), "2,400 mB are not enough");
                cradle.fill(1_600);
                filled[0] = 4_000;
            });
            helper.runAfterDelay(640, () -> {
                helper.assertTrue(cradle.culture().grown() && cradle.ichor() == 0, "grown for exactly 4,000 mB: " + cradle.culture().growth() + ", " + cradle.ichor());
                helper.succeed();
            });
        });
        tests.test("config_old_defaults_move_on", 20, helper -> {
            var price = dev.scultech.ModConfig.SYNCED.growthIchor;
            var version = dev.scultech.ModConfig.SYNCED.version;
            equal(helper, 4_000, price.get(), "a new file");
            int now = version.get();
            version.set(1);
            price.set(1_000);
            helper.assertTrue(dev.scultech.ModConfig.update(), "an old file changes");
            equal(helper, 4_000, price.get(), "the old default moves on");
            equal(helper, now, version.get(), "version");
            price.set(1_000);
            helper.assertFalse(dev.scultech.ModConfig.update(), "only once");
            equal(helper, 1_000, price.get(), "chosen later");
            version.set(1);
            price.set(2_500);
            dev.scultech.ModConfig.update();
            equal(helper, 2_500, price.get(), "chosen before");
            price.set(4_000);
            helper.succeed();
        });
        tests.test("cradle_growth_stops_when_grown", 60, helper -> {
            CradleBlockEntity cradle = place(helper);
            cradle.fill(1_000);
            insert(cradle, new Culture(Culture.GROWN - 150, Genome.DEFAULT_COLOUR, Set.of()));
            helper.runAfterDelay(50, () -> {
                helper.assertTrue(cradle.culture().grown(), "grown");
                equal(helper, 800, cradle.ichor(), "ichor");
                helper.assertFalse(cradle.offers(Strain.REAVER), "nothing awake, nothing to choose");
                helper.succeed();
            });
        });
        tests.test("cradle_absorb_accounting", 20, helper -> {
            CradleBlockEntity cradle = place(helper);
            ServerLevel level = helper.getLevel();
            Vec3 near = helper.absoluteVec(new Vec3(6.5, 0, 4.5));
            equal(helper, 0, Cradle.absorb(level, near, 200, Cradle.hungry(level, near)), "a zombie leaves nothing");
            equal(helper, 200, cradle.ichor(), "ichor of a zombie");
            equal(helper, 0, Cradle.hungry(level, near.add(0, 12, 0)).size(), "too far away");
            equal(helper, 0, cradle.fill(7_750), "fits");
            equal(helper, 150, Cradle.absorb(level, near, 200, Cradle.hungry(level, near)), "room for 50 mB");
            equal(helper, 8_000, cradle.ichor(), "full to the brim");
            equal(helper, 0, Cradle.hungry(level, near).size(), "a full one wants nothing");
            helper.succeed();
        });
        tests.test("cradle_pours_ten_points_per_five_ticks", 60, helper -> {
            CradleBlockEntity cradle = place(helper);
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            player.giveExperiencePoints(125);
            player.setShiftKeyDown(true);
            // A held use key repeats every 4 ticks.
            for (int tick = 0; tick < 21; tick += 4) helper.runAfterDelay(1 + tick, () -> use(helper, player));
            helper.runAfterDelay(4, () -> equal(helper, 200, cradle.ichor(), "after the first pour"));
            helper.runAfterDelay(50, () -> {
                int poured = cradle.ichor() / Cradle.MB_PER_XP;
                helper.assertTrue(poured >= 50 && poured <= 60, "5 or 6 pours in 21 ticks plus the last grip, not " + poured + " points");
                equal(helper, 125 - poured, CradleBlockEntity.pointsOf(player), "points left");
                Tests.remove(player);
                helper.succeed();
            });
        });
        tests.test("cradle_pours_the_last_points_too", 60, helper -> {
            CradleBlockEntity cradle = place(helper);
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            player.giveExperiencePoints(13);
            player.setShiftKeyDown(true);
            for (int tick = 0; tick < 21; tick += 4) helper.runAfterDelay(1 + tick, () -> use(helper, player));
            helper.runAfterDelay(50, () -> {
                equal(helper, 13 * 20, cradle.ichor(), "ichor");
                equal(helper, 0, CradleBlockEntity.pointsOf(player), "points left");
                Tests.remove(player);
                helper.succeed();
            });
        });
        tests.test("cradle_sample_wakes_only_while_it_is_in", 40, helper -> {
            CradleBlockEntity cradle = place(helper);
            cradle.fill(500);
            insert(cradle, new Culture(Culture.GROWN - 100, Genome.DEFAULT_COLOUR, Set.of()));
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            player.setItemInHand(InteractionHand.MAIN_HAND, Researcher.sample(Strain.STALKER).copyWithCount(2));
            use(helper, player);
            equal(helper, 1, player.getMainHandItem().getCount(), "one goes in");
            helper.assertTrue(cradle.awake(Strain.STALKER) && !cradle.awake(Strain.REAVER), "only its own strand");
            helper.assertFalse(cradle.offers(Strain.STALKER), "not grown yet");
            helper.assertFalse(cradle.insertSample(player.getMainHandItem()), "one place");
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(cradle.offers(Strain.STALKER), "grown and awake");
                player.openMenu(cradle);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.containerMenu.quickMoveStack(player, CradleMenu.SAMPLE);
                equal(helper, 1, player.getInventory().countItem(Researcher.DNA_SAMPLE.get()), "taken out again");
                helper.assertFalse(cradle.awake(Strain.STALKER) || cradle.offers(Strain.STALKER), "asleep again");
                helper.assertTrue(cradle.culture().grown(), "growth is kept");
                int slot = 0;
                while (!player.containerMenu.getSlot(slot).getItem().is(Researcher.DNA_SAMPLE) || slot < CradleMenu.OWN_SLOTS) slot++;
                player.containerMenu.quickMoveStack(player, slot);
                helper.assertTrue(cradle.offers(Strain.STALKER) && player.getInventory().countItem(Researcher.DNA_SAMPLE.get()) == 0, "and back in with a click");
                Tests.remove(player);
                helper.succeed();
            });
        });
        tests.test("cradle_click_puts_one_in_and_leaves_the_rest", 20, helper -> {
            CradleBlockEntity cradle = place(helper);
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            player.setItemInHand(InteractionHand.MAIN_HAND, Researcher.sample(Strain.STALKER).copyWithCount(5));
            player.openMenu(cradle);
            int hand = CradleMenu.OWN_SLOTS + 27 + player.getInventory().getSelectedSlot();
            player.containerMenu.clicked(hand, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertTrue(cradle.strand() == Strain.STALKER, "one is in");
            equal(helper, 4, player.getMainHandItem().getCount(), "the rest stays in the hand");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Cradle.SYMBIOTE_SPORE.get(), 3));
            player.containerMenu.clicked(hand, 0, ContainerInput.QUICK_MOVE, player);
            equal(helper, 2, player.getMainHandItem().getCount(), "spores too");
            Tests.remove(player);
            helper.succeed();
        });
        tests.test("cradle_takes_nothing_once_broken", 20, helper -> {
            CradleBlockEntity cradle = place(helper);
            helper.setBlock(AT, Blocks.AIR);
            ItemStack spore = new ItemStack(Cradle.SYMBIOTE_SPORE.get());
            helper.assertFalse(cradle.insert(spore), "it is gone");
            equal(helper, 1, spore.getCount(), "the spore is still there");
            helper.assertBlockPresent(Blocks.AIR, AT);
            helper.succeed();
        });
        tests.test("cradle_old_cultures_stay_awake", 20, helper -> {
            CompoundTag old = new CompoundTag(), tally = new CompoundTag();
            tally.putInt("reaver", 64);
            tally.putInt("stalker", 63);
            old.putInt("growth", Culture.GROWN);
            old.putBoolean("listening", true);
            old.put("tally", tally);
            Culture culture = Culture.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
            helper.assertTrue(culture.equals(new Culture(Culture.GROWN, Genome.DEFAULT_COLOUR, Set.of(Strain.REAVER))), "64 sounds were enough, 63 are nothing: " + culture);
            helper.assertTrue(culture.equals(Culture.CODEC.parse(NbtOps.INSTANCE, Culture.CODEC.encodeStart(NbtOps.INSTANCE, culture).getOrThrow()).getOrThrow()), "saved in the new way");
            CradleBlockEntity cradle = place(helper);
            insert(cradle, culture);
            cradle.insertSample(Researcher.sample(Strain.REAVER));
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            helper.assertTrue(cradle.offers(Strain.REAVER) && !cradle.offers(Strain.STALKER), "offers what was awake");
            helper.assertTrue(cradle.take(player, Strain.REAVER) && cradle.strand() == Strain.REAVER, "it did not need the sample, so the sample stays");
            Tests.remove(player);
            helper.succeed();
        });
        tests.test("cradle_bond_refused_when_suited_or_hosting", 20, helper -> {
            CradleBlockEntity cradle = place(helper);
            insert(cradle, GROWN);
            cradle.insertSample(Researcher.sample(Strain.REAVER));
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            FormState suited = FormState.NONE.withWorn(Optional.of(FormType.RIVET));
            FormState hosting = FormState.NONE.withHost(Host.SYMBIOTE, Optional.of(new Genome(Strain.STALKER, 1, 1)));
            for (FormState state : List.of(suited, hosting)) {
                ModAttachments.setForm(player, state);
                helper.assertFalse(cradle.bond(player, Strain.REAVER), "must refuse");
                helper.assertTrue(GROWN.equals(cradle.culture()) && cradle.strand() == Strain.REAVER, "culture and sample stay as they were");
                FormState after = ModAttachments.form(player);
                helper.assertTrue(after.host() == state.host() && after.genome().equals(state.genome()) && after.worn().equals(state.worn()),
                        "the player stays as they were");
            }
            Tests.remove(player);
            helper.succeed();
        });
        tests.test("cradle_bond_moves_it_into_the_player", 20, helper -> {
            CradleBlockEntity cradle = place(helper);
            insert(cradle, GROWN);
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            helper.assertFalse(cradle.bond(player, Strain.REAVER), "nothing without a sample");
            cradle.insertSample(Researcher.sample(Strain.REAVER));
            helper.assertFalse(cradle.bond(player, Strain.STALKER), "not awake, not possible");
            helper.assertTrue(cradle.bond(player, Strain.REAVER), "bonds");
            helper.assertTrue(cradle.empty(), "gone from the glass");
            helper.assertTrue(cradle.strand() == null, "the sample is used up");
            helper.assertTrue(ModAttachments.form(player).genome().equals(Optional.of(new Genome(Strain.REAVER, 1, 0xFF3B30))), "right strain and colour");
            equal(helper, 1_000, ModAttachments.vitals(player).ichor(), "ichor it starts with");
            helper.assertFalse(cradle.bond(player, Strain.REAVER), "only once");
            Tests.remove(player);
            helper.succeed();
        });
        tests.test("cradle_take_and_put_back", 20, helper -> {
            CradleBlockEntity cradle = place(helper);
            insert(cradle, GROWN);
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            cradle.insertSample(Researcher.sample(Strain.REAVER));
            helper.assertFalse(cradle.take(player, Strain.STALKER), "not awake");
            helper.assertTrue(cradle.take(player, Strain.REAVER) && cradle.empty() && cradle.strand() == null, "taken, and the sample is used up");
            helper.assertFalse(cradle.take(player, Strain.REAVER), "only once");
            ItemStack item = player.getInventory().getItem(0);
            SymbioteData data = new SymbioteData(new Genome(Strain.REAVER, 1, 0xFF3B30), 1_000);
            helper.assertTrue(item.is(Cradle.SYMBIOTE) && data.equals(item.get(ModComponents.SYMBIOTE)), "item carries the genome: " + item);
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            use(helper, player);
            helper.assertTrue(player.getMainHandItem().isEmpty() && data.equals(cradle.symbiote()), "back in the glass, unchanged");
            cradle.insertSample(Researcher.sample(Strain.STALKER));
            helper.assertFalse(cradle.offers(Strain.STALKER), "it has decided");
            helper.assertTrue(cradle.take(player, Strain.REAVER) && cradle.strand() == Strain.STALKER, "a finished symbiote uses up no sample");
            Tests.remove(player);
            helper.succeed();
        });
        tests.test("cradle_dye_sets_the_glow", 20, helper -> {
            CradleBlockEntity cradle = place(helper);
            insert(cradle, Culture.FRESH);
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                    net.minecraft.resources.Identifier.withDefaultNamespace("red_dye")), 3));
            use(helper, player);
            use(helper, player);
            equal(helper, 0xFF3B30, cradle.colour(), "colour");
            equal(helper, 2, player.getMainHandItem().getCount(), "the same colour twice costs only one");
            Tests.remove(player);
            helper.succeed();
        });
        tests.test("cradle_receives_after_severance", 20, helper -> {
            CradleBlockEntity cradle = place(helper);
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            SymbioteData back = new SymbioteData(new Genome(Strain.STALKER, 1, 0x123456), 1_700);
            helper.assertTrue(cradle.canReceive(player) && cradle.receive(back), "takes it, without a drop of ichor");
            equal(helper, 0, cradle.ichor(), "costs nothing");
            helper.assertTrue(back.equals(cradle.symbiote()), "unchanged");
            cradle.fill(5_000);
            helper.assertFalse(cradle.canReceive(player) || cradle.receive(back), "occupied");
            Tests.remove(player);
            helper.succeed();
        });
        tests.test("cradle_broken_glass_loses_nothing", 40, helper -> {
            CradleBlockEntity cradle = place(helper);
            insert(cradle, GROWN);
            cradle.insertSample(Researcher.sample(Strain.STALKER));
            cradle.fill(100);
            helper.getLevel().destroyBlock(helper.absolutePos(AT.above()), true);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(helper.getBlockState(AT).isAir() && helper.getBlockState(AT.above()).isAir(), "both halves are gone");
                List<ItemStack> spores = drops(helper, Cradle.SYMBIOTE_SPORE.get());
                equal(helper, 1, spores.size(), "spores dropped");
                helper.assertTrue(GROWN.equals(spores.getFirst().get(Cradle.CULTURE)), "remembers growth and colour");
                List<ItemStack> samples = drops(helper, Researcher.DNA_SAMPLE.get());
                helper.assertTrue(samples.size() == 1 && samples.getFirst().get(Researcher.STRAND) == Strain.STALKER, "the sample drops too: " + samples);
                helper.assertFalse(helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, box(helper)).isEmpty(), "ichor becomes experience again");
                CradleBlockEntity next = place(helper);
                helper.assertTrue(next.insert(spores.getFirst()) && GROWN.equals(next.culture()), "goes on in another cradle");
                helper.succeed();
            });
        });
        tests.test("cradle_broken_basin_drops_the_symbiote", 40, helper -> {
            CradleBlockEntity cradle = place(helper);
            SymbioteData data = new SymbioteData(new Genome(Strain.STALKER, 1, 7), 900);
            ItemStack item = new ItemStack(Cradle.SYMBIOTE.get());
            item.set(ModComponents.SYMBIOTE, data);
            helper.assertTrue(cradle.insert(item) && item.isEmpty(), "put in");
            helper.getLevel().destroyBlock(helper.absolutePos(AT), false);
            helper.runAfterDelay(5, () -> {
                List<ItemStack> dropped = drops(helper, Cradle.SYMBIOTE.get());
                helper.assertTrue(dropped.size() == 1 && data.equals(dropped.getFirst().get(ModComponents.SYMBIOTE)), "one, unchanged: " + dropped);
                helper.succeed();
            });
        });
        tests.test("cradle_saves_and_loads", 20, helper -> {
            CradleBlockEntity cradle = place(helper);
            insert(cradle, GROWN);
            cradle.fill(4_321);
            cradle.insertSample(Researcher.sample(Strain.STALKER));
            var registries = helper.getLevel().registryAccess();
            BlockEntity copy = BlockEntity.loadStatic(cradle.getBlockPos(), cradle.getBlockState(), cradle.saveWithFullMetadata(registries), registries);
            helper.assertTrue(copy instanceof CradleBlockEntity loaded && loaded.ichor() == 4_321 && GROWN.equals(loaded.culture()) && loaded.strand() == Strain.STALKER, "same after loading");
            helper.succeed();
        });
        tests.test("cradle_probe_spore_only_while_shrieking_and_once", 40, helper -> {
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Cradle.BIOPSY_PROBE.get()));
            BlockPos pos = helper.absolutePos(AT);
            BlockState wild = Blocks.SCULK_SHRIEKER.defaultBlockState().setValue(SculkShriekerBlock.CAN_SUMMON, true);
            helper.setBlock(AT, wild);
            result(helper, ProbeItem.Result.NOT_NOW, probe(player, pos, false));
            helper.assertBlockState(AT, wild);
            helper.setBlock(AT, wild.setValue(SculkShriekerBlock.SHRIEKING, true));
            result(helper, ProbeItem.Result.SPORE, probe(player, pos, false));
            helper.assertFalse(helper.getBlockState(AT).getValue(SculkShriekerBlock.CAN_SUMMON), "never summons again");
            result(helper, ProbeItem.Result.NOT_WILD, probe(player, pos, false));
            equal(helper, 1, player.getInventory().countItem(Cradle.SYMBIOTE_SPORE.get()), "spores");
            helper.assertTrue(player.getMainHandItem().is(Cradle.BIOPSY_PROBE.get()) && !player.getMainHandItem().isDamageableItem(), "it never wears down");
            Tests.remove(player);
            helper.succeed();
        });
        tests.test("cradle_probe_lifts_sculk_whole", 40, helper -> {
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Cradle.BIOPSY_PROBE.get()));
            var blocks = List.of(Blocks.SCULK, Blocks.SCULK_SENSOR, Blocks.SCULK_SHRIEKER, Blocks.SCULK_CATALYST);
            for (var block : blocks) {
                helper.setBlock(AT, block);
                result(helper, ProbeItem.Result.LIFTED, probe(player, helper.absolutePos(AT), false));
                helper.assertTrue(helper.getBlockState(AT).isAir(), "lifted " + block);
            }
            helper.setBlock(AT, Blocks.STONE);
            result(helper, ProbeItem.Result.NOTHING, probe(player, helper.absolutePos(AT), false));
            helper.runAfterDelay(3, () -> {
                for (var block : blocks) equal(helper, 1, drops(helper, block.asItem()).size(), "dropped " + block);
                helper.assertTrue(player.getMainHandItem().is(Cradle.BIOPSY_PROBE.get()) && !player.getMainHandItem().isDamageableItem(), "it never wears down");
                Tests.remove(player);
                helper.succeed();
            });
        });
    }

    private static CradleBlockEntity place(GameTestHelper helper) {
        BlockState state = Cradle.INCUBATION_CRADLE.get().defaultBlockState();
        ServerLevel level = helper.getLevel();
        level.setBlock(helper.absolutePos(AT), state, 2 | 16);
        level.setBlock(helper.absolutePos(AT.above()), state.setValue(CradleBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        return helper.getBlockEntity(AT, CradleBlockEntity.class);
    }

    private static void insert(CradleBlockEntity cradle, Culture culture) {
        ItemStack spore = new ItemStack(Cradle.SYMBIOTE_SPORE.get());
        spore.set(Cradle.CULTURE, culture);
        cradle.insert(spore);
    }

    private static void use(GameTestHelper helper, ServerPlayer player) {
        BlockPos pos = helper.absolutePos(AT.above()); // through the glass
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.NORTH, pos, false));
    }

    private static ProbeItem.Result probe(ServerPlayer player, BlockPos pos, boolean anyway) {
        return ProbeItem.probe(player, pos, InteractionHand.MAIN_HAND, anyway);
    }

    private static AABB box(GameTestHelper helper) {
        return new AABB(helper.absolutePos(AT)).inflate(4);
    }

    private static List<ItemStack> drops(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, box(helper), entity -> entity.getItem().is(item)).stream().map(ItemEntity::getItem).toList();
    }

    private static void equal(GameTestHelper helper, int expected, int actual, String what) {
        helper.assertTrue(expected == actual, what + ": expected " + expected + ", got " + actual);
    }

    private static void result(GameTestHelper helper, ProbeItem.Result expected, ProbeItem.Result actual) {
        helper.assertTrue(expected == actual, "probe: expected " + expected + ", got " + actual);
    }

    private CradleTests() {}
}
