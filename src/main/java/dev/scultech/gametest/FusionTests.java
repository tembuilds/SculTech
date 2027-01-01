package dev.scultech.gametest;

import dev.scultech.ModConfig;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.Implanting;
import dev.scultech.form.Implanting.Answer;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.Strain;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SymbioteData;
import dev.scultech.fusion.Balance;
import dev.scultech.fusion.Balance.Band;
import dev.scultech.fusion.Chamber;
import dev.scultech.fusion.ChamberShape;
import dev.scultech.fusion.ChamberShape.Cell;
import dev.scultech.fusion.ChamberShape.Look;
import dev.scultech.fusion.HeartBlock;
import dev.scultech.fusion.HeartBlockEntity;
import dev.scultech.fusion.HeartBlockEntity.Ingredient;
import dev.scultech.fusion.HeartMenu;
import dev.scultech.fusion.PartBlock;
import dev.scultech.gantry.Gantry;
import dev.scultech.logistics.Ichor;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.silt.Silt;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The fusion chamber: its shape, its game of the two valves, and that nothing in it is ever lost or there twice. */
final class FusionTests {
    private static final BlockPos HEART = new BlockPos(4, 0, 4);

    static void add(Tests tests) {
        tests.test("fusion_shape", 20, FusionTests::shape);
        tests.test("fusion_balance", 20, FusionTests::balance);
        tests.test("fusion_makes", 20, FusionTests::makes);
        tests.test("fusion_fails", 20, FusionTests::fails);
        tests.test("fusion_pauses", 20, FusionTests::pauses);
        tests.test("fusion_heart_broken", 20, FusionTests::broken);
        tests.test("fusion_in_and_out", 20, FusionTests::inAndOut);
        tests.test("fusion_stopped", 20, FusionTests::stopped);
        tests.test("fusion_refusals", 20, FusionTests::refusals);
        tests.test("fusion_menu", 20, FusionTests::menu);
        tests.test("fusion_pipes", 20, FusionTests::pipes);
    }

    /** A chamber, and a player before it. */
    private static final class Hall {
        final GameTestHelper helper;
        final ServerLevel level;
        final ServerPlayer player;
        final BlockPos at;
        HeartBlockEntity heart;

        Hall(GameTestHelper helper) {
            this(helper, Direction.NORTH);
        }

        Hall(GameTestHelper helper, Direction facing) {
            this.helper = helper;
            level = helper.getLevel();
            at = helper.absolutePos(HEART);
            level.setBlock(at, Chamber.HEART.get().defaultBlockState().setValue(HeartBlock.FACING, facing), 2 | 16);
            for (Cell cell : ChamberShape.CELLS) put(cell, facing);
            heart = (HeartBlockEntity) level.getBlockEntity(at);
            heart.look(level);
            player = Tests.player(helper, new BlockPos(4, 0, 1));
        }

        void put(Cell cell, Direction facing) {
            level.setBlock(cell.at(at, facing), cell.part().block().defaultBlockState(), 2 | 16);
        }

        void stock() {
            for (Ingredient each : Ingredient.values()) heart.items.set(each.ordinal(), ItemResource.of(each == Ingredient.IMPLANT ? SiltTests.rich() : each.example()), each.count);
            heart.energy.set(HeartBlockEntity.CAPACITY);
            fill(ModConfig.SYNCED.fusionIchor.get());
        }

        void fill(int mb) {
            try (Transaction transaction = Transaction.openRoot()) {
                heart.ichor.insert(Ichor.resource(), mb, transaction);
                transaction.commit();
            }
        }

        void open() {
            player.openMenu(heart);
            check(player.containerMenu instanceof HeartMenu, "the screen opens");
        }

        boolean press(int button) {
            return player.containerMenu.clickMenuButton(player, button);
        }

        void valves(int tech, int sculk) {
            press(HeartMenu.VALVES + tech);
            press(HeartMenu.VALVES + Balance.OPEN + 1 + sculk);
        }

        @SuppressWarnings("unchecked")
        void tick(int ticks) {
            var ticker = (BlockEntityTicker<HeartBlockEntity>) level.getBlockState(at).getTicker(level, Chamber.HEART_ENTITY.get());
            for (int i = 0; i < ticks; i++) ticker.tick(level, at, level.getBlockState(at), heart);
        }

