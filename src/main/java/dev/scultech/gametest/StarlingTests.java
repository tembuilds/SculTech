package dev.scultech.gametest;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import dev.scultech.form.Calling;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.Home;
import dev.scultech.form.Host;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.Strain;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitDock.Answer;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Vitals;
import dev.scultech.form.Wardrobe;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryArmBlock;
import dev.scultech.gantry.GantryMenu;
import dev.scultech.gantry.GantryPadBlock;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.gantry.GantryPadBlockEntity.Status;
import dev.scultech.machine.Components;
import dev.scultech.machine.Machines;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The Starling between pad, player and item, with real pads. That there is always exactly one, whatever happens. */
final class StarlingTests {
    private static final BlockPos PAD = new BlockPos(4, 0, 4), OTHER = new BlockPos(4, 0, 0);
    static final int FULL = 1_600_000, CALL = 25_000;
    private static final int DRESSED = SceneType.STARLING_DRESS.length;
    private static final List<Item> DIAMONDS = List.of(Items.DIAMOND_BOOTS, Items.DIAMOND_LEGGINGS, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_HELMET);

    static void add(Tests tests) {
        tests.test("starling_reflex_beacon", 10, StarlingTests::reflex);
        tests.test("starling_old_suits_are_rivets", 5, StarlingTests::oldSuits);
        tests.test("starling_energy_survives", 5, StarlingTests::energy);
        tests.test("starling_half_built_survives", 5, StarlingTests::halfBuilt);
        tests.test("starling_welds_by_the_table", 20, StarlingTests::welds);
        tests.test("starling_supplies", 5, StarlingTests::supplies);
        tests.test("starling_modules", 5, StarlingTests::modules);
        tests.test("starling_pad_dresses", 5, StarlingTests::pad);
        tests.test("starling_call_from_far", 5, StarlingTests::far);
        tests.test("starling_call_waits_for_the_chunk", 4_000, StarlingTests::unloaded);
        tests.test("starling_call_without_answer", 5, StarlingTests::silent);
        tests.test("starling_call_from_another_dimension", 4_000, StarlingTests::dimension);
        tests.test("starling_call_refused", 5, StarlingTests::refused);
        tests.test("starling_call_full_inventory", 5, StarlingTests::fullInventory);
        tests.test("starling_call_turned_around", 5, StarlingTests::turned);
        tests.test("starling_pending_call_ends", 5, StarlingTests::pending);
        tests.test("starling_with_you", 5, StarlingTests::withYou);
        for (String way : new String[] {"logout", "dimension", "relog"}) tests.test("starling_every_tick_" + way, 20, helper -> everyTick(helper, way));
        for (boolean keep : new boolean[] {false, true}) {
            tests.test("starling_every_tick_death_" + (keep ? "keeping" : "dropping"), 20, helper -> keeping(helper, keep, () -> everyTick(helper, "death")));
            tests.test("starling_death_" + (keep ? "keeping" : "dropping"), 20, helper -> keeping(helper, keep, () -> deaths(helper, keep)));
        }
        tests.test("starling_owner", 10, StarlingTests::owner);
        tests.test("starling_link", 40, StarlingTests::link);
        tests.test("starling_does_not_jump_back", 80, StarlingTests::returns);
        tests.test("starling_copy_after_a_crash", 5, StarlingTests::crash);
        tests.test("starling_copy_found_at_login", 5, StarlingTests::loginCopy);
        tests.test("starling_clones_live", 5, StarlingTests::clones);
        tests.test("starling_dresses_while_charging", 80, StarlingTests::charging);
        tests.test("starling_progress_belongs_to_one_suit", 5, StarlingTests::swapped);
        tests.test("starling_and_the_others", 5, StarlingTests::others);
        tests.test("starling_commands", 5, StarlingTests::commands);
    }

    // ---- helpers

