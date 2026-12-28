package dev.scultech.gametest;

import com.mojang.authlib.GameProfile;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Host;
import dev.scultech.form.Implant;
import dev.scultech.form.Implanting;
import dev.scultech.form.Implanting.Answer;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryMenu;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.silt.FabricatorBlock;
import dev.scultech.silt.FabricatorBlockEntity;
import dev.scultech.silt.FabricatorBlockEntity.Part;
import dev.scultech.silt.FabricatorMenu;
import dev.scultech.silt.Silt;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The nanobot fabricator and the implant: whatever happens, there is one afterwards, or all it is made of. */
final class SiltTests {
    private static final BlockPos FOOT = new BlockPos(4, 0, 5), HEAD = new BlockPos(4, 0, 4);
    private static final int FULL = FabricatorBlockEntity.CAPACITY;

    static void add(Tests tests) {
        tests.test("silt_new", 5, SiltTests::makeNew);
        tests.test("silt_out_and_in_again", 5, SiltTests::again);
        tests.test("silt_stopped", 5, SiltTests::stopped);
        tests.test("silt_broken_table", 5, SiltTests::broken);
        tests.test("silt_refusals", 5, SiltTests::refusals);
        tests.test("silt_other_suits", 5, SiltTests::others);
        tests.test("silt_stays", 5, SiltTests::stays);
        tests.test("silt_menu", 5, SiltTests::menu);
        tests.test("silt_menu_locked", 5, SiltTests::locked);
        tests.test("silt_two_viewers", 5, SiltTests::viewers);
        tests.test("silt_charges", 30, SiltTests::charges);
        tests.test("silt_pipes", 5, SiltTests::pipes);
        tests.test("silt_table_item", 5, SiltTests::tableItem);
        tests.test("silt_second_copy", 5, SiltTests::copies);
        tests.test("silt_command", 5, SiltTests::command);
        tests.test("silt_creative", 5, SiltTests::creative);
    }

    /** A table and a player beside it, and everything to count what they have. */
    static final class Ward {
        final GameTestHelper helper;
        ServerPlayer player;
        FabricatorBlockEntity table;

        Ward(GameTestHelper helper) {
            this.helper = helper;
            build();
            player = Tests.player(helper, new BlockPos(2, 0, 5));
            player.getFoodData().setFoodLevel(10);
        }

        void build() {
            BlockState foot = Silt.FABRICATOR.get().defaultBlockState().setValue(FabricatorBlock.FACING, Direction.NORTH);
            helper.getLevel().setBlock(helper.absolutePos(FOOT), foot, 2 | 16);
            helper.getLevel().setBlock(helper.absolutePos(HEAD), foot.setValue(FabricatorBlock.PART, BedPart.HEAD), 2 | 16);
            table = helper.getBlockEntity(FOOT, FabricatorBlockEntity.class);
        }

        void stock() {
            for (Part part : Part.values()) table.items.set(part.ordinal(), ItemResource.of(part.item()), part.count);
            table.energy.set(FULL);
        }

        void lay(ItemStack implant) {
            table.items.set(FabricatorBlockEntity.IMPLANT, ItemResource.of(implant), 1);
        }

        boolean lieDown() {
            return Implanting.lieDown(player, table.getBlockPos(), table);
        }

        FormState form() {
            return ModAttachments.form(player);
        }

        Implant inside() {
            return ModAttachments.implant(player);
        }

        /** Lives through some ticks at once, as in FormTests. */
        void pass(int ticks) {
            for (int i = 0; i < ticks; i++) {
                form().scene().ifPresent(s -> ModAttachments.setForm(player, form().withScene(Optional.of(
                        new Scene(s.type(), s.start() - 1, s.from(), s.rate(), s.anchor(), s.yaw(), s.machine(), s.seed())))));
                player.doTick();
            }
        }