        /** As somebody who watches the needles and is always right. Returns the ticks it took. */
        int work(double until) {
            HeartMenu menu = (HeartMenu) player.containerMenu;
            for (int i = 1; i < 4000; i++) {
                float tech = pressure(menu, false), sculk = pressure(menu, true), flow = Math.min(tech, sculk);
                valves(Math.round(100 * flow / tech), Math.round(100 * flow / sculk));
                tick(1);
                if (!heart.fuses() || heart.progress() >= until) return i;
            }
            throw helper.assertionException("still fusing, " + heart.progress());
        }

        private float pressure(HeartMenu menu, boolean sculk) {
            menu.broadcastChanges();
            return Math.max(0.05F, menu.pressure(sculk));
        }

        /** As in {@link SiltTests.Ward}. */
        void pass(int ticks) {
            for (int i = 0; i < ticks; i++) {
                form().scene().ifPresent(s -> ModAttachments.setForm(player, form().withScene(Optional.of(new Scene(s.type(), s.start() - 1, s.from(), s.rate(), s.anchor(), s.yaw(), s.machine(), s.seed())))));
                player.doTick();
            }
        }

        FormState form() {
            return ModAttachments.form(player);
        }

        List<ItemEntity> dropped() {
            return level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(7), Entity::isAlive);
        }

        int count(Item item) {
            int sum = player.getInventory().countItem(item) + (player.containerMenu.getCarried().is(item) ? player.containerMenu.getCarried().getCount() : 0);
            for (ItemEntity entity : dropped()) sum += entity.getItem().is(item) ? entity.getItem().getCount() : 0;
            if (!heart.isRemoved()) for (ItemStack stack : heart.items.copyToList()) sum += stack.is(item) ? stack.getCount() : 0;
            return sum + (ModAttachments.implant(player).item().is(item) ? 1 : 0);
        }

        /** All that goes in is there, and no suit has come of it. */
        void all(String when) {
            for (Ingredient each : Ingredient.values()) equal(count(each.item()), each.strain() == null ? each.count : 3, when + ", " + each);
            equal(count(Silt.SCULTECH.get()), 0, when + ", suits");
        }

        void one(String when) {
            equal(count(Silt.SCULTECH.get()), 1, when + ", suits");
            check(ModAttachments.implant(player).item().isEmpty() == (form().host() == Host.EMPTY), when + ": form and implant say different things");
        }

        void check(boolean condition, String message) {
            helper.assertTrue(condition, message);
        }

        void equal(long is, long expected, String what) {
            helper.assertTrue(is == expected, what + ": expected " + expected + " but was " + is);
        }

