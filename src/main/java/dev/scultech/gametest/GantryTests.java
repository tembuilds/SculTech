package dev.scultech.gametest;

import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitPaint;
import dev.scultech.form.SuitDock.Answer;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryArmBlock;
import dev.scultech.gantry.GantryPadBlock;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.gantry.GantryPadBlockEntity.Status;
import dev.scultech.gantry.SuitSection;
import dev.scultech.gantry.SuitSection.Supply;
import dev.scultech.machine.Machines;
import dev.scultech.registry.ModAttachments;
import dev.scultech.machine.Components;
import dev.scultech.registry.ModComponents;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The machine itself, together with the real rules of {@link Forms}. */
final class GantryTests {
    private static final BlockPos PAD = new BlockPos(4, 0, 4);

    static void add(Tests tests) {
        for (Direction facing : Direction.Plane.HORIZONTAL) tests.test("gantry_finds_arms_" + facing.getSerializedName(), 20, helper -> findsArms(helper, facing));
        tests.test("gantry_misplaced_arm", 20, GantryTests::misplaced);
        tests.test("gantry_welds_by_the_table", 900, GantryTests::welds);
        tests.test("gantry_waits_without_losing", 200, GantryTests::waits);
        tests.test("gantry_survives_reload", 100, GantryTests::reload);
        tests.test("gantry_power_input", 20, GantryTests::power);
        tests.test("gantry_dressing_pays", 200, GantryTests::dressing);
        tests.test("gantry_undress_docks", 200, GantryTests::undress);
        tests.test("gantry_pad_broken_midway", 60, helper -> broken(helper, PAD));
        tests.test("gantry_arm_broken_midway", 60, helper -> broken(helper, new BlockPos(6, 0, 4)));
        tests.test("gantry_arm_top_broken_midway", 60, helper -> broken(helper, new BlockPos(2, 2, 4)));
        tests.test("gantry_pad_drops_everything", 20, GantryTests::drops);
        tests.test("gantry_keeps_armour", 260, GantryTests::armour);
        tests.test("gantry_charges_worn_suit", 60, GantryTests::chargesWorn);
        tests.test("gantry_refuses_hosts", 80, GantryTests::refuses);
        tests.test("gantry_step_on_dresses", 260, GantryTests::stepOn);
        tests.test("gantry_button_dresses", 40, GantryTests::button);
        tests.test("gantry_step_on_leaves_hosts_alone", 40, GantryTests::stepOnHost);
        tests.test("gantry_docks_by_hand", 20, GantryTests::byHand);
        tests.test("gantry_old_slots", 30, GantryTests::oldSlots);
        tests.test("gantry_paints", 20, GantryTests::paints);
        tests.test("gantry_leaves_a_hung_up_pack_alone", 60, GantryTests::hangsUpPack);
    }

    // ---- helpers

    private static GantryPadBlockEntity build(GameTestHelper helper, Direction facing) {
        helper.setBlock(PAD, Gantry.PAD.get().defaultBlockState().setValue(GantryPadBlock.FACING, facing));
        for (boolean left : new boolean[] {true, false}) arm(helper, GantryPadBlock.armPos(PAD, helper.getBlockState(PAD), left));
        return helper.getBlockEntity(PAD, GantryPadBlockEntity.class);
    }

    private static void arm(GameTestHelper helper, BlockPos pos) {
        // From the bottom up, without neighbour updates, like the item does it.
        for (int part = 0; part < 3; part++) {
            helper.getLevel().setBlock(helper.absolutePos(pos.above(part)), Gantry.ARM.get().defaultBlockState().setValue(GantryArmBlock.PART, part), 18);
        }
    }

    private static ItemStack suit(int sections, int energy) {
        ItemStack stack = new ItemStack(Gantry.RIVET_SUIT.get());
        stack.set(ModComponents.SUIT, SuitData.CORE.withSections(sections).withEnergy(energy));
        return stack;
    }