        List<ItemEntity> dropped() {
            return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(HEAD)).inflate(8), Entity::isAlive);
        }

        int count(Item item) {
            int sum = player.getInventory().countItem(item) + (player.containerMenu.getCarried().is(item) ? player.containerMenu.getCarried().getCount() : 0);
            for (ItemEntity entity : dropped()) sum += entity.getItem().is(item) ? entity.getItem().getCount() : 0;
            if (!table.isRemoved()) for (ItemStack stack : table.items.copyToList()) sum += stack.is(item) ? stack.getCount() : 0;
            return sum + (inside().item().is(item) ? 1 : 0);
        }

        /** All parts are still somewhere and no implant came of them. */
        void whole(String when) {
            for (Part part : Part.values()) equal(count(part.item()), part.count, when + ", " + part);
            equal(count(Silt.IMPLANT.get()), 0, when + ", implants");
            check(form().host() == Host.EMPTY && form().scene().isEmpty(), when + ": the player changed: " + form());
        }

        void one(String when) {
            equal(count(Silt.IMPLANT.get()), 1, when + ", implants");
            check(!inside().item().isEmpty() == (form().host() == Host.NANITES), when + ": form and implant say different things");
        }

        void check(boolean condition, String message) {
            helper.assertTrue(condition, message);
        }

        void equal(long is, long expected, String what) {
            helper.assertTrue(is == expected, what + ": expected " + expected + " but was " + is);
        }

        void clean() {
            for (ItemEntity item : dropped()) item.discard();
            player.getInventory().clearContent();
        }

        void done() {
            clean();
            Tests.remove(player);
            helper.succeed();
        }
    }

    /** With all that can be lost on the way. */
    static ItemStack rich() {
        ItemStack implant = new ItemStack(Silt.IMPLANT.get());
        implant.set(ModComponents.SUIT, SuitData.core(FormType.SILT).withSections(0).withModules(List.of(SuitModule.RESERVE_CELL, SuitModule.LONG_ARM)).withEnergy(5_123_456));
        Gantry.paint(implant, SuitPaint.Channel.PRIMARY, 0xFF102030);
        Gantry.paint(implant, SuitPaint.Channel.SECONDARY, 0xFF405060);
        Gantry.paint(implant, SuitPaint.Channel.GLOW, 0xFF708090);
        return implant;
    }

    private static void makeNew(GameTestHelper helper) {
        Ward w = new Ward(helper);
        w.stock();
        w.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        w.check(w.lieDown(), "lies down: " + Implanting.answer(w.player, w.table));
        w.check(w.table.occupant() == w.player, "on this table");
        w.pass(2);
        w.check(w.player.getPose() == Pose.SLEEPING && !w.player.isSleeping(), "lies, but does not sleep");
        w.check(w.player.position().distanceTo(w.table.anchor()) < 0.01, "at the head");
        w.pass(396);
        for (Part part : Part.values()) w.equal(w.table.items.getAmountAsInt(part.ordinal()), part.count, "nothing used before the end, " + part);
        w.equal(w.table.energy.getAmountAsInt(), FULL, "no FE before the end");
        w.check(w.form().host() == Host.EMPTY, "not yet");
        w.pass(3);
        w.check(w.form().host() == Host.NANITES && w.form().scene().isEmpty(), "implanted: " + w.form());
        for (Part part : Part.values()) w.equal(w.count(part.item()), 0, "used " + part);
        w.equal(w.table.energy.getAmountAsInt(), 0, "FE used");
        SuitData data = Gantry.data(w.inside().item());
        w.check(data.id().isPresent() && data.kind() == FormType.SILT && data.energy() == 0 && data.capacity() == 4_000_000, "the implant: " + data);
        w.check(w.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE), "armour may stay on");
        w.one("new");
        w.pass(2);
        w.check(w.player.getPose() == Pose.STANDING, "up again: " + w.player.getPose());
        w.done();
    }

    private static void again(GameTestHelper helper) {
        Ward w = new Ward(helper);
        ItemStack rich = rich();
        w.lay(rich);
        w.table.energy.set(1_000_000);
        w.check(w.lieDown(), "lies down");
        w.pass(202); // twice as fast
        w.one("in");
        w.check(ItemStack.matches(w.inside().item(), rich), "the same: " + w.inside().item().getComponentsPatch());
        w.equal(w.table.energy.getAmountAsInt(), 600_000, "FE for it");
        w.stock();
        w.table.energy.set(0);
        w.check(w.lieDown(), "taking it out needs no FE");
        w.pass(202);
        w.one("out");
        w.check(ItemStack.matches(w.table.implant(), rich), "still the same: " + w.table.implant().getComponentsPatch());
        for (Part part : Part.values()) w.equal(w.table.items.getAmountAsInt(part.ordinal()), part.count, "parts for a new one stay, " + part);

        ServerPlayer first = w.player;
        w.player = Tests.player(helper, new BlockPos(2, 0, 3), "other-player");
        w.table.energy.set(400_000);
        w.check(w.lieDown(), "anyone can have it");
        w.pass(202);
        w.check(ItemStack.matches(w.inside().item(), rich), "somebody else has it");
        for (Part part : Part.values()) w.equal(w.table.items.getAmountAsInt(part.ordinal()), part.count, "the implant goes before parts, " + part);
        w.check(ModAttachments.implant(first).item().isEmpty() && ModAttachments.form(first).host() == Host.EMPTY, "the first has none");
        Tests.remove(first);
        w.done();
    }

    private static void stopped(GameTestHelper helper) {
        Ward w = new Ward(helper);
        w.stock();
        java.util.Map<String, Consumer<Ward>> ways = new java.util.LinkedHashMap<>();
        ways.put("damage", x -> {
            x.player.damageCooldownTime = 0;
            x.player.hurtServer(helper.getLevel(), x.player.damageSources().cactus(), 1F);
        });
        ways.put("absorbed damage", x -> {
            x.player.damageCooldownTime = 0;
            x.player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION).setBaseValue(20);
            x.player.setAbsorptionAmount(20F);
            x.player.hurtServer(helper.getLevel(), x.player.damageSources().cactus(), 1F);
        });
        ways.put("sneaking", x -> {
            x.player.setShiftKeyDown(true);
            x.pass(1);
            x.player.setShiftKeyDown(false);
        });
        ways.put("moved away", x -> {
            x.player.teleportTo(x.player.getX() + 2, x.player.getY(), x.player.getZ());
            x.pass(1);
        });
        ways.put("power loss", x -> {
            x.table.energy.set(FULL - 1);
            x.pass(1);
            x.table.energy.set(FULL);
        });
        ways.put("a part gone", x -> { // cannot happen by hand or pipe
            x.table.items.set(0, ItemResource.EMPTY, 0);
            x.pass(400);
            x.table.items.set(0, ItemResource.of(Silt.CORE.get()), 1);
        });
        ways.put("another dimension", x -> net.neoforged.neoforge.event.EventHooks.firePlayerChangedDimensionEvent(x.player, net.minecraft.world.level.Level.OVERWORLD, net.minecraft.world.level.Level.NETHER));
        ways.put("spectator", x -> {
            x.player.setGameMode(GameType.SPECTATOR);
            x.pass(1);
            x.player.setGameMode(GameType.SURVIVAL);
        });
        ways.forEach((name, way) -> {
            for (int at : new int[] {1, 200, 396}) {
                w.check(w.lieDown(), "lies down before " + name + ": " + Implanting.answer(w.player, w.table));
                w.pass(at);
                w.check(w.form().scene().isPresent(), "still at it before " + name + " at " + at);
                way.accept(w);
                w.whole(name + " at " + at);
                w.equal(w.table.energy.getAmountAsInt(), FULL, name + ", FE");
                w.pass(2);
                w.check(w.player.getPose() != Pose.SLEEPING, "up after " + name);
                w.player.setHealth(20F);
            }
        });

        // Somebody who comes sneaking is not thrown out for it.
        w.player.setShiftKeyDown(true);
        w.check(w.lieDown(), "sneaking up to it");
        w.pass(5);
        w.check(w.form().scene().isPresent(), "the key has to be up once");
        w.player.setShiftKeyDown(false);
        w.pass(1);

        // Leaving the game in the middle.
        w.pass(100);
        relog(w);
        w.whole("logging out");
        w.player.setGameMode(GameType.SURVIVAL);

        // Dying in the middle.
        w.check(w.lieDown(), "once more");
        w.pass(50);
        w.player.hurtServer(helper.getLevel(), w.player.damageSources().genericKill(), Float.MAX_VALUE);
        w.whole("death");
        respawn(w);
        w.whole("after death");

        // The same on the way out: it stays in them.
        w.lay(rich());
        w.check(w.lieDown(), "implant");
        w.pass(202);
        ItemStack inside = w.inside().item().copy();
        for (int at : new int[] {1, 100, 197}) {
            w.check(w.lieDown(), "out");
            w.pass(at);
            w.player.damageCooldownTime = 0;
            w.player.hurtServer(helper.getLevel(), w.player.damageSources().cactus(), 1F);
            w.check(w.form().scene().isEmpty() && w.form().host() == Host.NANITES && ItemStack.matches(w.inside().item(), inside), "stays in at " + at);
            w.one("stopped on the way out");
            w.pass(1);
        }
        w.check(w.lieDown(), "out");
        w.pass(100);
        w.lay(rich()); // the slot is taken in the last moment: nothing may be overwritten
        w.pass(103);
        w.check(w.form().host() == Host.NANITES && ItemStack.matches(w.inside().item(), inside), "a full slot takes nothing");
        w.equal(w.count(Silt.IMPLANT.get()), 2, "both are there");
        w.done();
    }

    static void relog(Ward w) {
        TagValueOutput tag = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, w.player.registryAccess());
        GameProfile profile = w.player.getGameProfile();
        ServerPlayer old = w.player;
        Tests.remove(old);
        old.saveWithoutId(tag);
        ServerPlayer again = new ServerPlayer(w.helper.getLevel().getServer(), w.helper.getLevel(), profile, old.clientInformation());
        again.load(TagValueInput.create(ProblemReporter.DISCARDING, old.registryAccess(), tag.buildResult()));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        w.helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, again, CommonListenerCookie.createInitial(profile, false));
        again.connection.markClientLoaded();
        Vec3 beside = w.helper.absoluteVec(new Vec3(2.5, 0, 5.5));
        again.snapTo(beside.x, beside.y, beside.z, 0F, 0F);
        w.player = again;
    }

    static void respawn(Ward w) {
        w.player.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        w.player = w.player.connection.player;
        w.player.connection.markClientLoaded();
        w.player.setGameMode(GameType.SURVIVAL);
        Vec3 beside = w.helper.absoluteVec(new Vec3(2.5, 0, 5.5));
        w.player.snapTo(beside.x, beside.y, beside.z, 0F, 0F);
    }

    /** Either half, by hand and by force, empty and in the middle of it. */
    private static void broken(GameTestHelper helper) {
        Ward w = new Ward(helper);
        for (BlockPos half : new BlockPos[] {FOOT, HEAD}) for (boolean byHand : new boolean[] {true, false}) for (boolean lying : new boolean[] {true, false}) {
            String when = (half == FOOT ? "foot" : "head") + (byHand ? " mined" : " blown up") + (lying ? ", in use" : "");
            w.clean();
            w.player.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
            if (w.table.isRemoved()) w.build();
            w.stock();
            if (lying) {
                w.check(w.lieDown(), "lies down: " + Implanting.answer(w.player, w.table));
                w.pass(300);
            }
            if (byHand) w.player.gameMode.destroyBlock(helper.absolutePos(half));
            else helper.getLevel().destroyBlock(helper.absolutePos(half), true);
            w.check(w.table.isRemoved() && helper.getBlockState(FOOT).isAir() && helper.getBlockState(HEAD).isAir(), when + ": both halves go");
            w.whole(when);
            w.equal(w.dropped().stream().filter(drop -> drop.getItem().is(Silt.FABRICATOR_ITEM.get())).count(), 1, when + ", tables");
            w.check(w.dropped().stream().anyMatch(drop -> drop.getItem().getOrDefault(Silt.STORED, 0) == FULL), when + ": the item keeps the FE");
            w.pass(1);
        }
        // With somebody's implant on the way out.
        w.clean();
        w.build();
        w.lay(rich());
        w.table.energy.set(FULL);
        w.check(w.lieDown(), "in");
        w.pass(202);
        w.check(w.lieDown(), "out");
        w.pass(150);
        helper.getLevel().destroyBlock(helper.absolutePos(HEAD), true);
        w.one("broken on the way out");
        w.check(w.form().host() == Host.NANITES && w.form().scene().isEmpty(), "still theirs");
        // And with one inside the table.
        Forms.host(w.player, null, 0);
        w.clean();
        w.build();
        w.lay(rich());
        helper.getLevel().destroyBlock(helper.absolutePos(FOOT), true);
        w.one("dropped");
        w.done();
    }

    private static void refusals(GameTestHelper helper) {
        Ward w = new Ward(helper);
        expect(w, Answer.MISSING, "empty");
        w.stock();
        w.table.items.set(Part.CANISTER.ordinal(), ItemResource.of(Silt.CANISTER.get()), 3);
        expect(w, Answer.MISSING, "three canisters");
        w.stock();
        w.table.energy.set(FULL - 1);
        expect(w, Answer.NO_POWER, "one FE short");
        w.table.energy.set(FULL);
        helper.setBlock(HEAD.above(2), Blocks.STONE);
        expect(w, Answer.NO_ROOM, "a low ceiling");
        helper.setBlock(HEAD.above(2), Blocks.AIR);
        Forms.host(w.player, FormType.STALKER, 0xFF00FF00);
        expect(w, Answer.HOSTING, "a symbiote");
        Forms.host(w.player, null, 0);
        for (FormType suit : new FormType[] {FormType.RIVET, FormType.STARLING}) {
            Forms.wear(w.player, suit);
            expect(w, Answer.SUITED, "wearing " + suit);
            Forms.wear(w.player, null);
            if (w.form().stowed()) expect(w, Answer.SUITED, "carrying " + suit);
            ModAttachments.setForm(w.player, FormState.NONE);
            ModAttachments.setWardrobe(w.player, dev.scultech.form.Wardrobe.EMPTY);
        }
        ServerPlayer first = w.player;
        w.check(w.lieDown(), "ready");
        w.player = Tests.player(helper, new BlockPos(2, 0, 3), "other-player");
        expect(w, Answer.BUSY, "two on one table");
        w.check(!Forms.rehearse(w.player, SceneType.IMPLANT, 0F, 1F), "nor by command");
        Forms.interrupt(first);
        Tests.remove(first);
        w.lay(rich());
        w.check(w.lieDown(), "in");
        w.pass(202);
        w.lay(rich());
        expect(w, Answer.FULL, "no place for it");
        w.done();
    }

    private static void expect(Ward w, Answer answer, String when) {
        Answer is = Implanting.answer(w.player, w.table);
        w.check(is == answer && !w.lieDown(), when + ": expected " + answer + " but was " + is);
        w.check(w.form().scene().filter(scene -> scene.type().surgical()).isEmpty(), when + ": lies there anyway");
    }

    /** While it lives in them no other suit and no symbiote gets in, by any way. */
    private static void others(GameTestHelper helper) {
        Ward w = new Ward(helper);
        w.check(Forms.host(w.player, FormType.SILT, 0), "in");
        w.check(!Forms.wear(w.player, FormType.RIVET) && !Forms.wear(w.player, FormType.STARLING) && !Forms.wear(w.player, FormType.REAVER), "wear");
        w.check(!Forms.host(w.player, FormType.REAVER, 0), "host");
        w.check(!Forms.bond(w.player, new dev.scultech.form.Genome(dev.scultech.form.Strain.REAVER, 1, 0xFFFFFFFF), 100, helper.absolutePos(HEAD)), "bond");
        Forms.interrupt(w.player);
        w.check(!Forms.rehearse(w.player, SceneType.RIVET_DRESS, 0F, 1F) && !Forms.rehearse(w.player, SceneType.SYMBIOTE_MANIFEST, 0F, 1F), "scenes");
        w.check(w.form().worn().isEmpty() && w.form().host() == Host.NANITES, "nothing changed: " + w.form());
        w.one("others");
        w.check(Forms.wear(w.player, FormType.SILT), "but itself");
        w.check(!Forms.wear(w.player, FormType.RIVET) && !Forms.wear(w.player, FormType.STARLING) && !Forms.wear(w.player, FormType.REAVER) && !Forms.host(w.player, FormType.REAVER, 0), "nor over it");
        w.check(w.form().wears(FormType.SILT) && w.form().host() == Host.NANITES, "nothing changed: " + w.form());
        w.one("deployed");
        w.done();
    }

    private static void stays(GameTestHelper helper) {
        Ward w = new Ward(helper);
        ItemStack rich = rich();
        w.lay(rich);
        w.table.energy.set(FULL);
        w.check(w.lieDown(), "in");
        w.pass(202);
        relog(w);
        w.one("relogged");
        w.check(ItemStack.matches(w.inside().item(), rich), "the same after relogging");
        w.player.getInventory().add(new ItemStack(Items.DIRT));
        w.player.hurtServer(helper.getLevel(), w.player.damageSources().genericKill(), Float.MAX_VALUE);
        w.pass(1);
        w.equal(w.dropped().stream().filter(drop -> drop.getItem().is(Silt.IMPLANT.get())).count(), 0, "dropped by death");
        relog(w); // out of the game while dead
        respawn(w);
        w.one("respawned");
        w.check(ItemStack.matches(w.inside().item(), rich), "the same after death");
        net.neoforged.neoforge.event.EventHooks.firePlayerChangedDimensionEvent(w.player, net.minecraft.world.level.Level.OVERWORLD, net.minecraft.world.level.Level.NETHER);
        w.pass(1);
        w.check(ItemStack.matches(w.inside().item(), rich), "the same after a portal");
        w.done();
    }

    private static int modules(Ward w) {
        int sum = 0;
        for (SuitModule module : SuitModule.values()) sum += w.count(Gantry.MODULES.get(module).get());
        for (ItemStack implant : List.of(w.inside().item(), w.table.implant())) if (!implant.isEmpty()) sum += Gantry.data(implant).modules().size();
        return sum;
    }

    private static void menu(GameTestHelper helper) {
        for (boolean inPlayer : new boolean[] {true, false}) {
            Ward w = new Ward(helper);
            if (inPlayer) Forms.host(w.player, FormType.SILT, 0);
            else w.lay(rich());
            String where = inPlayer ? "in the player" : "in the table";
            List<SuitModule> all = List.of(SuitModule.LEAP_JETS, SuitModule.SHRIKE_FINS, SuitModule.FOCUS_LENS, SuitModule.RESERVE_CELL, SuitModule.SOLAR_SKIN, SuitModule.ORE_SCANNER, SuitModule.DEFLECTOR,
                    SuitModule.QUARRY_LENS, SuitModule.MAGNET_COIL, SuitModule.GYRO_FRAME);
            for (SuitModule module : all) w.player.getInventory().add(new ItemStack(Gantry.MODULES.get(module).get()));
            int total = modules(w);
            w.player.openMenu(w.table);
            FabricatorMenu menu = (FabricatorMenu) w.player.containerMenu;
            int first = menu.slots.size() - SuitModule.MOST, hotbar = first - 9;
            for (int i = 0; i < 9; i++) menu.clicked(hotbar + i, 0, ContainerInput.QUICK_MOVE, w.player);
            menu.clicked(hotbar - 27, 0, ContainerInput.QUICK_MOVE, w.player);
            ItemStack shown = menu.shown();
            w.equal(Gantry.data(shown).modules().size(), 7, "seven places " + where);
            w.check(Gantry.data(shown).modules().stream().allMatch(module -> module.fits(FormType.SILT)), "only what fits: " + Gantry.data(shown));
            w.equal(modules(w), total, "modules " + where);
            w.check(menu.clickMenuButton(w.player, GantryMenu.paintButton(SuitPaint.Channel.SECONDARY, 0x123456)), "paint");
            w.equal(Gantry.colours(menu.shown()).secondary(), 0xFF123456, "colour " + where);
            w.check(menu.clickMenuButton(w.player, GantryMenu.STRIP + SuitPaint.Channel.SECONDARY.ordinal()) && Gantry.colours(menu.shown()).secondary() == 0, "stripped");
            for (Part part : Part.values()) w.player.getInventory().add(new ItemStack(part.item(), 2 * part.count));
            int[] parts = new int[Part.values().length];
            for (Part part : Part.values()) parts[part.ordinal()] = w.count(part.item());
            for (int i = 6; i < first; i++) menu.clicked(i, 0, ContainerInput.QUICK_MOVE, w.player);
            for (Part part : Part.values()) w.equal(menu.stored(part), part.count, "no more than it needs, " + part);
            // Any click there is, on any slot.
            for (ContainerInput input : ContainerInput.values()) {
                if (input == ContainerInput.CLONE || input == ContainerInput.QUICK_CRAFT) continue;
                for (int slot = 0; slot < menu.slots.size(); slot++) for (int button = 0; button < 2; button++) menu.clicked(slot, button, input, w.player);
            }
            w.player.closeContainer();
            for (Part part : Part.values()) w.equal(w.count(part.item()), parts[part.ordinal()], "after any click " + where + ", " + part);
            w.equal(modules(w) + w.dropped().stream().mapToInt(drop -> drop.getItem().is(Silt.IMPLANT.get()) ? Gantry.data(drop.getItem()).modules().size() : 0).sum()
                    + w.player.getInventory().getNonEquipmentItems().stream().mapToInt(stack -> stack.is(Silt.IMPLANT.get()) ? Gantry.data(stack).modules().size() : 0).sum(), total, "modules after any click " + where);
            w.one("after any click " + where);
            w.clean();
            Forms.host(w.player, null, 0);
            w.clean();
            Tests.remove(w.player);
            for (int i = 0; i < FabricatorBlockEntity.SLOTS; i++) w.table.items.set(i, ItemResource.EMPTY, 0);
        }
        helper.succeed();
    }

    /** Nothing goes in or out while somebody lies there. */
    private static void locked(GameTestHelper helper) {
        Ward w = new Ward(helper);
        w.stock();
        ServerPlayer patient = w.player;
        w.check(w.lieDown(), "lies down");
        w.player = Tests.player(helper, new BlockPos(2, 0, 3), "other-player");
        w.player.getInventory().add(rich());
        w.player.openMenu(w.table);
        FabricatorMenu menu = (FabricatorMenu) w.player.containerMenu;
        w.check(menu.status() == Answer.BUSY, "says so: " + menu.status());
        for (ContainerInput input : new ContainerInput[] {ContainerInput.PICKUP, ContainerInput.QUICK_MOVE, ContainerInput.SWAP, ContainerInput.THROW}) {
            for (int slot = 0; slot < FabricatorBlockEntity.SLOTS + 1; slot++) menu.clicked(slot, 0, input, w.player);
        }
        menu.clicked(menu.slots.size() - SuitModule.MOST - 9, 0, ContainerInput.QUICK_MOVE, w.player);
        for (Part part : Part.values()) w.equal(w.table.items.getAmountAsInt(part.ordinal()), part.count, "locked " + part);
        w.check(w.table.implant().isEmpty(), "nothing put in");
        w.equal(w.count(Silt.IMPLANT.get()), 1, "still held");
        Forms.interrupt(patient);
        Tests.remove(patient);
        w.done();
    }

    /** Everyone sees their own, and changes their own. */
    private static void viewers(GameTestHelper helper) {
        Ward w = new Ward(helper);
        w.lay(rich());
        ServerPlayer host = Tests.player(helper, new BlockPos(2, 0, 3), "host-player");
        Forms.host(host, FormType.SILT, 0);
        w.player.openMenu(w.table);
        host.openMenu(w.table);
        FabricatorMenu theirs = (FabricatorMenu) host.containerMenu, ours = (FabricatorMenu) w.player.containerMenu;
        w.check(ItemStack.matches(theirs.shown(), ModAttachments.implant(host).item()) && ItemStack.matches(ours.shown(), w.table.implant()), "shown");
        theirs.clickMenuButton(host, GantryMenu.paintButton(SuitPaint.Channel.GLOW, 0xFF0000));
        ours.clickMenuButton(w.player, GantryMenu.paintButton(SuitPaint.Channel.GLOW, 0x00FF00));
        w.equal(Gantry.colours(ModAttachments.implant(host).item()).glow(), 0xFFFF0000, "theirs");
        w.equal(Gantry.colours(w.table.implant()).glow(), 0xFF00FF00, "ours");
        Tests.remove(host);
        w.done();
    }

    private static void charges(GameTestHelper helper) {
        Ward w = new Ward(helper);
        Forms.host(w.player, FormType.SILT, 0);
        ItemStack empty = w.inside().item().copy();
        empty.set(ModComponents.SUIT, Gantry.data(empty).withEnergy(0));
        Implanting.change(w.player, empty);
        w.lay(empty);
        ItemStack other = rich();
        other.set(ModComponents.SUIT, Gantry.data(other).withEnergy(0));
        w.lay(other);
        w.table.energy.set(1_000_000);
        helper.runAfterDelay(20, () -> {
            int here = Gantry.data(w.table.implant()).energy(), inside = Gantry.data(w.inside().item()).energy(), left = w.table.energy.getAmountAsInt();
            w.equal(here + inside + left, 1_000_000, "no FE lost or made");
            w.check(here >= 190_000 && here <= 210_000 && inside >= 150_000 && inside <= 200_000, "10,000 per tick each: " + here + ", " + inside);
            w.equal(Forms.room(w.player), 4_000_000 - inside, "a coil may charge it too");
            Forms.charge(w.player, 5_000_000);
            w.equal(Gantry.data(w.inside().item()).energy(), 4_000_000, "full, not more");
            w.done();
        });
    }

    private static void pipes(GameTestHelper helper) {
        Ward w = new Ward(helper);
        for (BlockPos half : new BlockPos[] {FOOT, HEAD}) for (Direction side : Direction.values()) {
            var items = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(half), side);
            var energy = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(half), side);
            w.check(items == w.table.supply && energy == w.table.energy, "both halves, every side");
        }
        var supply = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(HEAD), Direction.UP);
        try (Transaction transaction = Transaction.openRoot()) {
            for (Part part : Part.values()) w.equal(supply.insert(ItemResource.of(part.item()), 64, transaction), part.count, "piped in, " + part);
            w.equal(supply.insert(ItemResource.of(rich()), 1, transaction), 0, "an implant is put in by hand");
            w.equal(supply.insert(ItemResource.of(Items.DIRT), 1, transaction), 0, "dirt");
            for (Part part : Part.values()) w.equal(supply.extract(ItemResource.of(part.item()), 64, transaction), 0, "nothing comes out, " + part);
            w.equal(w.table.energy.insert(50_000, transaction), 10_000, "FE per tick");
            w.equal(w.table.energy.insert(50_000, transaction), 0, "however many cables");
            w.equal(w.table.energy.extract(50_000, transaction), 0, "no FE comes out");
            transaction.commit();
        }
        w.table.energy.set(FULL);
        w.check(w.lieDown(), "lies down");
        try (Transaction transaction = Transaction.openRoot()) {
            w.table.items.set(0, ItemResource.EMPTY, 0);
            w.equal(supply.insert(ItemResource.of(Silt.CORE.get()), 1, transaction), 0, "not while somebody lies there");
        }
        w.done();
    }

    /** Placed like a bed, and the FE come along. */
    private static void tableItem(GameTestHelper helper) {
        Ward w = new Ward(helper);
        helper.getLevel().removeBlock(helper.absolutePos(FOOT), false);
        w.check(helper.getBlockState(HEAD).isAir(), "both gone");
        ItemStack stack = new ItemStack(Silt.FABRICATOR_ITEM.get());
        stack.set(Silt.STORED, 123_456);
        w.player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        w.player.setYRot(180F); // north
        BlockPos below = helper.absolutePos(FOOT.below());
        stack.useOn(new UseOnContext(w.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false)));
        w.check(helper.getBlockState(FOOT).is(Silt.FABRICATOR.get()) && helper.getBlockState(FOOT).getValue(FabricatorBlock.PART) == BedPart.FOOT
                && helper.getBlockState(HEAD).is(Silt.FABRICATOR.get()) && helper.getBlockState(HEAD).getValue(FabricatorBlock.PART) == BedPart.HEAD, "placed: " + helper.getBlockState(FOOT) + helper.getBlockState(HEAD));
        w.table = helper.getBlockEntity(FOOT, FabricatorBlockEntity.class);
        w.equal(w.table.energy.getAmountAsInt(), 123_456, "FE of the item");

        // Not where the head has no room.
        helper.setBlock(new BlockPos(6, 0, 4), Blocks.STONE);
        ItemStack second = new ItemStack(Silt.FABRICATOR_ITEM.get());
        w.player.setItemInHand(InteractionHand.MAIN_HAND, second);
        BlockPos beside = helper.absolutePos(new BlockPos(6, -1, 5));
        second.useOn(new UseOnContext(w.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(beside).add(0, 0.5, 0), Direction.UP, beside, false)));
        w.check(helper.getBlockState(new BlockPos(6, 0, 5)).isAir() && second.getCount() == 1, "no half table");

        // Saved and loaded.
        w.stock();
        w.lay(rich());
        var tag = w.table.saveWithFullMetadata(helper.getLevel().registryAccess());
        for (int i = 0; i < FabricatorBlockEntity.SLOTS; i++) w.table.items.set(i, ItemResource.EMPTY, 0);
        w.table.energy.set(0);
        w.table.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
        for (Part part : Part.values()) w.equal(w.table.items.getAmountAsInt(part.ordinal()), part.count, "loaded " + part);
        w.equal(w.table.energy.getAmountAsInt(), FULL, "loaded FE");
        w.equal(Gantry.data(w.table.implant()).energy(), 5_123_456, "loaded implant");
        w.done();
    }

    /** After a crash one can be in the table and in a player: the table's is thrown away. Copies from a creative inventory are others. */
    private static void copies(GameTestHelper helper) {
        Ward w = new Ward(helper);
        ItemStack rich = rich();
        w.lay(rich);
        w.table.energy.set(FULL);
        w.check(w.lieDown(), "in");
        w.pass(202);
        w.lay(rich);
        helper.runAfterDelay(2, () -> {
            w.one("after a crash");
            w.player.openMenu(w.table);
            FabricatorMenu menu = (FabricatorMenu) w.player.containerMenu;
            menu.setCarried(rich.copy());
            menu.clicked(FabricatorBlockEntity.IMPLANT, 0, ContainerInput.PICKUP, w.player);
            helper.runAfterDelay(2, () -> {
                w.equal(w.count(Silt.IMPLANT.get()), 2, "a copy put in by hand is one of its own");
                w.done();
            });
        });
    }

    private static void command(GameTestHelper helper) {
        Ward w = new Ward(helper);
        w.check(Forms.host(w.player, FormType.SILT, 0) && Forms.host(w.player, FormType.SILT, 0), "in");
        w.one("by command");
        w.equal(Gantry.data(w.inside().item()).energy(), 4_000_000, "charged");
        w.check(Forms.host(w.player, null, 0), "out");
        w.one("out by command");
        w.equal(w.player.getInventory().countItem(Silt.IMPLANT.get()), 1, "as an item");
        w.player.getInventory().clearContent();
        w.check(Forms.host(w.player, FormType.REAVER, 0) && !Forms.host(w.player, FormType.SILT, 0), "not beside a symbiote");
        w.equal(w.count(Silt.IMPLANT.get()), 0, "nothing made");
        Forms.host(w.player, null, 0);
        w.check(Forms.rehearse(w.player, SceneType.IMPLANT, 200F, 0F) && w.form().scene().isPresent(), "a frozen scene");
        w.pass(50);
        w.check(w.form().scene().isPresent() && w.table.occupant() == w.player, "stays frozen without parts or FE");
        w.done();
    }

    private static void creative(GameTestHelper helper) {
        Ward w = new Ward(helper);
        w.player.setGameMode(GameType.CREATIVE);
        expect(w, Answer.MISSING, "parts are needed");
        w.stock();
        w.table.energy.set(5);
        w.check(w.lieDown(), "no FE needed");
        w.pass(402);
        w.one("creative");
        w.equal(w.table.energy.getAmountAsInt(), 5, "none used");
        w.done();
    }
}