        void done() {
            for (ItemEntity item : dropped()) item.discard();
            player.getInventory().clearContent();
            Tests.remove(player);
            helper.succeed();
        }
    }

    /** A finished suit, with all that can be lost on the way. */
    private static ItemStack rich() {
        ItemStack suit = new ItemStack(Silt.SCULTECH.get());
        suit.set(ModComponents.SUIT, SuitData.whole(FormType.SCULTECH).withModules(List.of(SuitModule.RESERVE_CELL, SuitModule.LONG_ARM)).withEnergy(5_123_456));
        return suit;
    }

    private static void shape(GameTestHelper helper) {
        helper.assertValueEqual(ChamberShape.CELLS.size(), 25, "blocks around the heart");
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 8, 5, 8)) helper.setBlock(pos, Blocks.AIR);
            Hall h = new Hall(helper, facing);
            h.check(h.heart.whole(), "whole, looking " + facing);
            h.check(h.level.getBlockState(h.at).getValue(HeartBlock.LIT), "the heart is lit");
            for (Cell cell : ChamberShape.CELLS) {
                Look look = h.level.getBlockState(cell.at(h.at, facing)).getValue(PartBlock.LOOK);
                h.check(look == (cell.x() < 0 ? Look.TECH : cell.x() > 0 ? Look.SCULK : Look.SEAM), cell + " looks " + look);
            }
            Cell flux = ChamberShape.CELLS.stream().filter(cell -> cell.part() == ChamberShape.Part.FLUX).findFirst().orElseThrow();
            h.check(flux.at(h.at, facing).equals(h.at.above(2).relative(facing.getClockWise(), 2)), "FE goes in on the right of whoever stands in it");
            h.check(h.level.getCapability(Capabilities.Energy.BLOCK, flux.at(h.at, facing), null) == h.heart.energy, "the injector leads to the heart");
            Cell top = ChamberShape.CELLS.getLast();
            h.level.setBlock(top.at(h.at, facing), Blocks.STONE.defaultBlockState(), 2);
            h.heart.look(h.level);
            h.check(!h.heart.whole() && ChamberShape.missing(h.level, h.at, facing).equals(List.of(top)), "the last one is missing");
            h.check(h.level.getBlockState(flux.at(h.at, facing)).getValue(PartBlock.LOOK) == Look.LOOSE, "all are loose again");
            h.check(h.level.getCapability(Capabilities.Energy.BLOCK, flux.at(h.at, facing), null) == null, "and lead nowhere");
            Tests.remove(h.player);
        }
        helper.succeed();
    }

    /** Whoever follows the needles is done in time, whoever does nothing is not. */
    private static void balance(GameTestHelper helper) {
        int slowest = 0, lazy = 0, seeds = 200;
        for (int seed = 0; seed < seeds; seed++) {
            // Somebody who looks twice a second and moves the stronger valve to where the needles met half a second ago.
            double progress = 0, stability = 1;
            int tech = 0, sculk = 0, time = 0;
            while (progress < 1 && stability > 0) {
                if (++time > 20 * 200) break;
                float a = Balance.pressure(seed, false, time), b = Balance.pressure(seed, true, time);
                if (time % 10 == 0) {
                    float flow = Math.min(a, b);
                    tech = Math.round(100 * flow / a);
                    sculk = Math.round(100 * flow / b);
                }
                progress += Balance.progress(Balance.flow(tech, a), Balance.flow(sculk, b));
                stability = Math.min(1, stability + Balance.stability(Balance.band(Balance.flow(tech, a), Balance.flow(sculk, b))));
            }
            helper.assertTrue(progress >= 1, "seed " + seed + " fails at " + progress + " after " + time);
            slowest = Math.max(slowest, time);
            // And somebody who opens both and leaves.
            progress = 0;
            stability = 1;
            for (time = 0; time < 20 * 150 && progress < 1 && stability > 0; time++) {
                float a = Balance.pressure(seed, false, time), b = Balance.pressure(seed, true, time);
                progress += Balance.progress(a, b);
                stability = Math.min(1, stability + Balance.stability(Balance.band(a, b)));
            }
            if (progress >= 1 && time < 20 * 70) lazy++;
        }
        helper.assertTrue(slowest >= 1200 && slowest < 1800, "the slowest good one took " + slowest / 20F + " s");
        helper.assertTrue(lazy < seeds / 5, lazy + " of " + seeds + " need nobody at the valves");
        helper.assertTrue(Balance.band(0.1F, 0.1F) == Band.CLOSE && Balance.progress(0.1F, 0.1F) < Balance.progress(0.6F, 0.6F) / 4, "low valves are safe but slow");
        helper.succeed();
    }

    private static void makes(GameTestHelper helper) {
        Hall h = new Hall(helper);
        h.stock();
        h.open();
        h.check(h.heart.ready() && h.press(HeartMenu.FUSE), "it starts");
        int ticks = h.work(1);
        h.check(ticks >= 1190 && ticks < 1500, "took " + ticks);
        h.all("before the finale");
        h.equal(h.heart.energy.getAmountAsInt(), HeartBlockEntity.CAPACITY, "no FE before the end");
        h.player.closeContainer(); // from here on nobody has to watch
        h.tick(HeartBlockEntity.FINALE - 1);
        h.all("in the finale");
        h.tick(1);
        h.one("made");
        for (Ingredient each : Ingredient.values()) h.equal(h.count(each.item()), 0, "used up, " + each);
        h.equal(h.heart.energy.getAmountAsInt(), HeartBlockEntity.CAPACITY - 30_000_000, "FE");
        h.equal(h.heart.ichor.amount(), 0, "ichor");
        SuitData suit = Gantry.data(h.heart.items.getResource(HeartBlockEntity.SUIT).toStack());
        h.check(suit.kind() == FormType.SCULTECH && suit.finished() && suit.modules().isEmpty(), "a whole suit: " + suit);
        h.equal(suit.energy(), 5_123_456, "the FE of the SILT is in it");
        for (SuitModule module : List.of(SuitModule.RESERVE_CELL, SuitModule.LONG_ARM)) h.equal(h.count(Gantry.MODULES.get(module).get()), 1, "dropped " + module);
        h.check(!h.heart.fuses() && !h.heart.ready(), "done");
        h.equal(h.heart.price(), 0, "the first time is free");
        h.done();
    }

    private static void fails(GameTestHelper helper) {
        Hall h = new Hall(helper);
        h.stock();
        h.open();
        h.press(HeartMenu.FUSE);
        h.work(0.5);
        h.valves(100, 0);
        double before = 0;
        for (int i = 0; i < 400 && h.heart.fuses(); i++) {
            before = h.heart.progress();
            h.tick(1);
        }
        h.check(!h.heart.fuses(), "it holds without one side");
        h.all("failed");
        double lost = HeartBlockEntity.CAPACITY - h.heart.energy.getAmountAsInt();
        h.check(Math.abs(lost / 30_000_000 - before / 2) < 0.002, "half of what went through is gone: " + lost + " after " + before);
        h.check(Math.abs((16_000 - h.heart.ichor.amount()) / 16_000.0 - before / 2) < 0.002, "ichor left: " + h.heart.ichor.amount());
        h.equal((long) (h.heart.progress() * 1000), 0, "progress");
        h.done();
    }

    private static void pauses(GameTestHelper helper) {
        Hall h = new Hall(helper);
        h.stock();
        h.open();
        h.press(HeartMenu.FUSE);
        h.work(0.3);
        double at = h.heart.progress(), stability = h.heart.stability();
        h.player.closeContainer();
        h.tick(300);
        h.check(h.heart.progress() == at && h.heart.stability() == stability && h.heart.fuses(), "goes on without anybody");
        h.equal(h.heart.energy.getAmountAsInt(), HeartBlockEntity.CAPACITY, "FE while it pauses");
        h.open();
        Cell cell = ChamberShape.CELLS.getFirst();
        h.level.removeBlock(cell.at(h.at, Direction.NORTH), false);
        h.tick(50);
        h.check(h.heart.progress() == at && h.heart.fuses(), "goes on with a hole in it");
        h.put(cell, Direction.NORTH);
        // Saved and loaded in the middle of it.
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.level.registryAccess());
        h.heart.saveWithFullMetadata(output);
        h.heart.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, h.level.registryAccess(), output.buildResult()));
        h.check(h.heart.fuses() && h.heart.progress() == at, "forgotten: " + h.heart.progress());
        h.all("loaded");
        h.work(1);
        h.tick(20);
        h.level.removeBlock(cell.at(h.at, Direction.NORTH), false);
        h.tick(200);
        h.all("broken in the finale");
        h.put(cell, Direction.NORTH);
        h.tick(HeartBlockEntity.FINALE + 1);
        h.one("made after all");
        h.done();
    }

    private static void broken(GameTestHelper helper) {
        Hall h = new Hall(helper);
        h.stock();
        h.open();
        h.press(HeartMenu.FUSE);
        h.work(0.5);
        h.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE));
        h.check(h.player.gameMode.destroyBlock(h.at), "mined");
        h.all("broken");
        ItemStack heart = h.dropped().stream().map(ItemEntity::getItem).filter(stack -> stack.is(Chamber.HEART_ITEM.get())).findFirst().orElse(ItemStack.EMPTY);
        int left = heart.getOrDefault(Silt.STORED.get(), 0);
        h.check(left > 16_500_000 && left <= 17_000_000, "FE in the heart that was not used yet: " + left);
        for (Cell cell : ChamberShape.CELLS) h.check(h.level.getBlockState(cell.at(h.at, Direction.NORTH)).getValue(PartBlock.LOOK) == Look.LOOSE, cell + " is no casing again");
        h.done();
    }

    private static void inAndOut(GameTestHelper helper) {
        Hall h = new Hall(helper);
        h.heart.items.set(HeartBlockEntity.SUIT, ItemResource.of(rich()), 1);
        h.heart.energy.set(600_000);
        h.player.snapTo(h.heart.anchor());
        h.tick(1);
        h.check(h.form().scene().filter(scene -> scene.type() == SceneType.SCULTECH_JOIN).isPresent(), "it closes around whoever walks in: " + Implanting.answer(h.player, h.heart));
        h.pass(SceneType.SCULTECH_JOIN.length + 2);
        h.check(h.form().host() == Host.FUSED, "inside: " + h.form());
        h.one("in");
        h.equal(h.heart.energy.getAmountAsInt(), 100_000 - ModConfig.SYNCED.fusionCharge.get(), "FE left after one that was worn before, charged for a tick");
        h.tick(40);
        h.check(h.form().scene().isEmpty(), "and it does not start again by itself");
        h.check(Implanting.lieDown(h.player, h.at, h.heart), "out: " + Implanting.answer(h.player, h.heart));
        h.pass(SceneType.SCULTECH_PART.length + 2);
        h.check(h.form().host() == Host.EMPTY, "out of them: " + h.form());
        h.one("out");
        SuitData suit = Gantry.data(h.heart.items.getResource(HeartBlockEntity.SUIT).toStack());
        h.check(suit.modules().equals(List.of(SuitModule.RESERVE_CELL, SuitModule.LONG_ARM)) && suit.energy() >= 5_123_456, "with all it had: " + suit);
        h.tick(40);
        h.check(h.form().scene().isEmpty(), "it lets them go");
        h.check(Implanting.answer(h.player, h.heart) == Answer.NO_POWER, "100,000 FE are not enough");
        h.done();
    }

    private static void stopped(GameTestHelper helper) {
        Hall h = new Hall(helper);
        h.heart.items.set(HeartBlockEntity.SUIT, ItemResource.of(rich()), 1);
        h.heart.energy.set(HeartBlockEntity.CAPACITY);
        for (int at : new int[] {5, SceneType.SCULTECH_JOIN.length - 2}) {
            h.check(Implanting.lieDown(h.player, h.at, h.heart), "in");
            h.pass(at);
            Forms.interrupt(h.player);
            h.pass(2);
            h.one("stopped at " + at);
            h.check(h.form().host() == Host.EMPTY && h.heart.holdsImplant(), "it stays in the chamber");
            h.equal(h.heart.energy.getAmountAsInt(), HeartBlockEntity.CAPACITY, "FE");
        }
        h.check(Implanting.lieDown(h.player, h.at, h.heart), "in");
        h.pass(20);
        h.level.removeBlock(ChamberShape.CELLS.getFirst().at(h.at, Direction.NORTH), false);
        h.heart.look(h.level);
        h.pass(3);
        h.one("a casing broken");
        h.check(h.form().scene().isEmpty() && h.form().host() == Host.EMPTY, "they are free");
        h.level.removeBlock(h.at, false);
        h.one("the heart broken");
        h.done();
    }

    private static void refusals(GameTestHelper helper) {
        Hall h = new Hall(helper);
        ItemStack young = new ItemStack(dev.scultech.cradle.Cradle.SYMBIOTE.get());
        young.set(ModComponents.SYMBIOTE, new SymbioteData(new Genome(Strain.HOWLER, 1, Genome.DEFAULT_COLOUR), 1000));
        h.check(!Ingredient.HOWLER.takes(young), "a young one");
        h.check(Ingredient.HOWLER.takes(Ingredient.HOWLER.example()) && !Ingredient.BROOD.takes(Ingredient.HOWLER.example()), "each to its own slot");
        h.check(Implanting.answer(h.player, h.heart) == Answer.MISSING, "nothing in it: " + Implanting.answer(h.player, h.heart));
        h.stock();
        for (Ingredient each : Ingredient.values()) {
            ItemResource was = h.heart.items.getResource(each.ordinal());
            h.heart.items.set(each.ordinal(), was, each.count - 1);
            h.check(!h.heart.ready() && !h.heart.start(), "starts without enough " + each);
            h.heart.items.set(each.ordinal(), was, each.count);
        }
        h.heart.energy.set(29_999_999);
        h.check(!h.heart.start(), "starts without the FE");
        h.heart.energy.set(30_000_000);
        h.check(h.heart.ready(), "has all now");
        h.heart.items.set(HeartBlockEntity.SUIT, ItemResource.of(rich()), 1);
        h.check(!h.heart.start(), "starts over a finished suit");
        ModAttachments.setForm(h.player, FormState.NONE.withHost(Host.SYMBIOTE, Optional.of(new Genome(Strain.REAVER, 1, Genome.DEFAULT_COLOUR))));
        h.check(Implanting.answer(h.player, h.heart) == Answer.HOSTING, "with a symbiote");
        ModAttachments.setForm(h.player, FormState.NONE);
        h.check(Implanting.settle(h.player, new ItemStack(Silt.IMPLANT.get())), "a SILT goes in");
        h.check(Implanting.answer(h.player, h.heart) == Answer.SILT, "with a SILT: " + Implanting.answer(h.player, h.heart));
        h.check(!Implanting.lieDown(h.player, h.at, h.heart), "both at once");
        ModAttachments.setForm(h.player, FormState.NONE.withWorn(Optional.of(FormType.RIVET)));
        h.check(Implanting.answer(h.player, h.heart) == Answer.SUITED || Implanting.answer(h.player, h.heart) == Answer.SILT, "in a Rivet");
        h.done();
    }

    private static void menu(GameTestHelper helper) {
        Hall h = new Hall(helper);
        h.heart.energy.set(HeartBlockEntity.CAPACITY);
        h.fill(16_000);
        for (Ingredient each : Ingredient.values()) h.player.getInventory().add(each.example());
        h.open();
        HeartMenu menu = (HeartMenu) h.player.containerMenu;
        for (int slot = HeartBlockEntity.SLOTS; slot < menu.slots.size(); slot++) menu.clicked(slot, 0, ContainerInput.QUICK_MOVE, h.player);
        for (Ingredient each : Ingredient.values()) h.equal(h.heart.items.getAmountAsInt(each.ordinal()), each.count, "shift-clicked in, " + each);
        h.check(h.press(HeartMenu.FUSE), "starts");
        menu.clicked(Ingredient.PLATE.ordinal(), 0, ContainerInput.QUICK_MOVE, h.player);
        menu.clicked(Ingredient.CORE.ordinal(), 0, ContainerInput.PICKUP, h.player);
        h.equal(h.heart.items.getAmountAsInt(Ingredient.PLATE.ordinal()), 8, "plates stay while it fuses");
        h.check(menu.getCarried().isEmpty(), "the core stays");
        for (int wrong : new int[] {HeartMenu.VALVES - 1, HeartMenu.VALVES + 202, 100_000, -5}) menu.clickMenuButton(h.player, wrong);
        h.valves(70, 40);
        menu.broadcastChanges();
        h.check(menu.valve(false) == 70 && menu.valve(true) == 40, "valves at " + menu.valve(false) + " and " + menu.valve(true));
        h.check(!h.press(HeartMenu.FUSE), "twice");
        h.all("in the menu");
        h.player.closeContainer();
        h.done();
    }

    private static void pipes(GameTestHelper helper) {
        Hall h = new Hall(helper);
        Cell in = ChamberShape.CELLS.stream().filter(cell -> cell.part() == ChamberShape.Part.ICHOR).findFirst().orElseThrow(), flux = ChamberShape.CELLS.stream().filter(cell -> cell.part() == ChamberShape.Part.FLUX).findFirst().orElseThrow();
        var fluid = h.level.getCapability(Capabilities.Fluid.BLOCK, in.at(h.at, Direction.NORTH), Direction.WEST);
        var energy = h.level.getCapability(Capabilities.Energy.BLOCK, flux.at(h.at, Direction.NORTH), Direction.EAST);
        var items = h.level.getCapability(Capabilities.Item.BLOCK, h.at, Direction.DOWN);
        h.check(fluid != null && energy != null && items != null, "all three ways in");
        try (Transaction transaction = Transaction.openRoot()) {
            h.equal(fluid.insert(Ichor.resource(), 20_000, transaction), 16_000, "mB in");
            h.equal(fluid.insert(FluidResource.of(net.minecraft.world.level.material.Fluids.WATER), 1_000, transaction), 0, "water in");
            h.equal(energy.insert(1_000_000, transaction), ModConfig.SYNCED.fusionInput.get(), "FE in");
            h.equal(items.insert(ItemResource.of(Ingredient.PLATE.item()), 64, transaction), 8, "plates in");
            h.equal(items.extract(ItemResource.of(Ingredient.PLATE.item()), 8, transaction), 0, "plates out");
            transaction.commit();
        }
        h.equal(IntStream.range(0, HeartBlockEntity.SLOTS).map(h.heart.items::getAmountAsInt).sum(), 8, "in the heart");
        h.done();
    }

    private FusionTests() {}
}