    private static int insert(ResourceHandler<ItemResource> handler, Item item, int count) {
        try (Transaction transaction = Transaction.openRoot()) {
            int inserted = handler.insert(ItemResource.of(item), count, transaction);
            transaction.commit();
            return inserted;
        }
    }

    private static int stored(GantryPadBlockEntity pad, Supply supply) {
        return pad.items.getAmountAsInt(supply.slot);
    }

    /** All suits: docked, carried, worn, lying around. There must never be more or fewer. */
    private static int suits(GameTestHelper helper, ServerPlayer player) {
        int count = helper.getLevel().getBlockEntity(helper.absolutePos(PAD)) instanceof GantryPadBlockEntity pad && !pad.suit().isEmpty() ? 1 : 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) count += Gantry.isSuit(player.getInventory().getItem(i)) ? 1 : 0;
        if (!ModAttachments.wardrobe(player).suit().isEmpty()) count++;
        return count + lying(helper, Gantry.RIVET_SUIT.get());
    }

    private static int lying(GameTestHelper helper, Item item) {
        AABB box = new AABB(helper.absolutePos(PAD)).inflate(6);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, box, e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static void check(GameTestHelper helper, boolean ok, String what) {
        helper.assertTrue(ok, what);
    }

    private static void check(GameTestHelper helper, int actual, int expected, String what) {
        helper.assertTrue(actual == expected, what + ": expected " + expected + ", got " + actual);
    }

    /** With a player on the pad who is ticked for the whole test. */
    private static ServerPlayer onPad(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, PAD);
        player.setPos(player.getX(), player.getY() + GantryPadBlock.HEIGHT, player.getZ());
        helper.onEachTick(() -> {
            if (!player.hasDisconnected()) player.doTick();
        });
        return player;
    }

    private static void later(GameTestHelper helper, int ticks, ServerPlayer player, Consumer<FormState> body) {
        helper.runAfterDelay(ticks, () -> {
            body.accept(ModAttachments.form(player));
            Tests.remove(player);
            helper.succeed();
        });
    }

    // ---- tests

    private static void findsArms(GameTestHelper helper, Direction facing) {
        GantryPadBlockEntity pad = build(helper, facing);
        pad.dock(suit(4, 0));
        helper.runAfterDelay(2, () -> {
            check(helper, pad.hasArm(true) && pad.hasArm(false), "both arms");
            for (boolean left : new boolean[] {true, false}) {
                BlockPos arm = helper.absolutePos(GantryPadBlock.armPos(PAD, helper.getBlockState(PAD), left));
                check(helper, helper.absolutePos(PAD).equals(GantryArmBlock.padOf(helper.getLevel(), arm, helper.getLevel().getBlockState(arm))), "arm knows its pad");
            }
            // Standing on it and looking out of its front, "left" is on the left.
            Direction toLeft = facing.getCounterClockWise();
            check(helper, GantryPadBlock.armPos(PAD, helper.getBlockState(PAD), true).equals(PAD.relative(toLeft, 2)), "left arm on the left");
            helper.setBlock(GantryPadBlock.armPos(PAD, helper.getBlockState(PAD), false), Blocks.AIR);
            helper.runAfterDelay(2, () -> {
                check(helper, pad.hasArm(true) && !pad.hasArm(false), "right arm gone");
                check(helper, pad.status() == Status.NO_ARMS, "says so, but was " + pad.status());
                helper.succeed();
            });
        });
    }

    private static void misplaced(GameTestHelper helper) {
        helper.setBlock(PAD, Gantry.PAD.get().defaultBlockState().setValue(GantryPadBlock.FACING, Direction.SOUTH));
        BlockPos wrong = new BlockPos(7, 0, 5); // should be 6, 0, 4
        arm(helper, wrong);
        BlockPos arm = helper.absolutePos(wrong);
        BlockState state = helper.getLevel().getBlockState(arm);
        check(helper, GantryArmBlock.padOf(helper.getLevel(), arm, state) == null, "serves nothing");
        String advice = String.valueOf(GantryArmBlock.advice(helper.getLevel(), arm, state));
        check(helper, advice.contains("misplaced") && advice.contains("way.west") && advice.contains("way.north") && !advice.contains("way.east"), "one west, one north, but: " + advice);
        helper.succeed();
    }

    private static void welds(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.energy.set(100_000);
        pad.dock(suit(0, 0));
        // 22 plates, 6 servos, 1 pane for all four, and one of each too many.
        check(helper, insert(pad.supply, Machines.IRON_PLATE.get(), 23), 23, "plates in");
        check(helper, insert(pad.supply, Machines.SERVO.get(), 7), 7, "servos in");
        check(helper, insert(pad.supply, Items.GLASS_PANE, 2), 2, "panes in");
        int[][] left = {{23, 7, 2}, {17, 5, 2}, {10, 4, 2}, {5, 2, 2}, {1, 1, 1}};
        int[] last = {0};
        long start = helper.getTick();
        helper.onEachTick(() -> {
            int sections = Gantry.data(pad.suit()).sections();
            if (sections == last[0] || sections > 4) return;
            last[0] = sections;
            for (Supply supply : Supply.of(FormType.RIVET)) check(helper, stored(pad, supply), left[sections][supply.ordinal()], "after section " + sections + " " + supply);
            int used = 100_000 - pad.energy.getAmountAsInt();
            if (sections < 4) check(helper, used, sections * SuitSection.ticks(FormType.RIVET) * 100, "energy after section " + sections);
            long ticks = helper.getTick() - start;
            check(helper, Math.abs(ticks - sections * 200L) <= 3, "section " + sections + " after " + ticks + " ticks");
        });
        helper.succeedWhen(() -> check(helper, last[0], 4, "sections"));
    }

    private static void waits(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.energy.set(50 * 100);
        pad.dock(suit(0, 0));
        insert(pad.supply, Machines.IRON_PLATE.get(), 6);
        helper.runAfterDelay(5, () -> {
            check(helper, pad.status() == Status.MISSING, "servos missing, but " + pad.status());
            insert(pad.supply, Machines.SERVO.get(), 2);
        });
        helper.runAfterDelay(70, () -> {
            check(helper, pad.status() == Status.NO_POWER, "out of power, but " + pad.status());
            check(helper, pad.progress(), 50, "progress kept");
            check(helper, stored(pad, Supply.PLATE), 6, "plates not taken yet");
            pad.energy.set(100_000);
            ServerPlayer player = Tests.player(helper, PAD);
            helper.runAfterDelay(5, () -> {
                check(helper, pad.status() == Status.OCCUPIED, "waits for the person on it, but " + pad.status());
                check(helper, pad.progress(), 50, "no progress meanwhile");
                Tests.remove(player);
                helper.runAfterDelay(5, () -> {
                    check(helper, pad.status() == Status.WELDING, "goes on, but " + pad.status());
                    helper.succeed();
                });
            });
        });
    }

    /** Saved when plates had three slots and servos two: everything finds its way into the one slot there is now, and what does not fit waits. */
    private static void oldSlots(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.dock(suit(0, 0));
        Item plate = Machines.IRON_PLATE.get(), servo = Machines.SERVO.get();
        pad.items.set(1, ItemResource.of(plate), 40);
        pad.items.set(2, ItemResource.of(plate), 64);
        pad.items.set(3, ItemResource.of(Components.HOMING_CHIP.get()), 3);
        pad.items.set(4, ItemResource.of(servo), 10);
        pad.items.set(5, ItemResource.of(servo), 5);
        pad.items.set(6, ItemResource.of(Items.GLASS_PANE), 9);
        check(helper, insert(pad.supply, plate, 64), 24, "one slot for plates");
        helper.runAfterDelay(4, () -> {
            check(helper, stored(pad, Supply.PLATE) + pad.items.getAmountAsInt(2), 128, "plates");
            check(helper, stored(pad, Supply.PLATE), 64, "plates in sight");
            check(helper, stored(pad, Supply.SERVO), 15, "servos");
            check(helper, pad.items.getResource(5).is(Items.GLASS_PANE) && stored(pad, Supply.PANE) == 9 && pad.items.getAmountAsInt(6) == 0, "panes");
            pad.items.set(1, ItemResource.EMPTY, 0); // taken out by hand
            helper.runAfterDelay(2, () -> {
                check(helper, stored(pad, Supply.PLATE), 64, "the rest of the plates");
                pad.items.set(1, ItemResource.EMPTY, 0);
                pad.items.set(0, ItemResource.of(suit(4, 0)), 1);
                helper.runAfterDelay(2, () -> {
                    check(helper, pad.items.getResource(1).is(Components.HOMING_CHIP.get()) && pad.items.getAmountAsInt(3) == 0, "even what does not belong here can be taken out");
                    helper.succeed();
                });
            });
        });
    }

    private static void reload(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.energy.set(50_000);
        pad.dock(suit(2, 0));
        insert(pad.supply, Machines.IRON_PLATE.get(), 5);
        insert(pad.supply, Machines.SERVO.get(), 2);
        helper.runAfterDelay(40, () -> {
            int progress = pad.progress(), energy = pad.energy.getAmountAsInt();
            check(helper, progress > 30, "is welding");
            var tag = pad.saveWithFullMetadata(helper.getLevel().registryAccess());
            var copy = (GantryPadBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pad.getBlockPos(), pad.getBlockState(), tag, helper.getLevel().registryAccess());
            check(helper, copy.progress(), progress, "progress");
            check(helper, copy.energy.getAmountAsInt(), energy, "energy");
            check(helper, Gantry.data(copy.suit()).sections(), 2, "sections");
            check(helper, stored(copy, Supply.PLATE), 5, "plates");
            helper.succeed();
        });
    }

    private static void power(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        BlockPos pos = helper.absolutePos(PAD);
        EnergyHandler energy = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, pos, Direction.DOWN);
        ResourceHandler<ItemResource> items = helper.getLevel().getCapability(Capabilities.Item.BLOCK, pos, Direction.UP);
        helper.runAfterDelay(2, () -> {
            int first, second, out;
            try (Transaction transaction = Transaction.openRoot()) {
                first = energy.insert(7_500, transaction);
                second = energy.insert(7_500, transaction);
                out = energy.extract(1_000, transaction);
                transaction.commit();
            }
            check(helper, first + second, 10_000, "FE in one tick, from two cables");
            check(helper, out, 0, "nothing comes out");
            check(helper, insert(items, Machines.IRON_PLATE.get(), 300), 64, "plates only fill their own slot");
            check(helper, insert(items, Machines.SERVO.get(), 4), 4, "so servos still fit");
            check(helper, insert(items, Items.DIRT, 1), 0, "dirt");
            check(helper, pad.energy.getAmountAsInt(), 10_000, "buffer");
            helper.succeed();
        });
    }

    private static void dressing(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.WEST);
        pad.energy.set(30_000);
        ServerPlayer player = onPad(helper);
        pad.dock(suit(4, FormType.RIVET.capacity));
        check(helper, pad.canDress(player) == Answer.READY, "ready, but " + pad.canDress(player));
        Forms.toggle(player);
        check(helper, pad.energy.getAmountAsInt(), 20_000, "energy after paying");
        check(helper, pad.suit().isEmpty(), "suit left the hooks");
        check(helper, suits(helper, player), 1, "suits");
        var scene = ModAttachments.form(player).scene().orElseThrow();
        check(helper, scene.type() == SceneType.RIVET_DRESS && scene.yaw() == Direction.WEST.toYRot() && scene.anchor().distanceTo(pad.anchor()) < 0.01, "scene stands on the pad");
        helper.runAfterDelay(3, () -> check(helper, pad.status() == Status.BUSY, "busy"));
        later(helper, 125, player, form -> {
            check(helper, form.scene().isEmpty() && form.worn().filter(FormType.RIVET::equals).isPresent(), "dressed");
            check(helper, suits(helper, player), 1, "suits at the end");
        });
    }

    private static void undress(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        ServerPlayer player = onPad(helper);
        Forms.wear(player, FormType.RIVET);
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(123_000));
        Forms.toggle(player);
        check(helper, ModAttachments.form(player).scene().orElseThrow().type() == SceneType.RIVET_UNDRESS, "undresses on the pad");
        later(helper, 65, player, form -> {
            check(helper, form.worn().isEmpty(), "undressed");
            int energy = Gantry.data(pad.suit()).energy(); // wearing it costs a little
            check(helper, energy > 122_000 && energy <= 123_000, "suit on the hooks with its energy, but " + energy);
            check(helper, suits(helper, player), 1, "suits");
        });
    }

    private static void broken(GameTestHelper helper, BlockPos part) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.energy.set(50_000);
        pad.dock(suit(4, 90_000));
        insert(pad.supply, Machines.IRON_PLATE.get(), 7);
        ServerPlayer player = onPad(helper);
        Forms.toggle(player);
        helper.runAfterDelay(30, () -> helper.getLevel().destroyBlock(helper.absolutePos(part), true));
        later(helper, 35, player, form -> {
            check(helper, form.scene().isEmpty() && form.worn().isEmpty(), "interrupted");
            check(helper, suits(helper, player), 1, "suits");
            int energy = 0;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (Gantry.isSuit(player.getInventory().getItem(i))) energy = Gantry.data(player.getInventory().getItem(i)).energy();
            }
            if (form.stowed()) energy = Gantry.data(ModAttachments.wardrobe(player).suit()).energy();
            check(helper, energy > 89_000 && energy <= 90_000, "energy still in the suit: " + energy);
            if (part.equals(PAD)) check(helper, lying(helper, Machines.IRON_PLATE.get()) + player.getInventory().countItem(Machines.IRON_PLATE.get()), 7, "plates on the ground or picked up");
            else check(helper, !helper.getBlockState(part).is(Gantry.ARM.get()) && !helper.getBlockState(part.atY(0)).is(Gantry.ARM.get()), "the whole column is gone");
        });
    }

    private static void drops(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.dock(suit(1, 0));
        insert(pad.supply, Machines.SERVO.get(), 5);
        check(helper, pad.storeArmour(new ItemStack(Items.IRON_CHESTPLATE)).isEmpty(), "armour stored");
        helper.getLevel().destroyBlock(helper.absolutePos(PAD), true);
        helper.runAfterDelay(2, () -> {
            check(helper, lying(helper, Gantry.RIVET_SUIT.get()), 1, "suit");
            check(helper, lying(helper, Machines.SERVO.get()), 5, "servos");
            check(helper, lying(helper, Items.IRON_CHESTPLATE), 1, "chestplate");
            helper.succeed();
        });
    }

    /** With a full inventory the armour waits in the pad and is put on again. */
    private static void armour(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.energy.set(50_000);
        pad.dock(suit(4, 90_000));
        ServerPlayer player = onPad(helper);
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        Forms.toggle(player);
        check(helper, player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "taken off");
        check(helper, pad.items.getAmountAsInt(GantryPadBlockEntity.ARMOUR + 1), 1, "in the second armour slot");
        helper.runAfterDelay(125, () -> Forms.toggle(player));
        later(helper, 195, player, form -> {
            check(helper, form.worn().isEmpty(), "undressed");
            check(helper, player.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE), "armour is back on");
            check(helper, pad.items.getAmountAsInt(GantryPadBlockEntity.ARMOUR + 1), 0, "and out of the pad");
        });
    }

    private static void chargesWorn(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.energy.set(300_000);
        ServerPlayer player = onPad(helper);
        Forms.wear(player, FormType.RIVET);
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(10_000));
        later(helper, 30, player, form -> {
            int gained = ModAttachments.vitals(player).energy() - 10_000, paid = 300_000 - pad.energy.getAmountAsInt();
            check(helper, paid >= 125_000 && paid <= 175_000, "about 5,000 FE per tick, but " + paid + " in 30");
            check(helper, gained <= paid && gained > paid - 2_000, "arrives in the suit: " + gained + " of " + paid);
        });
    }

    private static void refuses(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.energy.set(50_000);
        pad.dock(suit(4, 200_000));
        ServerPlayer player = onPad(helper);
        Forms.host(player, FormType.STALKER, Genome.DEFAULT_COLOUR);
        Forms.toggle(player);
        check(helper, ModAttachments.form(player).scene().orElseThrow().type() == SceneType.REFUSE_SUIT, "refusal");
        later(helper, 35, player, form -> {
            check(helper, form.worn().isEmpty() && form.scene().isEmpty(), "nothing worn");
            check(helper, Gantry.data(pad.suit()).sections(), 4, "suit still docked");
            check(helper, pad.energy.getAmountAsInt() >= 40_000, "nobody pays for a slap");
        });
    }

    /** Nothing but standing there. After taking it off again nobody is dressed a second time before they stepped off. */
    private static void stepOn(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.energy.set(50_000);
        pad.dock(suit(4, 190_000));
        ServerPlayer player = onPad(helper);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        helper.runAfterDelay(15, () -> check(helper, ModAttachments.form(player).scene().filter(s -> s.type() == SceneType.RIVET_DRESS).isPresent(), "the scene started by itself"));
        helper.runAfterDelay(145, () -> {
            FormState form = ModAttachments.form(player);
            check(helper, form.ready() && form.worn().filter(FormType.RIVET::equals).isPresent(), "dressed: " + form);
            check(helper, suits(helper, player), 1, "suits");
            check(helper, player.getInventory().countItem(Items.DIAMOND_CHESTPLATE), 1, "own armour is in the bag");
            Forms.toggle(player);
        });
        later(helper, 245, player, form -> {
            check(helper, form.worn().isEmpty() && form.scene().isEmpty(), "stays off: " + form);
            check(helper, Gantry.data(pad.suit()).finished() && suits(helper, player) == 1, "suit on the hooks");
            check(helper, player.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE), "armour is back on");
        });
    }

    private static void button(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.energy.set(50_000);
        ServerPlayer player = Tests.player(helper, PAD.south(3));
        player.openMenu(pad);
        var menu = (dev.scultech.gantry.GantryMenu) player.containerMenu;
        menu.clickMenuButton(player, dev.scultech.gantry.GantryMenu.SUIT_UP);
        check(helper, ModAttachments.form(player).scene().isEmpty() && player.containerMenu == menu, "no suit, nothing happens");
        pad.dock(suit(4, 190_000));
        menu.clickMenuButton(player, dev.scultech.gantry.GantryMenu.SUIT_UP);
        check(helper, ModAttachments.form(player).scene().filter(s -> s.type() == SceneType.RIVET_DRESS).isPresent(), "scene");
        check(helper, player.position().distanceTo(pad.anchor()) < 0.01 && player.containerMenu == player.inventoryMenu, "on the pad, screen closed");
        check(helper, suits(helper, player), 1, "suits");
        Tests.remove(player);
        helper.succeed();
    }

    private static void stepOnHost(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.energy.set(50_000);
        pad.dock(suit(4, 200_000));
        ServerPlayer player = onPad(helper);
        Forms.host(player, FormType.STALKER, Genome.DEFAULT_COLOUR);
        later(helper, 25, player, form -> check(helper, form.scene().isEmpty() && form.worn().isEmpty() && !pad.suit().isEmpty(), "told, not slapped: " + form));
    }

    private static void byHand(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        check(helper, pad.dock(suit(3, 0)), "docks");
        ItemStack second = suit(4, 5);
        check(helper, !pad.dock(second) && second.getCount() == 1, "only one");
        check(helper, !pad.dock(new ItemStack(Items.STICK)), "no sticks");
        check(helper, Gantry.data(pad.suit()).sections(), 3, "the first one stays");
        helper.succeed();
    }

    private static void paints(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        ServerPlayer player = Tests.player(helper, PAD.south(3));
        player.openMenu(pad);
        var menu = (dev.scultech.gantry.GantryMenu) player.containerMenu;
        int red = dev.scultech.gantry.GantryMenu.paintButton(SuitPaint.Channel.PRIMARY, 0x010203), black = dev.scultech.gantry.GantryMenu.paintButton(SuitPaint.Channel.PRIMARY, 0), white = black | 0xFFFFFF;
        check(helper, !menu.clickMenuButton(player, red) && pad.suit().isEmpty(), "nothing to paint");
        pad.dock(suit(2, 77));
        check(helper, menu.clickMenuButton(player, red) && Gantry.paint(pad.suit()) == 0xFF010203 && menu.paint() == 0xFF010203, "any colour");
        check(helper, menu.clickMenuButton(player, white) && Gantry.paint(pad.suit()) == 0xFFFFFFFF, "white");
        check(helper, menu.clickMenuButton(player, black) && Gantry.paint(pad.suit()) == 0xFF000000, "black is a colour, not bare metal");
        check(helper, !menu.clickMenuButton(player, 0x4000000) && !menu.clickMenuButton(player, 0x7FFFFFFF) && !menu.clickMenuButton(player, 4) && !menu.clickMenuButton(player, -1) && Gantry.paint(pad.suit()) == 0xFF000000, "nonsense from a client");
        check(helper, Gantry.colours(pad.suit()).equals(new SuitPaint(0xFF000000, 0, 0)), "a suit painted before there were three colours: only the primary one");
        check(helper, menu.clickMenuButton(player, dev.scultech.gantry.GantryMenu.paintButton(SuitPaint.Channel.SECONDARY, 0x00FF00))
                && menu.clickMenuButton(player, dev.scultech.gantry.GantryMenu.paintButton(SuitPaint.Channel.GLOW, 0x0000FF)), "the other two");
        SuitPaint all = new SuitPaint(0xFF000000, 0xFF00FF00, 0xFF0000FF);
        check(helper, Gantry.colours(pad.suit()).equals(all), "each for itself");
        check(helper, dev.scultech.form.FormState.NONE.withSuit(pad.suit(), true).colours().equals(all), "on the player too");
        check(helper, Gantry.data(pad.suit()).sections() == 2 && Gantry.data(pad.suit()).energy() == 77, "the rest stays");
        helper.runAfterDelay(2, () -> {
            check(helper, pad.view().colours().equals(all), "clients are told");
            check(helper, menu.clickMenuButton(player, dev.scultech.gantry.GantryMenu.STRIP) && Gantry.paint(pad.suit()) == 0 && Gantry.colours(pad.suit()).glow() != 0, "bare metal again");
            menu.clickMenuButton(player, dev.scultech.gantry.GantryMenu.STRIP + 1);
            menu.clickMenuButton(player, dev.scultech.gantry.GantryMenu.STRIP + 2);
            check(helper, !pad.suit().has(dev.scultech.registry.ModComponents.SUIT_COLOURS), "and no trace of the others");
            check(helper, !pad.suit().has(net.minecraft.core.component.DataComponents.DYED_COLOR), "no trace of paint: " + pad.suit().getComponentsPatch());
            Tests.remove(player);
            helper.succeed();
        });
    }
    
    /** Or it would dress them again the moment they hang it up. */
    private static void hangsUpPack(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper, Direction.SOUTH);
        pad.energy.set(50_000);
        ServerPlayer player = Tests.player(helper, PAD.south(3));
        Forms.wear(player, FormType.RIVET);
        Forms.toggle(player);
        Forms.interrupt(player);
        check(helper, ModAttachments.form(player).stowed(), "a pack");
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(PAD)).add(0, GantryPadBlock.HEIGHT, 0));
        helper.onEachTick(() -> {
            if (!player.hasDisconnected()) player.doTick();
        });
        helper.runAfterDelay(10, () -> Forms.toggle(player));
        later(helper, 45, player, form -> {
            check(helper, !form.stowed() && form.worn().isEmpty() && form.scene().isEmpty(), "bare: " + form);
            check(helper, !pad.suit().isEmpty() && suits(helper, player) == 1, "on the hooks");
        });
    }
    
    private GantryTests() {}
}