    static GantryPadBlockEntity build(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Gantry.PAD.get().defaultBlockState(), 18);
        // From the bottom up, without neighbour updates, like the item does it.
        for (boolean left : new boolean[] {true, false}) for (int part = 0; part < 3; part++) {
            level.setBlock(GantryPadBlock.armPos(pos, level.getBlockState(pos), left).above(part), Gantry.ARM.get().defaultBlockState().setValue(GantryArmBlock.PART, part), 18);
        }
        return (GantryPadBlockEntity) level.getBlockEntity(pos);
    }

    static ItemStack suit(int energy) {
        ItemStack suit = new ItemStack(Gantry.STARLING_SUIT.get());
        suit.set(ModComponents.SUIT, SuitData.whole(FormType.STARLING).withEnergy(energy));
        return suit;
    }

    static FormState form(ServerPlayer player) {
        return ModAttachments.form(player);
    }

    static Vitals vitals(ServerPlayer player) {
        return ModAttachments.vitals(player);
    }

    private static ItemStack carried(ServerPlayer player) {
        return ModAttachments.wardrobe(player).suit();
    }

    /** One tick, and back to where their client says they are: the server lets them fall by itself meanwhile, see ServerGamePacketListenerImpl.tickPlayer. */
    static void tick(ServerPlayer player) {
        Vec3 at = player.position();
        boolean ground = player.onGround();
        player.doTick();
        player.absSnapTo(at.x, at.y, at.z, player.getYRot(), player.getXRot());
        player.setOnGround(ground);
    }

    /** Lives through some ticks at once: the running scene is moved into the past, since the game time stands still meanwhile. */
    static void pass(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            form(player).scene().ifPresent(s -> ModAttachments.setForm(player, form(player).withScene(Optional.of(
                    new Scene(s.type(), s.start() - 1, s.from(), s.rate(), s.anchor(), s.yaw(), s.machine(), s.seed())))));
            tick(player);
        }
    }

    static void command(ServerPlayer player, String command) {
        player.level().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack()
                .withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER).withSuppressedOutput(), command);
    }

    /** Saved as it is right now, gone, and back again. */
    static ServerPlayer relog(GameTestHelper helper, ServerPlayer player) {
        var tag = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, player.registryAccess());
        player.saveWithoutId(tag);
        GameProfile profile = player.getGameProfile();
        Tests.remove(player);
        ServerPlayer again = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), profile, player.clientInformation());
        again.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, player.registryAccess(), tag.buildResult()));
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, again, net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false));
        again.connection.markClientLoaded();
        return again;
    }

    /** A player next to their pad, and everything that can be counted. */
    private static final class Place {
        final GameTestHelper helper;
        final List<GantryPadBlockEntity> pads = new ArrayList<>();
        final GantryPadBlockEntity pad;
        ServerPlayer player;

        Place(GameTestHelper helper) {
            this.helper = helper;
            pad = pad(helper.getLevel(), helper.absolutePos(PAD));
            player = Tests.player(helper, new BlockPos(7, 0, 7));
            player.getFoodData().setFoodLevel(10); // no healing from food
            step(new BlockPos(7, 0, 7));
        }

        GantryPadBlockEntity pad(ServerLevel level, BlockPos pos) {
            GantryPadBlockEntity built = build(level, pos);
            pads.add(built);
            return built;
        }

        /** Its owner's, on this pad, which is its home. */
        void home(GantryPadBlockEntity at, int energy) {
            ItemStack suit = suit(energy);
            UUID id = Gantry.data(suit).id().orElseThrow();
            suit.set(ModComponents.SUIT, Gantry.data(suit).withOwner(Optional.of(player.getUUID())));
            at.items.set(0, ItemResource.of(suit), 1);
            player.setData(ModAttachments.HOME, new Home(at.getLevel().dimension(), at.getBlockPos(), id));
        }

        void step(BlockPos pos) {
            Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(pos));
            player.snapTo(at.x, at.y + (pos.equals(PAD) || pos.equals(OTHER) ? GantryPadBlock.HEIGHT : 0), at.z, 0F, 0F);
            player.setOnGround(true);
        }

        void diamonds() {
            for (Item piece : DIAMONDS) player.setItemSlot(new ItemStack(piece).get(net.minecraft.core.component.DataComponents.EQUIPPABLE).slot(), new ItemStack(piece));
        }

        boolean armoured() {
            return player.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && player.getItemBySlot(EquipmentSlot.FEET).is(Items.DIAMOND_BOOTS)
                    && player.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE) && player.getItemBySlot(EquipmentSlot.LEGS).is(Items.DIAMOND_LEGGINGS);
        }

        List<ItemEntity> dropped() {
            return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(PAD)).inflate(7), ItemEntity::isAlive);
        }

        int count(Item item) {
            int sum = player.getInventory().countItem(item) + (carried(player).is(item) ? 1 : 0);
            for (ItemEntity entity : dropped()) sum += entity.getItem().is(item) ? entity.getItem().getCount() : 0;
            for (GantryPadBlockEntity pad : pads) if (!pad.isRemoved()) for (int i = 0; i < pad.items.size(); i++) sum += pad.items.getResource(i).is(item) ? pad.items.getAmountAsInt(i) : 0;
            return sum;
        }

        void audit(String when) {
            equal(count(Gantry.STARLING_SUIT.get()), 1, when + ", suits");
            for (Item piece : DIAMONDS) equal(count(piece), 1, when + ", " + piece);
            boolean with = form(player).stowed() || form(player).wears(FormType.STARLING);
            check(with == !carried(player).isEmpty() && !(form(player).stowed() && form(player).worn().isPresent()), when + ": " + form(player) + " and " + carried(player));
        }

        /** Wearing it, with the diamonds put away. */
        void dressed(int energy) {
            home(pad, energy);
            diamonds();
            step(new BlockPos(7, 0, 7));
            Forms.toggle(player);
            check(playing(SceneType.STARLING_CALL), "no call: " + form(player));
        }

        void worn() {
            dressed(FULL);
            StarlingTests.pass(player, 80);
            check(form(player).ready() && form(player).wears(FormType.STARLING), "not worn: " + form(player));
        }

        /** With them, not worn, because the home was full just then. */
        void waiting() {
            worn();
            pad.items.set(0, ItemResource.of(rivet()), 1);
            Forms.toggle(player);
            StarlingTests.pass(player, 30);
            pad.items.set(0, ItemResource.EMPTY, 0);
            check(form(player).carries(FormType.STARLING), "not waiting: " + form(player));
        }

        boolean playing(SceneType type) {
            return form(player).scene().map(Scene::type).equals(Optional.ofNullable(type));
        }

        void pass(int ticks) {
            StarlingTests.pass(player, ticks);
        }

        void toggle() {
            Forms.toggle(player);
        }

        void die(String when) {
            player.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE);
            check(!player.isAlive(), when + ": not dead");
        }

        void respawn() {
            player.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
            player = player.connection.player;
            player.connection.markClientLoaded();
            step(new BlockPos(7, 0, 7));
        }

        /** For the next round of a loop. */
        void reset() {
            Forms.interrupt(player);
            ModAttachments.setForm(player, FormState.NONE);
            ModAttachments.setVitals(player, Vitals.EMPTY);
            ModAttachments.setWardrobe(player, Wardrobe.EMPTY);
            player.removeData(ModAttachments.HOME);
            player.getInventory().clearContent();
            for (ItemEntity item : dropped()) item.discard();
            for (int i = 0; i < pad.items.size(); i++) pad.items.set(i, ItemResource.EMPTY, 0);
            player.setHealth(player.getMaxHealth());
            step(new BlockPos(7, 0, 7));
        }

        void check(boolean ok, String what) {
            helper.assertTrue(ok, what);
        }

        void equal(long actual, long expected, String what) {
            helper.assertTrue(actual == expected, what + ": expected " + expected + ", was " + actual);
        }

        void done() {
            for (ItemEntity item : dropped()) item.discard();
            Tests.remove(player);
            helper.succeed();
        }
    }

    private static ItemStack rivet() {
        ItemStack suit = new ItemStack(Gantry.RIVET_SUIT.get());
        suit.set(ModComponents.SUIT, SuitData.whole(FormType.RIVET).withEnergy(1_000));
        return suit;
    }

    // ---- data

    private static SuitData parse(String json) {
        return SuitData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static <T> T through(Codec<T> codec, T value) {
        return codec.parse(NbtOps.INSTANCE, codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow()).getOrThrow();
    }

    private static void oldSuits(GameTestHelper helper) {
        SuitData old = parse("{\"sections\": 4, \"energy\": 200000, \"modules\": [\"focus_lens\", \"leap_jets\", \"solar_skin\"]}");
        helper.assertTrue(old.kind() == FormType.RIVET && old.finished() && old.energy() == 200_000 && old.capacity() == 200_000 && old.owner().isEmpty()
                && old.modules().equals(List.of(SuitModule.FOCUS_LENS, SuitModule.LEAP_JETS, SuitModule.SOLAR_SKIN)), "" + old);
        helper.assertTrue(SuitModule.slots(old.kind()) == 3 && parse("{\"sections\": 8}").sections() == 4, "a Rivet has 4 sections and 3 modules");
        FormState form = FormState.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("{\"stowed\": true}")).getOrThrow();
        helper.assertTrue(form.carries(FormType.RIVET), "folded up since before: " + form);
        form = FormState.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("{\"worn\": \"rivet\", \"modules\": [\"reserve_cell\"]}")).getOrThrow();
        helper.assertTrue(form.wears(FormType.RIVET) && form.suit() == FormType.RIVET && form.capacity(FormType.RIVET) == 300_000, "worn since before: " + form);
        helper.succeed();
    }

    private static void energy(GameTestHelper helper) {
        ItemStack suit = suit(FULL);
        SuitData data = Gantry.data(suit).withOwner(Optional.of(UUID.randomUUID())).withModules(List.of(SuitModule.RESERVE_CELL, SuitModule.FOCUS_LENS, SuitModule.SOLAR_SKIN, SuitModule.ORE_SCANNER, SuitModule.COOLING_VENTS));
        helper.assertTrue(data.energy() == FULL && data.modules().size() == 5 && data.capacity() == 2_400_000 && through(SuitData.CODEC, data).equals(data), "saved: " + through(SuitData.CODEC, data));
        var wire = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        SuitData.STREAM_CODEC.encode(wire, data);
        helper.assertTrue(SuitData.STREAM_CODEC.decode(wire).equals(data), "sent");
        suit.set(ModComponents.SUIT, data);
        FormState form = FormState.NONE.withWorn(Optional.of(FormType.STARLING)).withSuit(suit, false);
        helper.assertTrue(through(FormState.CODEC.codec(), form).equals(form) && form.capacity(FormType.STARLING) == 2_400_000, "form saved: " + through(FormState.CODEC.codec(), form));
        FormState flying = form.withFlight(dev.scultech.form.FlightMode.BOOST).withCutting(true);
        FormState.STREAM_CODEC.encode(wire, flying);
        helper.assertTrue(FormState.STREAM_CODEC.decode(wire).equals(flying), "form sent");
        helper.assertTrue(through(FormState.CODEC.codec(), flying).equals(form), "flight and laser are not saved");

        Place s = new Place(helper);
        s.home(s.pad, FULL);
        s.step(PAD);
        s.pad.energy.set(50_000);
        s.toggle();
        s.equal(vitals(s.player).energy(), FULL, "worn");
        s.player = relog(helper, s.player);
        s.check(form(s.player).worn().isEmpty() && carried(s.player).isEmpty(), "not with them: " + form(s.player));
        s.equal(Gantry.data(s.pad.suit()).energy(), FULL, "a crash while the pad dressed them: back on its hooks");
        s.step(PAD);
        s.pad.energy.set(50_000);
        s.toggle();
        s.pass(DRESSED);
        int now = vitals(s.player).energy();
        s.check(now >= FULL - DRESSED * 15 && now < FULL, "after wearing it all the time: " + now);
        s.player = relog(helper, s.player);
        s.check(form(s.player).ready() && form(s.player).wears(FormType.STARLING) && vitals(s.player).energy() == now, "after login: " + form(s.player) + vitals(s.player));
        Forms.wear(s.player, null);
        s.pass(1);
        ItemStack item = s.player.getInventory().getNonEquipmentItems().stream().filter(Gantry::isSuit).findFirst().orElse(ItemStack.EMPTY);
        s.equal(Gantry.data(item).energy(), now, "as an item");
        s.check(Gantry.data(item).owner().isEmpty(), "an item belongs to nobody: " + Gantry.data(item));
        s.done();
    }

    private static void halfBuilt(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper.getLevel(), helper.absolutePos(PAD));
        for (int sections = 0; sections <= 8; sections++) {
            ItemStack suit = new ItemStack(Gantry.STARLING_SUIT.get());
            suit.set(ModComponents.SUIT, SuitData.core(FormType.STARLING).withSections(sections));
            pad.items.set(0, ItemResource.of(suit), 1);
            var tag = pad.saveWithFullMetadata(helper.getLevel().registryAccess());
            var copy = (GantryPadBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pad.getBlockPos(), pad.getBlockState(), tag, helper.getLevel().registryAccess());
            helper.assertTrue(ItemStack.matches(copy.suit(), suit) && Gantry.data(copy.suit()).sections() == sections, sections + " sections became " + Gantry.data(copy.suit()));
            helper.assertTrue(Gantry.data(suit).finished() == (sections == 8), sections + " sections finished?");
        }
        helper.succeed();
    }

    // ---- building

    private static void tick(GantryPadBlockEntity pad) {
        tick(pad.getLevel(), pad);
    }

    @SuppressWarnings("unchecked")
    private static void tick(Level level, GantryPadBlockEntity pad) {
        var ticker = pad.getBlockState().getTicker(level, (net.minecraft.world.level.block.entity.BlockEntityType<GantryPadBlockEntity>) pad.getType());
        ticker.tick(level, pad.getBlockPos(), pad.getBlockState(), pad);
    }

    private static void welds(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper.getLevel(), helper.absolutePos(PAD));
        Item plate = Components.CINDERSTEEL_PLATE.get(), thruster = Components.THRUSTER.get(), chip = Components.HOMING_CHIP.get();
        pad.items.set(0, ItemResource.of(Gantry.STARLING_SUIT.get()), 1);
        pad.items.set(1, ItemResource.of(plate), 20);
        pad.items.set(2, ItemResource.of(plate), 5);
        pad.items.set(3, ItemResource.of(Machines.IRON_PLATE.get()), 64); // left from a Rivet
        pad.items.set(4, ItemResource.of(thruster), 6);
        pad.items.set(5, ItemResource.of(chip), 8);
        tick(pad);
        helper.assertTrue(pad.status() == Status.NO_POWER && pad.progress() == 0, "without power: " + pad.status());
        // cindersteel, thrusters, chips, glass. Section 5 of the design.
        int[][] table = {{3, 1, 1, 0}, {3, 1, 1, 0}, {2, 0, 1, 0}, {5, 0, 1, 0}, {4, 2, 1, 0}, {3, 1, 1, 0}, {3, 1, 1, 0}, {2, 0, 1, 1}};
        int[] left = {25, 6, 8, 1};
        for (int section = 0; section < 8; section++) {
            if (section == 7) {
                pad.energy.set(200_000);
                tick(pad);
                helper.assertTrue(pad.status() == Status.MISSING && pad.progress() == 0 && pad.energy.getAmountAsInt() == 200_000, "no glass: " + pad.status());
                pad.items.set(6, ItemResource.of(Items.TINTED_GLASS), 1);
            }
            long used = 0;
            for (int tick = 1; tick <= 400; tick++) {
                pad.energy.set(1_000);
                tick(pad);
                used += 1_000 - pad.energy.getAmountAsInt();
                helper.assertTrue(pad.status() == Status.WELDING && Gantry.data(pad.suit()).sections() == (tick < 400 ? section : section + 1), "section " + section + " at " + tick + ": " + pad.status() + Gantry.data(pad.suit()));
            }
            helper.assertTrue(used == 200_000, "section " + section + " took " + used + " FE");
            for (int i = 0; i < 4; i++) left[i] -= table[section][i];
            int[] now = {count(pad, plate), count(pad, thruster), count(pad, chip), count(pad, Items.TINTED_GLASS)};
            int[] expected = {left[0], left[1], left[2], 0};
            helper.assertTrue(java.util.Arrays.equals(now, expected), "after section " + section + ": " + java.util.Arrays.toString(now) + ", expected " + java.util.Arrays.toString(expected));
        }
        helper.assertTrue(left[0] == 0 && left[1] == 0 && left[2] == 0 && left[3] == 0, "the table adds up");
        helper.assertTrue(count(pad, Machines.IRON_PLATE.get()) == 64 && Gantry.data(pad.suit()).finished() && Gantry.data(pad.suit()).energy() == 0, "iron plates are not its business");
        pad.energy.set(200_000);
        tick(pad);
        helper.assertTrue(pad.status() == Status.CHARGING && Gantry.data(pad.suit()).energy() == 5_000, "charges: " + pad.status());
        helper.succeed();
    }

    private static int count(GantryPadBlockEntity pad, Item item) {
        int sum = 0;
        for (int i = 0; i < pad.items.size(); i++) sum += pad.items.getResource(i).is(item) ? pad.items.getAmountAsInt(i) : 0;
        return sum;
    }

    private static int insert(GantryPadBlockEntity pad, Item item, int count) {
        try (Transaction transaction = Transaction.openRoot()) {
            int inserted = pad.supply.insert(ItemResource.of(item), count, transaction);
            transaction.commit();
            return inserted;
        }
    }

    private static void supplies(GameTestHelper helper) {
        Place s = new Place(helper);
        List<Item> rivet = List.of(Machines.IRON_PLATE.get(), Machines.SERVO.get(), Items.GLASS_PANE);
        List<Item> starling = List.of(Components.CINDERSTEEL_PLATE.get(), Components.THRUSTER.get(), Components.HOMING_CHIP.get(), Items.TINTED_GLASS);
        s.pad.items.set(0, ItemResource.of(new ItemStack(Gantry.RIVET_SUIT.get())), 1);
        for (Item item : rivet) s.equal(insert(s.pad, item, 3), 3, item + " for a Rivet");
        for (Item item : starling) s.equal(insert(s.pad, item, 3), 0, item + " for a Rivet");
        s.pad.items.set(0, ItemResource.of(Gantry.STARLING_SUIT.get()), 1);
        for (Item item : rivet) s.equal(insert(s.pad, item, 3), 0, item + " for a Starling");
        // The leftovers lie in slots 1, 4 and 5. A player takes them out.
        s.player.openMenu(s.pad);
        GantryMenu menu = (GantryMenu) s.player.containerMenu;
        menu.clicked(1, 0, ContainerInput.QUICK_MOVE, s.player);
        s.equal(s.player.getInventory().countItem(Machines.IRON_PLATE.get()), 3, "taken out");
        s.equal(insert(s.pad, Components.THRUSTER.get(), 1), 0, "a thruster where servos lie");
        menu.clicked(4, 0, ContainerInput.QUICK_MOVE, s.player);
        menu.clicked(5, 0, ContainerInput.QUICK_MOVE, s.player);
        for (Item item : rivet) s.equal(s.player.getInventory().countItem(item), 3, item + " taken out");
        for (Item item : starling) s.equal(insert(s.pad, item, 3), 3, item + " for a Starling");
        s.equal(insert(s.pad, Components.CINDERSTEEL_PLATE.get(), 1_000), 64 - 3, "one stack of plates");
        try (Transaction transaction = Transaction.openRoot()) {
            s.equal(s.pad.supply.extract(ItemResource.of(Components.THRUSTER.get()), 1, transaction), 0, "nothing comes out by pipe");
        }
        s.done();
    }

    private static void modules(GameTestHelper helper) {
        Place s = new Place(helper);
        for (SuitModule module : List.of(SuitModule.LEAP_JETS, SuitModule.RESERVE_CELL, SuitModule.FOCUS_LENS, SuitModule.SOLAR_SKIN, SuitModule.ORE_SCANNER, SuitModule.COOLING_VENTS, SuitModule.SEALED_HELMET)) {
            s.player.getInventory().add(new ItemStack(Gantry.MODULES.get(module).get()));
        }
        s.pad.items.set(0, ItemResource.of(suit(FULL)), 1);
        s.player.openMenu(s.pad);
        GantryMenu menu = (GantryMenu) s.player.containerMenu;
        int hotbar = menu.slots.size() - GantryMenu.PLACES - 9;
        for (int i = 0; i < 7; i++) menu.clicked(hotbar + i, 0, ContainerInput.QUICK_MOVE, s.player);
        List<SuitModule> in = Gantry.data(s.pad.suit()).modules();
        s.check(in.equals(List.of(SuitModule.RESERVE_CELL, SuitModule.FOCUS_LENS, SuitModule.SOLAR_SKIN, SuitModule.ORE_SCANNER, SuitModule.COOLING_VENTS)), "five, and no Leap Jets: " + in);
        s.equal(Gantry.data(s.pad.suit()).capacity(), 2_400_000, "capacity");
        s.equal(Gantry.data(s.pad.suit()).energy(), FULL, "energy");
        s.done();
    }

    // ---- calling

    private static void pad(GameTestHelper helper) {
        Place s = new Place(helper);
        s.pad.items.set(0, ItemResource.of(suit(100_000)), 1);
        s.pad.energy.set(50_000);
        s.diamonds();
        s.step(PAD);
        s.toggle();
        s.audit("dressing");
        s.check(s.playing(SceneType.STARLING_DRESS) && s.pad.suit().isEmpty(), "" + form(s.player));
        s.equal(s.pad.energy.getAmountAsInt(), 40_000, "paid by the pad");
        s.equal(vitals(s.player).energy(), 100_000, "not by the suit");
        Home home = s.player.getExistingDataOrNull(ModAttachments.GUEST);
        s.check(home != null && home.pad().equals(s.pad.getBlockPos()) && !s.player.hasData(ModAttachments.HOME) && Gantry.data(carried(s.player)).owner().isEmpty(), "at home here, without a link: " + home);
        s.pass(60);
        float health = s.player.getHealth();
        s.player.hurtServer(s.player.level(), s.player.damageSources().lava(), 8F);
        s.check(s.player.getHealth() == health && s.playing(SceneType.STARLING_DRESS), "safe while it is put on: " + s.player.getHealth());
        s.pass(DRESSED - 60);
        s.check(form(s.player).ready(), "worn: " + form(s.player));
        s.player.hurtServer(s.player.level(), s.player.damageSources().lava(), 8F);
        s.check(s.player.getHealth() < health, "and not any longer");
        // Hung up on another pad: that is its home now.
        GantryPadBlockEntity other = s.pad(helper.getLevel(), helper.absolutePos(OTHER));
        s.step(OTHER);
        s.toggle();
        s.check(s.playing(SceneType.STARLING_LEAVE), "" + form(s.player));
        s.pass(30);
        s.audit("on the other pad");
        s.check(!other.suit().isEmpty() && s.pad.suit().isEmpty() && s.armoured(), "to the pad they stand on");
        s.step(new BlockPos(7, 0, 7));
        s.toggle();
        s.check(form(s.player).equals(FormState.NONE) && !other.suit().isEmpty(), "nobody calls without a link: " + form(s.player));
        press(s.player, other, GantryMenu.LINK);
        s.toggle();
        s.pass(DRESSED);
        s.toggle();
        s.pass(30);
        s.check(!other.suit().isEmpty() && form(s.player).worn().isEmpty(), "back to the new home");
        s.done();
    }

    private static void far(GameTestHelper helper) {
        Place s = new Place(helper);
        s.home(s.pad, 500_000);
        s.diamonds();
        s.player.setPos(s.player.position().add(6_000, 100, 0));
        s.toggle();
        s.audit("called");
        s.check(s.playing(SceneType.STARLING_CALL) && s.pad.suit().isEmpty(), "" + form(s.player));
        s.equal(vitals(s.player).energy(), 500_000 - CALL, "price");
        Vec3 way = form(s.player).scene().orElseThrow().anchor().subtract(s.player.position());
        s.check(way.length() <= 48 && way.x < -30 && way.y > 0, "from the west, and not from where exactly: " + way);
        s.pass(79);
        s.check(!form(s.player).ready(), "after 79 ticks");
        s.pass(1);
        s.check(form(s.player).ready() && s.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) == 20, "after 80 ticks: " + form(s.player));
        s.toggle();
        s.audit("leaving");
        s.pass(30);
        s.audit("gone");
        s.check(!s.pad.suit().isEmpty() && s.armoured() && form(s.player).worn().isEmpty() && !form(s.player).stowed(), "home again: " + form(s.player));
        s.equal(Gantry.data(s.pad.suit()).energy(), 500_000 - CALL - 100 * 15, "energy after ten bills");
        s.done();
    }

    /** Nobody and no other test is near it. */
    private static BlockPos remote(ServerLevel level, BlockPos near) {
        ChunkPos chunk = new ChunkPos((near.getX() >> 4) + 60, (near.getZ() >> 4) + 7);
        level.setChunkForced(chunk.x(), chunk.z(), true);
        return chunk.getMiddleBlockPosition(100);
    }

    private static void forced(ServerLevel level, BlockPos pos, boolean on) {
        level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, on);
    }

    private static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    private static ItemStack at(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof GantryPadBlockEntity pad ? pad.suit() : ItemStack.EMPTY;
    }

    private static void unloaded(GameTestHelper helper) {
        Place s = new Place(helper);
        ServerLevel level = helper.getLevel();
        BlockPos pos = remote(level, helper.absolutePos(PAD));
        s.home(build(level, pos), 500_000);
        s.diamonds();
        forced(level, pos, false);
        boolean[] waits = {false};
        helper.onEachTick(() -> {
            if (!s.player.hasDisconnected() && !waits[0]) tick(s.player);
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(!loaded(level, pos), "still loaded"))
                .thenExecute(() -> {
                    s.toggle();
                    s.check(form(s.player).scene().isEmpty() && !loaded(level, pos), "waited for the chunk on the spot");
                    s.check(s.armoured(), "armour off before anything comes");
                })
                .thenWaitUntil(() -> helper.assertTrue(s.playing(SceneType.STARLING_CALL), "nothing comes: " + form(s.player)))
                .thenExecute(() -> {
                    s.check(loaded(level, pos) && at(level, pos).isEmpty() && carried(s.player).is(Gantry.STARLING_SUIT.get()), "not moved");
                    s.equal(vitals(s.player).energy(), 500_000 - CALL, "price");
                })
                .thenWaitUntil(() -> helper.assertTrue(form(s.player).ready(), "not worn yet"))
                .thenWaitUntil(() -> helper.assertTrue(!loaded(level, pos), "the ticket does not run out"))
                .thenExecute(() -> {
                    s.toggle();
                    waits[0] = true; // the ticks of a test are far shorter than real ones, the disk is not faster
                })
                .thenWaitUntil(() -> helper.assertTrue(loaded(level, pos), "nobody wakes the home"))
                .thenExecute(() -> waits[0] = false)
                .thenWaitUntil(() -> helper.assertTrue(form(s.player).scene().isEmpty(), "still leaving"))
                .thenExecute(() -> {
                    s.check(!at(level, pos).isEmpty() && carried(s.player).isEmpty() && !form(s.player).stowed() && s.armoured(), "not home: " + form(s.player));
                    Tests.remove(s.player);
                })
                .thenSucceed();
    }

    /** Nothing loads while a test holds up the server, so nobody answers. */
    private static void silent(GameTestHelper helper) {
        Place s = new Place(helper);
        s.home(s.pad, 500_000);
        s.diamonds();
        Home home = s.player.getExistingDataOrNull(ModAttachments.HOME);
        s.player.setData(ModAttachments.HOME, new Home(home.dimension(), home.pad().offset(20_000, 0, 20_000), home.suit()));
        s.toggle();
        s.pass(200);
        s.audit("no answer");
        s.check(form(s.player).equals(form(s.player).withScene(Optional.empty())) && !s.pad.suit().isEmpty() && s.armoured() && s.player.hasData(ModAttachments.HOME), "nothing changed: " + form(s.player));
        s.player.setData(ModAttachments.HOME, home);
        s.toggle();
        s.check(s.playing(SceneType.STARLING_CALL), "asked again");
        s.done();
    }

    /** It stays where it is while its owner is in another dimension, but flies home from there. */
    private static void dimension(GameTestHelper helper) {
        Place s = new Place(helper);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos pos = remote(nether, helper.absolutePos(PAD));
        s.home(build(nether, pos), 500_000);
        ItemStack beacon = at(nether, pos).copy();
        beacon.set(ModComponents.SUIT, Gantry.data(beacon).withModules(List.of(SuitModule.REFLEX_BEACON)));
        nether.getBlockEntity(pos, Gantry.PAD_ENTITY.get()).orElseThrow().items.set(0, ItemResource.of(beacon), 1);
        ItemStack waiting = at(nether, pos).copy();
        Home far = s.player.getData(ModAttachments.HOME);
        s.diamonds();
        s.toggle();
        s.pass(120);
        s.player.damageCooldownTime = 0;
        s.player.setHealth(4F);
        s.player.hurtServer(helper.getLevel(), s.player.damageSources().generic(), 1F);
        s.pass(120);
        s.check(form(s.player).equals(FormState.NONE) && s.armoured() && far.equals(s.player.getExistingDataOrNull(ModAttachments.HOME)), "it came, or was forgotten: " + form(s.player));
        s.check(ItemStack.matches(at(nether, pos), waiting), "changed on its pad: " + at(nether, pos).getComponentsPatch());
        // Called in its own dimension, then its home is in the other one.
        s.player.setHealth(20F);
        nether.getBlockEntity(pos, Gantry.PAD_ENTITY.get()).orElseThrow().items.set(0, ItemResource.EMPTY, 0);
        s.home(s.pad, 500_000);
        s.toggle();
        s.check(s.playing(SceneType.STARLING_CALL), "nothing comes: " + form(s.player));
        s.pass(120);
        s.check(form(s.player).ready(), "not worn yet");
        s.player.setData(ModAttachments.HOME, new Home(Level.NETHER, pos, s.player.getData(ModAttachments.HOME).suit()));
        helper.onEachTick(() -> {
            if (!s.player.hasDisconnected()) tick(s.player);
        });
        s.toggle();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(form(s.player).scene().isEmpty(), "still leaving"))
                .thenExecute(() -> {
                    s.check(!at(nether, pos).isEmpty() && carried(s.player).isEmpty() && s.armoured(), "not home: " + form(s.player));
                    forced(nether, pos, false);
                    Tests.remove(s.player);
                })
                .thenSucceed();
    }

    private static void refused(GameTestHelper helper) {
        Place s = new Place(helper);
        s.diamonds();
        s.toggle();
        s.check(form(s.player).equals(FormState.NONE), "there is no suit: " + form(s.player));
        s.home(s.pad, CALL - 1);
        s.toggle();
        s.audit("no power");
        s.check(form(s.player).scene().isEmpty() && !s.pad.suit().isEmpty() && s.player.hasData(ModAttachments.HOME), "24,999 FE");
        ItemStack cursed = new ItemStack(Items.DIAMOND_HELMET);
        cursed.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE), 1);
        s.player.setItemSlot(EquipmentSlot.HEAD, cursed);
        s.home(s.pad, CALL);
        s.toggle();
        s.toggle();
        s.audit("cursed");
        s.check(form(s.player).scene().isEmpty() && s.armoured(), "Curse of Binding");
        s.diamonds();
        s.toggle();
        s.check(s.playing(SceneType.STARLING_CALL) && vitals(s.player).energy() == 0, "exactly enough");
        s.pass(100);
        s.check(form(s.player).ready(), "worn, though empty: " + form(s.player));
        // Not its home any more: someone hung another one there.
        s.reset();
        s.home(s.pad, FULL);
        s.pad.items.set(0, ItemResource.of(suit(FULL)), 1);
        s.toggle();
        s.check(form(s.player).equals(FormState.NONE.withVigor(form(s.player).vigor())) && !s.player.hasData(ModAttachments.HOME) && !s.pad.suit().isEmpty(), "somebody else's: " + form(s.player));
        s.home(s.pad, FULL);
        helper.setBlock(PAD, Blocks.AIR);
        s.toggle();
        s.check(form(s.player).scene().isEmpty() && !s.player.hasData(ModAttachments.HOME), "the pad is gone");
        s.done();
    }

    private static void fullInventory(GameTestHelper helper) {
        Place s = new Place(helper);
        s.home(s.pad, FULL);
        s.diamonds();
        for (int i = 0; i < 36; i++) s.player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        s.toggle();
        s.audit("asked first");
        s.check(form(s.player).scene().isEmpty() && !s.pad.suit().isEmpty() && s.armoured(), "asked first: " + form(s.player));
        s.pass(5);
        s.toggle();
        s.audit("agreed");
        s.check(s.playing(SceneType.STARLING_CALL), "agreed: " + form(s.player));
        s.equal(s.dropped().size(), 4, "pieces on the ground");
        s.done();
    }

    private static void turned(GameTestHelper helper) {
        Place s = new Place(helper);
        s.dressed(500_000);
        s.pass(40);
        s.toggle();
        s.audit("turned around");
        s.pass(19);
        s.check(!form(s.player).scene().isEmpty(), "over too early");
        s.pass(1);
        s.audit("back");
        s.check(form(s.player).scene().isEmpty() && form(s.player).worn().isEmpty() && !form(s.player).stowed() && !s.pad.suit().isEmpty() && s.armoured(), "back: " + form(s.player));
        // Back and forth for longer than a ticket lasts.
        s.toggle();
        s.pass(40);
        for (int i = 0; i < 40; i++) {
            s.toggle();
            s.pass(i % 2 == 0 ? 10 : 20);
            s.audit("round " + i);
            s.check(!form(s.player).scene().isEmpty(), "ended in round " + i);
        }
        s.pass(DRESSED);
        s.check(form(s.player).ready(), "worn at last: " + form(s.player));
        s.toggle();
        s.pass(10);
        s.toggle();
        s.pass(10);
        s.audit("stays after all");
        s.check(form(s.player).ready() && s.pad.suit().isEmpty(), "leaving turned around: " + form(s.player));
        // The home breaks while the parts go back to it.
        s.reset();
        s.dressed(500_000);
        s.pass(40);
        s.toggle();
        helper.setBlock(PAD, Blocks.AIR);
        s.pass(20);
        s.audit("no home");
        s.check(form(s.player).carries(FormType.STARLING) && s.armoured(), "with them: " + form(s.player));
        s.done();
    }

    private static void beacon(Place s) {
        s.home(s.pad, 500_000);
        ItemStack suit = s.pad.items.getResource(0).toStack(1);
        suit.set(ModComponents.SUIT, Gantry.data(suit).withModules(List.of(SuitModule.REFLEX_BEACON)));
        s.pad.items.set(0, ItemResource.of(suit), 1);
        s.diamonds();
    }

    private static void hurt(Place s, float health) {
        s.player.damageCooldownTime = 0;
        s.player.setHealth(health);
        s.player.hurtServer(s.player.level(), s.player.damageSources().magic(), 1F);
    }

    private static void reflex(GameTestHelper helper) {
        Place s = new Place(helper);
        s.home(s.pad, 500_000);
        hurt(s, 5F);
        s.pass(2);
        s.check(s.playing(null) && !s.pad.suit().isEmpty(), "came without a beacon");
        s.reset();
        beacon(s);
        s.player.setHealth(20F);
        hurt(s, 12F);
        s.pass(2);
        s.check(s.playing(null), "came although they were well");
        pass(s.player, 20 * 30); // the beacon rests after the first try
        hurt(s, 5F);
        s.check(s.armoured(), "undressed in the middle of a hit");
        s.pass(1);
        s.check(s.playing(SceneType.STARLING_CALL), "did not come: " + form(s.player));
        s.audit("on the way");
        s.player.setHealth(20F);
        s.player.damageCooldownTime = 0;
        s.player.causeFallDamage(12, 1F, s.player.damageSources().fall());
        s.check(s.player.getHealth() == 20F, "fell on the way: " + s.player.getHealth());
        s.pass(38);
        s.check(!form(s.player).ready(), "faster than twice");
        s.pass(4);
        s.check(form(s.player).ready() && form(s.player).wears(FormType.STARLING), "not worn after two seconds: " + form(s.player));
        // Sent away it does not come right back.
        s.toggle();
        s.pass(60);
        s.audit("sent away");
        hurt(s, 5F);
        s.pass(2);
        s.check(s.playing(null), "came back at once: " + form(s.player));
        s.pass(20 * 30);
        hurt(s, 5F);
        s.pass(2);
        s.check(s.playing(SceneType.STARLING_CALL), "never again: " + form(s.player));
        s.done();
    }

    /** Whatever takes them out of it, nothing arrives later. */
    private static void pending(GameTestHelper helper) {
        Place s = new Place(helper);
        for (String way : new String[] {"logout", "dimension", "command"}) {
            s.reset();
            s.home(s.pad, FULL);
            s.diamonds();
            Home home = s.player.getExistingDataOrNull(ModAttachments.HOME);
            s.player.setData(ModAttachments.HOME, new Home(home.dimension(), home.pad().offset(20_000, 0, 30_000), home.suit()));
            s.toggle();
            s.pass(2);
            leave(s, way);
            s.player.setData(ModAttachments.HOME, home); // loaded: it would come in the next tick
            s.pass(5);
            s.audit(way);
            s.check(form(s.player).scene().isEmpty() && !s.pad.suit().isEmpty(), way + ": came anyway, " + form(s.player));
        }
        s.done();
    }

    private static void withYou(GameTestHelper helper) {
        Place s = new Place(helper);
        s.waiting();
        s.audit("waiting");
        s.check(!Forms.bond(s.player, new Genome(Strain.STALKER, 1, 0), 1_000, s.pad.getBlockPos()) && !Forms.host(s.player, FormType.REAVER, 0), "no symbiote next to it");
        s.pass(30);
        int energy = Gantry.data(carried(s.player)).energy();
        s.toggle();
        s.audit("comes");
        s.check(s.playing(SceneType.STARLING_CALL) && vitals(s.player).energy() == energy - CALL, "from beside them: " + form(s.player));
        s.pass(DRESSED);
        s.toggle();
        s.pass(30);
        s.audit("home is free again");
        s.check(!s.pad.suit().isEmpty(), "home: " + form(s.player));

        s.reset();
        s.waiting();
        s.step(PAD);
        s.toggle();
        s.audit("hung up");
        s.check(!s.pad.suit().isEmpty() && !form(s.player).stowed(), "hung up on an empty pad: " + form(s.player));
        s.step(new BlockPos(7, 0, 7));
        s.toggle();
        s.check(s.playing(SceneType.STARLING_CALL), "and called from there");

        s.reset();
        s.waiting();
        s.player.setShiftKeyDown(true);
        s.toggle();
        s.player.setShiftKeyDown(false);
        s.pass(1);
        s.audit("as an item");
        s.check(!form(s.player).stowed() && s.player.getInventory().countItem(Gantry.STARLING_SUIT.get()) == 1 && !s.player.hasData(ModAttachments.HOME), "sneaking: " + form(s.player));
        ItemStack item = s.player.getInventory().getNonEquipmentItems().stream().filter(Gantry::isSuit).findFirst().orElseThrow();
        s.check(Gantry.data(item).owner().isEmpty(), "an item belongs to nobody");
        s.toggle();
        s.check(form(s.player).scene().isEmpty(), "nobody calls an item");

        s.reset();
        s.waiting();
        ItemStack poor = carried(s.player).copy();
        poor.set(ModComponents.SUIT, Gantry.data(poor).withEnergy(CALL - 1));
        ModAttachments.setWardrobe(s.player, new Wardrobe(poor, List.of()));
        s.toggle();
        s.audit("no power");
        s.check(form(s.player).carries(FormType.STARLING) && form(s.player).scene().isEmpty(), "24,999 FE: " + form(s.player));
        s.done();
    }

    // ---- never lost, never doubled

    private static void leave(Place s, String way) {
        switch (way) {
            case "logout" -> EventHooks.firePlayerLoggedOut(s.player);
            case "dimension" -> EventHooks.firePlayerChangedDimensionEvent(s.player, Level.OVERWORLD, Level.NETHER);
            case "command" -> Forms.interrupt(s.player);
            case "relog" -> s.player = relog(s.helper, s.player);
            case "death" -> {
                s.die("death");
                s.pass(3);
                s.audit("dead");
                s.respawn();
            }
            default -> throw new IllegalArgumentException(way);
        }
    }

    private static void everyTick(GameTestHelper helper, String way) {
        Place s = new Place(helper);
        for (SceneType type : new SceneType[] {SceneType.STARLING_CALL, SceneType.STARLING_LEAVE}) {
            for (int tick = 0; tick <= type.length; tick++) {
                String when = type + " at " + tick + ", " + way;
                s.reset();
                s.dressed(FULL);
                if (type == SceneType.STARLING_LEAVE) {
                    s.pass(DRESSED);
                    s.toggle();
                }
                s.pass(tick);
                s.audit("before " + when);
                leave(s, way);
                s.audit(when);
                s.pass(1);
                s.audit("a tick after " + when);
                s.check(form(s.player).scene().isEmpty(), when + ": still playing, " + form(s.player));
                if (!way.equals("death")) {
                    boolean worn = type == SceneType.STARLING_CALL && tick == type.length, home = type == SceneType.STARLING_LEAVE && tick == type.length;
                    s.check(worn ? form(s.player).wears(FormType.STARLING) : home ? !s.pad.suit().isEmpty() : form(s.player).carries(FormType.STARLING), when + ": " + form(s.player));
                    s.check(worn || s.armoured(), when + ": armour is not back on");
                }
            }
        }
        s.done();
    }

    private static void keeping(GameTestHelper helper, boolean keep, Runnable test) {
        var rules = helper.getLevel().getGameRules();
        boolean before = rules.get(GameRules.KEEP_INVENTORY);
        rules.set(GameRules.KEEP_INVENTORY, keep, helper.getLevel().getServer());
        try {
            test.run();
        } finally {
            rules.set(GameRules.KEEP_INVENTORY, before, helper.getLevel().getServer());
        }
    }

    private static void deaths(GameTestHelper helper, boolean keep) {
        Place s = new Place(helper);
        for (String state : new String[] {"worn", "coming", "waiting"}) {
            for (String home : new String[] {"free", "taken", "broken", "unloaded"}) {
                String when = state + ", home " + home;
                s.reset();
                switch (state) {
                    case "worn" -> s.worn();
                    case "waiting" -> s.waiting();
                    default -> {
                        s.dressed(FULL);
                        s.pass(30);
                    }
                }
                Home known = s.player.getExistingDataOrNull(ModAttachments.HOME);
                switch (home) {
                    case "taken" -> s.pad.items.set(0, ItemResource.of(rivet()), 1);
                    case "broken" -> helper.setBlock(GantryPadBlock.armPos(PAD, helper.getBlockState(PAD), true), Blocks.AIR);
                    case "unloaded" -> s.player.setData(ModAttachments.HOME, new Home(known.dimension(), known.pad().offset(30_000, 0, 0), known.suit()));
                    default -> {}
                }
                s.die(when);
                s.pass(3);
                s.audit(when + ", dead");
                boolean flown = !keep && home.equals("free"), on = keep && state.equals("worn");
                s.check(s.dropped().stream().noneMatch(item -> Gantry.isSuit(item.getItem())), when + ": it never drops");
                s.check(flown == s.pad.suit().is(Gantry.STARLING_SUIT.get()), when + ": at home " + s.pad.suit());
                s.respawn();
                s.pass(2);
                s.audit(when + ", respawned");
                s.check(on ? form(s.player).wears(FormType.STARLING) : flown ? !form(s.player).stowed() && form(s.player).worn().isEmpty() : form(s.player).carries(FormType.STARLING), when + ", respawned: " + form(s.player));
                s.check(s.player.hasData(ModAttachments.HOME), when + ": forgot where home is");
                if (flown) {
                    s.toggle();
                    s.check(s.playing(SceneType.STARLING_CALL), when + ": does not come back after the respawn");
                }
                if (home.equals("broken")) build(helper.getLevel(), s.pad.getBlockPos());
            }
        }
        s.done();
    }

    /** The menu of the pad: taken off by hand. */
    private static void takeOff(Place s, ServerPlayer player) {
        player.openMenu(s.pad);
        player.containerMenu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
        player.closeContainer();
    }

    private static void owner(GameTestHelper helper) {
        Place s = new Place(helper);
        s.home(s.pad, FULL);
        s.pad.energy.set(50_000);
        ServerPlayer owner = s.player, stranger = Tests.player(helper, new BlockPos(1, 0, 7), "stranger");
        s.check(s.pad.canDress(stranger) == Answer.NOT_YOURS && s.pad.canDress(owner) == Answer.READY, "canDress: " + s.pad.canDress(stranger));
        s.player = stranger;
        s.step(PAD);
        s.toggle();
        Forms.dressAt(stranger, s.pad.getBlockPos(), s.pad);
        s.check(form(stranger).equals(FormState.NONE) && !s.pad.suit().isEmpty() && s.pad.energy.getAmountAsInt() == 50_000, "a stranger: " + form(stranger));
        takeOff(s, stranger);
        s.pass(1);
        ItemStack item = stranger.getInventory().getNonEquipmentItems().stream().filter(Gantry::isSuit).findFirst().orElse(ItemStack.EMPTY);
        s.check(!item.isEmpty() && s.pad.suit().isEmpty() && Gantry.data(item).owner().isEmpty(), "taken off, it is nobody's: " + Gantry.data(item));
        stranger.getInventory().clearContent();
        s.pad.items.set(0, ItemResource.of(item), 1);
        s.pad.energy.set(50_000);
        s.toggle();
        s.pass(DRESSED);
        s.check(form(stranger).wears(FormType.STARLING), "whoever puts it on wears it: " + form(stranger));
        s.check(Gantry.data(carried(stranger)).owner().isEmpty() && !stranger.hasData(ModAttachments.HOME), "but has no link");
        Calling.link(stranger);
        s.check(Gantry.data(carried(stranger)).owner().equals(Optional.of(stranger.getUUID())) && Calling.linked(stranger, carried(stranger)), "until they ask for it");
        s.toggle();
        s.pass(30);
        s.check(!s.pad.suit().isEmpty(), "hung up: " + form(stranger));
        Forms.toggle(owner);
        s.check(form(owner).scene().isEmpty() && !owner.hasData(ModAttachments.HOME) && !s.pad.suit().isEmpty(), "the one before cannot call it any more: " + form(owner));
        Tests.remove(owner);
        s.done();
    }

    private static void press(ServerPlayer player, GantryPadBlockEntity pad, int button) {
        player.openMenu(pad);
        ((GantryMenu) player.containerMenu).clickMenuButton(player, button);
        player.closeContainer();
    }

    /** Asked for, kept through death and logging out, given up from anywhere, and never two at once. */
    private static void link(GameTestHelper helper) {
        Place s = new Place(helper);
        ItemStack suit = suit(FULL);
        UUID id = Gantry.data(suit).id().orElseThrow();
        s.pad.items.set(0, ItemResource.of(suit), 1);
        s.pad.energy.set(100_000);
        s.diamonds();
        s.step(PAD);
        s.toggle();
        s.pass(DRESSED);
        s.step(new BlockPos(7, 0, 7));
        s.toggle();
        s.pass(30);
        s.audit("back without a link");
        s.check(Gantry.data(s.pad.suit()).id().equals(Optional.of(id)) && Gantry.data(s.pad.suit()).owner().isEmpty(), "the same one, and free: " + Gantry.data(s.pad.suit()));
        s.toggle();
        s.check(form(s.player).equals(FormState.NONE), "no link, no call: " + form(s.player));

        press(s.player, s.pad, GantryMenu.LINK);
        s.check(Calling.linked(s.player, s.pad.suit()) && Gantry.data(s.pad.suit()).owner().equals(Optional.of(s.player.getUUID())), "linked: " + Gantry.data(s.pad.suit()));
        ServerPlayer stranger = Tests.player(helper, new BlockPos(1, 0, 7), "stranger");
        press(stranger, s.pad, GantryMenu.LINK);
        press(stranger, s.pad, GantryMenu.UNLINK);
        s.check(!stranger.hasData(ModAttachments.HOME) && Calling.linked(s.player, s.pad.suit()) && s.pad.canDress(stranger) == Answer.NOT_YOURS, "one link for each suit");
        s.player = relog(helper, s.player);
        s.check(Calling.linked(s.player, s.pad.suit()), "after logging in");
        s.toggle();
        s.check(s.playing(SceneType.STARLING_CALL), "it comes: " + form(s.player));
        s.pass(DRESSED);
        s.toggle();
        s.pass(30);
        for (Item piece : DIAMONDS) s.player.setItemSlot(new ItemStack(piece).get(net.minecraft.core.component.DataComponents.EQUIPPABLE).slot(), ItemStack.EMPTY);
        s.die("linked");
        s.respawn();
        s.check(Calling.linked(s.player, s.pad.suit()), "after death");
        s.toggle();
        s.pass(DRESSED);
        s.check(form(s.player).wears(FormType.STARLING), "and it comes: " + form(s.player));

        Calling.unlink(s.player);
        s.check(!s.player.hasData(ModAttachments.HOME) && Gantry.data(carried(s.player)).owner().isEmpty() && form(s.player).wears(FormType.STARLING), "given up while they wear it");
        Calling.link(s.player);
        s.check(Calling.linked(s.player, carried(s.player)), "and back again");
        s.toggle();
        s.pass(30);
        s.check(!s.pad.suit().isEmpty(), "home");
        Calling.unlink(s.player);
        s.toggle();
        s.check(form(s.player).equals(FormState.NONE), "given up from far away: " + form(s.player));
        helper.runAfterDelay(3, () -> {
            s.check(Gantry.data(s.pad.suit()).owner().isEmpty() && s.pad.canDress(stranger) == Answer.READY, "free for everybody: " + Gantry.data(s.pad.suit()));
            press(stranger, s.pad, GantryMenu.LINK);
            s.check(Calling.linked(stranger, s.pad.suit()), "the next one");
            Tests.remove(stranger);
            s.done();
        });
    }

    private static void returns(GameTestHelper helper) {
        Place s = new Place(helper);
        s.pad.energy.set(100_000);
        s.worn();
        s.step(PAD);
        s.toggle();
        s.pass(30);
        s.check(!s.pad.suit().isEmpty() && form(s.player).worn().isEmpty(), "hung up: " + form(s.player));
        helper.onEachTick(() -> {
            if (!s.player.hasDisconnected()) tick(s.player);
        });
        helper.runAfterDelay(30, () -> {
            s.check(form(s.player).scene().isEmpty() && !s.pad.suit().isEmpty(), "jumped back at them: " + form(s.player));
            s.step(new BlockPos(7, 0, 7));
        });
        helper.runAfterDelay(33, () -> s.step(PAD));
        helper.runAfterDelay(50, () -> {
            s.check(s.playing(SceneType.STARLING_DRESS) && s.pad.suit().isEmpty(), "stepped on again: " + form(s.player));
            s.audit("again");
            s.done();
        });
    }

    /** The pad was saved with it, the player as well. */
    private static void crash(GameTestHelper helper) {
        Place s = new Place(helper);
        s.worn();
        ItemStack copy = carried(s.player).copy();
        s.pad.items.set(0, ItemResource.of(copy), 1);
        tick(s.pad);
        s.audit("recognised");
        s.check(form(s.player).wears(FormType.STARLING) && s.pad.suit().isEmpty(), "theirs is the real one");
        s.pad.items.set(0, ItemResource.of(suit(5)), 1);
        tick(s.pad);
        s.check(!s.pad.suit().isEmpty(), "another Starling stays");
        s.pad.items.set(0, ItemResource.of(copy), 1);
        s.toggle();
        s.pass(30);
        s.equal(s.count(Gantry.STARLING_SUIT.get()), 1, "sent home to its own copy");
        s.check(!s.pad.suit().isEmpty() && !form(s.player).stowed(), "home: " + form(s.player));

        // Handed over as an item before the pad was ever loaded again: the copy there is not for calling.
        s.reset();
        s.waiting();
        Home home = s.player.getExistingDataOrNull(ModAttachments.HOME);
        s.check(home != null, "no home");
        s.player.setShiftKeyDown(true);
        s.toggle();
        s.player.setShiftKeyDown(false);
        s.pad.items.set(0, ItemResource.of(copy), 1);
        s.toggle();
        s.check(form(s.player).scene().isEmpty() && carried(s.player).isEmpty(), "called a copy: " + form(s.player));
        s.done();
    }

    /** The real one is with them, not worn, and would be hung up elsewhere next: then nobody could tell which is which. */
    private static void loginCopy(GameTestHelper helper) {
        Place s = new Place(helper);
        s.waiting();
        s.player = relog(helper, s.player);
        s.pad.items.set(0, ItemResource.of(carried(s.player).copy()), 1);
        s.pass(2);
        s.check(s.pad.suit().isEmpty() && !carried(s.player).isEmpty(), "the copy is still there: " + s.pad.suit());
        s.done();
    }

    /** Copied in creative, with the same id. Neither is anybody's leftover. */
    private static void clones(GameTestHelper helper) {
        Place s = new Place(helper);
        ItemStack first = suit(1_000), second = first.copy();
        GantryPadBlockEntity other = s.pad(helper.getLevel(), helper.absolutePos(OTHER));
        s.check(s.pad.dock(first) && other.dock(second), "not docked");
        s.pad.energy.set(50_000);
        s.step(PAD);
        s.toggle();
        s.pass(DRESSED);
        s.check(form(s.player).wears(FormType.STARLING), "not worn: " + form(s.player));
        tick(other);
        s.check(!other.suit().isEmpty(), "the clone was taken for a copy");
        s.done();
    }

    /** It takes a while until 1,600,000 FE are in. Nobody has to wait for that on the pad. */
    private static void charging(GameTestHelper helper) {
        Place s = new Place(helper);
        s.pad.items.set(0, ItemResource.of(suit(30_000)), 1);
        helper.onEachTick(() -> {
            if (s.player.hasDisconnected()) return;
            s.pad.energy.set(50_000);
            if (helper.getTick() == 5) s.step(PAD);
            tick(s.player);
            if (form(s.player).scene().isPresent()) {
                s.check(s.pad.suit().isEmpty() && s.playing(SceneType.STARLING_DRESS), "" + form(s.player));
                s.done();
            }
        });
    }

    /** One core clicked onto the other in the screen: both have no section yet, but not the same price. */
    private static void swapped(GameTestHelper helper) {
        GantryPadBlockEntity pad = build(helper.getLevel(), helper.absolutePos(PAD));
        pad.items.set(0, ItemResource.of(Gantry.RIVET_SUIT.get()), 1);
        pad.items.set(1, ItemResource.of(Machines.IRON_PLATE.get()), 22);
        pad.items.set(4, ItemResource.of(Machines.SERVO.get()), 6);
        pad.energy.set(50_000);
        for (int i = 0; i < 50; i++) tick(pad);
        helper.assertTrue(pad.progress() == 50, "progress " + pad.progress() + ", " + pad.status());
        pad.items.set(0, ItemResource.of(Gantry.STARLING_SUIT.get()), 1);
        helper.assertTrue(pad.progress() == 0, "carried over: " + pad.progress());
        helper.succeed();
    }

    // ---- the others

    private static void others(GameTestHelper helper) {
        Place s = new Place(helper);
        // A host: their key is about the symbiote, as ever, and the pad slaps them.
        s.home(s.pad, FULL);
        s.pad.energy.set(50_000);
        Forms.host(s.player, FormType.REAVER, 0);
        s.toggle();
        s.check(s.playing(SceneType.SYMBIOTE_MANIFEST) && !s.pad.suit().isEmpty(), "a host: " + form(s.player));
        s.pass(50);
        s.toggle();
        s.pass(24);
        s.check(form(s.player).host() == Host.SYMBIOTE && form(s.player).worn().isEmpty(), "" + form(s.player));
        s.step(PAD);
        s.toggle();
        s.check(s.playing(SceneType.REFUSE_SUIT) && !s.pad.suit().isEmpty() && s.pad.energy.getAmountAsInt() == 50_000, "a host on the pad: " + form(s.player));
        s.pass(30);
        s.check(!Forms.wear(s.player, FormType.STARLING), "both at once");

        // In a Rivet: the key folds it up and unfolds it.
        s.reset();
        s.home(s.pad, FULL);
        s.check(Forms.wear(s.player, FormType.RIVET), "no Rivet");
        s.toggle();
        s.check(s.playing(SceneType.RIVET_EJECT), "in a Rivet: " + form(s.player));
        s.pass(24);
        s.toggle();
        s.check(s.playing(SceneType.RIVET_UNFOLD) && !s.pad.suit().isEmpty(), "with a folded Rivet: " + form(s.player));
        s.pass(24);
        s.toggle();
        s.pass(24);
        s.step(PAD);
        Forms.dressAt(s.player, s.pad.getBlockPos(), s.pad);
        s.check(form(s.player).carries(FormType.RIVET) && form(s.player).scene().isEmpty() && !s.pad.suit().isEmpty(), "first hang up the Rivet: " + form(s.player));

        // And the other way round.
        s.reset();
        s.waiting();
        s.pad.items.set(0, ItemResource.of(rivet()), 1);
        s.pad.energy.set(50_000);
        s.step(PAD);
        Forms.dressAt(s.player, s.pad.getBlockPos(), s.pad);
        s.check(form(s.player).carries(FormType.STARLING) && form(s.player).scene().isEmpty() && s.pad.suit().is(Gantry.RIVET_SUIT.get()), "first hang up the Starling: " + form(s.player));
        s.done();
    }

    private static void commands(GameTestHelper helper) {
        Place s = new Place(helper);
        command(s.player, "scultech form starling");
        s.check(form(s.player).ready() && form(s.player).wears(FormType.STARLING) && vitals(s.player).energy() == FULL, "form starling: " + form(s.player));
        s.pass(1);
        command(s.player, "scultech form rivet");
        s.check(form(s.player).wears(FormType.RIVET) && s.count(Gantry.STARLING_SUIT.get()) == 1, "form rivet: " + form(s.player));
        command(s.player, "scultech form none");
        s.check(form(s.player).worn().isEmpty() && s.count(Gantry.STARLING_SUIT.get()) == 1 && s.count(Gantry.RIVET_SUIT.get()) == 1, "form none: " + form(s.player));
        s.reset();
        s.pass(5); // the item was thrown away with the rest
        command(s.player, "scultech timeline starling_call 40");
        s.pass(30);
        s.check(s.playing(SceneType.STARLING_CALL) && form(s.player).scene().orElseThrow().frame(helper.getLevel().getGameTime(), 0F) == 40, "frozen: " + form(s.player));
        s.check(form(s.player).scene().orElseThrow().anchor().distanceTo(s.player.position()) <= 48, "from too far away to be seen");
        command(s.player, "scultech timeline starling_call play");
        s.pass(40);
        s.check(form(s.player).ready() && form(s.player).wears(FormType.STARLING), "played: " + form(s.player));
        command(s.player, "scultech timeline starling_leave play");
        s.pass(30);
        s.check(form(s.player).worn().isEmpty() && !form(s.player).stowed() && s.count(Gantry.STARLING_SUIT.get()) == 0, "a prop became real: " + form(s.player));
        s.home(s.pad, FULL);
        s.toggle();
        command(s.player, "scultech timeline starling_call 10");
        command(s.player, "scultech timeline starling_call stop");
        s.equal(s.count(Gantry.STARLING_SUIT.get()), 1, "a real one is no prop");
        s.done();
    }

    private StarlingTests() {}
}
