package dev.scultech.gametest;

import dev.scultech.ModConfig;
import dev.scultech.ability.Cutter;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.form.Beat;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Host;
import dev.scultech.form.Implanting;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Vitals;
import dev.scultech.gametest.SiltTests.Ward;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.silt.Silt;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;

/** The SILT out of its wearer and back in: one implant, one set of armour and the same energy, whenever and however it is stopped. And what its swarm is worth. */
final class SiltSuitTests {
    private static final int OUT = SceneType.SILT_DEPLOY.length + 2, IN = SceneType.SILT_RETRACT.length + 2, MOST = 4_000_000;
    private static final Map<EquipmentSlot, Item> ARMOUR = Map.of(EquipmentSlot.HEAD, Items.DIAMOND_HELMET, EquipmentSlot.CHEST, Items.ELYTRA, EquipmentSlot.LEGS, Items.IRON_LEGGINGS, EquipmentSlot.FEET, Items.GOLDEN_BOOTS);

    static void add(Tests tests) {
        tests.test("silt_deploys_over_armour", 5, SiltSuitTests::deploys);
        tests.test("silt_needs_energy", 5, SiltSuitTests::price);
        tests.test("silt_turned_around", 5, SiltSuitTests::turned);
        tests.test("silt_stopped_halfway", 5, SiltSuitTests::halfway);
        tests.test("silt_death", 5, SiltSuitTests::death);
        tests.test("silt_armour_slips_in", 5, SiltSuitTests::slips);
        tests.test("silt_at_the_table", 5, SiltSuitTests::table);
        tests.test("silt_reserve_absorbs", 5, SiltSuitTests::absorbs);
        tests.test("silt_reserve_rebuilds", 5, SiltSuitTests::rebuilds);
        tests.test("silt_reserve_with_the_implant", 5, SiltSuitTests::comesAlong);
        tests.test("silt_flies", 5, SiltSuitTests::flies);
        tests.test("silt_laser", 30, SiltSuitTests::laser);
        tests.test("scene_sounds_exist", 5, SiltSuitTests::sounds);
    }

    // ---- helpers

    /** With the implant of the tests in them, that has 5,123,456 FE, and in armour with a curse on it. */
    private static Ward ward(GameTestHelper helper) {
        Ward w = new Ward(helper);
        implant(w, SiltTests.rich());
        dress(w);
        return w;
    }

    private static void implant(Ward w, ItemStack implant) {
        w.table.energy.set(1_000_000_000);
        w.lay(implant);
        w.check(w.lieDown(), "in: " + Implanting.answer(w.player, w.table));
        w.pass(202);
        w.check(w.form().asleep(), "implanted: " + w.form());
        w.player.snapTo(w.helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 0, 5.5)));
        w.player.setOnGround(true);
    }

    private static void dress(Ward w) {
        ARMOUR.forEach((slot, item) -> w.player.setItemSlot(slot, piece(w, item)));
    }

    /** Worn, cursed and with a name: a copy of the item alone would be noticed. */
    private static ItemStack piece(Ward w, Item item) {
        ItemStack piece = new ItemStack(item);
        piece.setDamageValue(7);
        piece.enchant(w.player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE), 1);
        return piece;
    }

    /** Every piece once: worn if it should be, else wherever it is. */
    private static void armour(Ward w, boolean on, String when) {
        w.check(w.form().worn().isEmpty() || !on, when + ": armour cannot be on");
        ARMOUR.forEach((slot, item) -> {
            ItemStack worn = w.player.getItemBySlot(slot), stored = w.inside().armour().getOrDefault(slot, ItemStack.EMPTY);
            w.equal(w.count(item) + (stored.is(item) ? 1 : 0), 1, when + ", " + item);
            if (on) w.check(ItemStack.matches(worn, piece(w, item)), when + ": not on again, but " + worn);
            else w.check(worn.isEmpty(), when + ": still on: " + worn);
        });
        if (w.form().worn().isEmpty()) w.check(w.inside().armour().isEmpty(), when + ": the implant kept " + w.inside().armour());
    }

    /** All of it, and nothing moves. */
    private static boolean out(Ward w) {
        return w.form().wears(FormType.SILT) && w.form().scene().isEmpty();
    }

    private static int energy(Ward w) {
        return Gantry.data(Implanting.current(w.player)).energy();
    }

    private static Vitals vitals(Ward w) {
        return ModAttachments.vitals(w.player);
    }

    private static void nanobots(Ward w, int left) {
        ModAttachments.setVitals(w.player, vitals(w).withNanobots(left));
    }

    private static void hit(Ward w, DamageSource source, float damage) {
        w.player.damageCooldownTime = 0;
        w.player.setHealth(20F);
        w.player.hurtServer(w.helper.getLevel(), source, damage);
    }

    private static void near(Ward w, double is, double expected, double by, String what) {
        w.check(Math.abs(is - expected) <= by, what + ": expected " + expected + " but was " + is);
    }

    // ---- out and in

    private static void deploys(GameTestHelper helper) {
        Ward w = ward(helper);
        for (int i = 0; i < 36; i++) w.player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64)); // no room for anything
        SuitData before = Gantry.data(w.inside().item());
        for (int round = 0; round < 3; round++) {
            int energy = energy(w);
            Forms.toggle(w.player);
            w.check(w.form().wears(FormType.SILT) && w.form().scene().orElseThrow().type() == SceneType.SILT_DEPLOY, "comes out: " + w.form());
            w.equal(energy(w), energy - 30_000, "FE for it");
            armour(w, false, "coming out");
            w.pass(OUT);
            w.check(out(w), "out: " + w.form());
            armour(w, false, "out");
            w.one("out");
            near(w, w.player.getAttributeValue(Attributes.ARMOR), 20, 0.01, "armour");
            near(w, w.player.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 16, 0.01, "toughness");
            near(w, energy(w), energy - 30_000 - 40 * OUT, 400, "FE for wearing it");
            w.equal(Gantry.data(w.inside().item()).energy(), 0, "FE in one place only");
            Forms.toggle(w.player);
            w.check(w.form().scene().orElseThrow().type() == SceneType.SILT_RETRACT, "goes in: " + w.form());
            w.pass(IN);
            w.check(w.form().asleep() && w.form().scene().isEmpty(), "in: " + w.form());
            armour(w, true, "in");
            w.one("in");
            w.equal(vitals(w).energy(), 0, "FE left outside");
            near(w, energy(w), energy - 30_000 - 40 * (OUT + IN), 800, "FE inside");
            int asleep = energy(w);
            w.pass(50);
            w.equal(energy(w), asleep, "inside it costs nothing");
            w.equal(ModAttachments.charge(w.player), asleep, "what the display of its owner says");
        }
        SuitData after = Gantry.data(w.inside().item());
        w.check(after.id().equals(before.id()) && after.modules().equals(before.modules()) && Gantry.colours(w.inside().item()).equals(Gantry.colours(SiltTests.rich())), "still the same one: " + after);
        w.equal(w.player.getInventory().countItem(Items.DIRT), 36 * 64, "their things");
        w.done();
    }

    private static void price(GameTestHelper helper) {
        Ward w = ward(helper);
        ItemStack poor = w.inside().item().copy();
        poor.set(ModComponents.SUIT, Gantry.data(poor).withEnergy(29_999));
        Implanting.change(w.player, poor);
        Forms.toggle(w.player);
        w.check(w.form().asleep() && w.form().scene().isEmpty(), "one FE short: " + w.form());
        w.equal(energy(w), 29_999, "nothing paid");
        armour(w, true, "one FE short");
        w.player.setGameMode(GameType.CREATIVE);
        Forms.toggle(w.player);
        w.pass(OUT);
        w.check(out(w), "free in creative: " + w.form());
        w.equal(energy(w), 29_999, "free in creative");
        w.player.setGameMode(GameType.SURVIVAL);
        // Without FE it is only heavy: it stays shut, and there is a way out of it.
        ModAttachments.setVitals(w.player, vitals(w).withEnergy(0));
        w.pass(20);
        w.check(out(w) && !Forms.ready(w.player) && !w.player.mayFly(), "without FE");
        Forms.toggle(w.player);
        w.pass(IN);
        armour(w, true, "without FE");
        w.done();
    }

    private static void turned(GameTestHelper helper) {
        Ward w = ward(helper);
        for (int at : new int[] {0, 5, 20, 38}) {
            Forms.toggle(w.player);
            w.pass(at);
            Forms.toggle(w.player); // the other way
            w.pass(OUT);
            w.check(w.form().asleep() && w.form().scene().isEmpty(), "turned back at " + at + ": " + w.form());
            armour(w, true, "turned back at " + at);
            w.one("turned back at " + at);
        }
        Forms.toggle(w.player);
        w.pass(OUT);
        for (int at : new int[] {0, 5, 18}) {
            Forms.toggle(w.player);
            w.pass(at);
            Forms.toggle(w.player);
            w.pass(OUT);
            w.check(out(w), "out again at " + at + ": " + w.form());
            armour(w, false, "out again at " + at);
            w.one("out again at " + at);
        }
        w.done();
    }

    /** At any moment: logged out, crashed, through a portal, a spectator. */
    private static void halfway(GameTestHelper helper) {
        for (int at : new int[] {0, 10, 25, OUT, OUT + 1, OUT + 10}) for (String how : List.of("relogged", "crashed", "portal", "spectator", "command")) {
            Ward w = ward(helper);
            Forms.toggle(w.player);
            w.pass(Math.min(at, OUT));
            if (at > OUT) {
                Forms.toggle(w.player);
                w.pass(at - OUT);
            }
            boolean settled = out(w);
            int energy = energy(w);
            switch (how) {
                case "relogged" -> {
                    net.neoforged.neoforge.event.EventHooks.firePlayerLoggedOut(w.player);
                    SiltTests.relog(w);
                }
                case "crashed" -> SiltTests.relog(w);
                case "portal" -> net.neoforged.neoforge.event.EventHooks.firePlayerChangedDimensionEvent(w.player, Level.OVERWORLD, Level.NETHER);
                case "spectator" -> {
                    w.player.setGameMode(GameType.SPECTATOR);
                    w.pass(3);
                    w.player.setGameMode(GameType.SURVIVAL);
                }
                default -> Forms.interrupt(w.player);
            }
            w.pass(1);
            String when = how + " at " + at;
            w.one(when);
            w.check(w.form().host() == Host.NANITES && w.form().scene().isEmpty() && w.form().worn().isPresent() == settled, when + ": " + w.form());
            armour(w, !settled, when);
            near(w, energy(w), energy, 400, when + ", FE");
            Forms.wear(w.player, null);
            armour(w, true, when + ", then off");
            w.clean();
            ModAttachments.setForm(w.player, FormState.NONE);
            Tests.remove(w.player);
        }
        helper.succeed();
    }

    private static void death(GameTestHelper helper) {
        GameRules rules = helper.getLevel().getGameRules();
        boolean before = rules.get(GameRules.KEEP_INVENTORY);
        try {
            for (boolean keep : new boolean[] {false, true}) for (int at : new int[] {-1, 0, 20, OUT, OUT + 8}) {
                rules.set(GameRules.KEEP_INVENTORY, keep, helper.getLevel().getServer());
                Ward w = ward(helper);
                for (ItemStack piece : List.of(w.player.getItemBySlot(EquipmentSlot.HEAD))) w.check(!piece.isEmpty(), "dressed");
                if (at >= 0) Forms.toggle(w.player);
                w.pass(Math.min(at, OUT));
                if (at > OUT) {
                    Forms.toggle(w.player);
                    w.pass(at - OUT);
                }
                String when = "died at " + at + (keep ? ", keeping" : "");
                int energy = energy(w);
                w.player.hurtServer(helper.getLevel(), w.player.damageSources().genericKill(), Float.MAX_VALUE);
                w.check(!w.player.isAlive(), when + ": alive");
                w.pass(2);
                w.one(when);
                armour(w, keep, when);
                SiltTests.respawn(w);
                w.pass(1);
                w.one(when + " and respawned");
                armour(w, keep, when + " and respawned");
                w.check(w.form().asleep(), when + ": " + w.form());
                w.equal(energy(w), energy, when + ", FE");
                w.equal(Gantry.data(w.inside().item()).modules().size(), 2, when + ", modules");
                w.equal(vitals(w).nanobots(), 200, when + ", nanobots");
                w.clean();
                ModAttachments.setForm(w.player, FormState.NONE);
                Tests.remove(w.player);
            }
        } finally {
            rules.set(GameRules.KEEP_INVENTORY, before, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    /** Dispensers, commands and other mods put things into locked slots. */
    private static void slips(GameTestHelper helper) {
        Ward w = ward(helper);
        w.player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        Forms.toggle(w.player);
        w.pass(OUT);
        w.player.setItemSlot(EquipmentSlot.HEAD, piece(w, Items.DIAMOND_HELMET)); // its place is free
        w.player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS)); // this one is taken
        w.pass(1);
        near(w, w.player.getAttributeValue(Attributes.ARMOR), 20, 0.01, "no bonus on top");
        armour(w, false, "slipped in");
        w.equal(w.player.getInventory().countItem(Items.NETHERITE_BOOTS), 1, "the second pair");
        Forms.toggle(w.player);
        w.pass(5);
        w.player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS)); // while it goes in
        w.pass(IN);
        armour(w, true, "in again");
        w.equal(w.count(Items.NETHERITE_LEGGINGS), 1, "the second trousers");
        w.done();
    }

    /** Charged, changed and taken out while it is worn. */
    private static void table(GameTestHelper helper) {
        Ward w = ward(helper);
        Forms.toggle(w.player);
        w.pass(OUT);
        w.check(Implanting.answer(w.player, w.table) == Implanting.Answer.DEPLOYED && !w.lieDown(), "not while it is out: " + Implanting.answer(w.player, w.table));
        ModAttachments.setVitals(w.player, vitals(w).withEnergy(1_000));
        Forms.charge(w.player, 5_000);
        w.equal(energy(w), 6_000, "charged");
        Forms.charge(w.player, Integer.MAX_VALUE);
        w.equal(energy(w), Gantry.data(w.inside().item()).capacity(), "full");
        w.equal(Forms.room(w.player), 0, "no room");
        ItemStack changed = Implanting.current(w.player);
        changed.set(ModComponents.SUIT, Gantry.data(changed).withModules(List.of(SuitModule.OVERDRIVE_THRUSTERS)));
        Implanting.change(w.player, changed);
        w.pass(1);
        w.check(w.form().modules().equals(List.of(SuitModule.OVERDRIVE_THRUSTERS)) && out(w), "other modules at once: " + w.form());
        w.check(energy(w) <= MOST && energy(w) >= MOST - 1_000, "FE of the smaller one: " + energy(w));
        w.one("changed");
        w.check(Forms.host(w.player, null, 0), "out by command");
        w.one("out by command");
        armour(w, true, "out by command");
        ItemStack out = w.player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(Silt.IMPLANT.get())).findFirst().orElseThrow();
        w.check(Gantry.data(out).energy() >= MOST - 1_000 && Gantry.data(out).modules().size() == 1, "with all that was in it: " + Gantry.data(out));
        w.equal(vitals(w).energy(), 0, "FE stayed behind");
        w.done();
    }

    // ---- the swarm

    private static void absorbs(GameTestHelper helper) {
        Ward w = ward(helper);
        w.equal(vitals(w).nanobots(), 1_000, "a new one is whole");
        Forms.toggle(w.player);
        w.pass(OUT);
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, 6, 0, 1);
        DamageSource claw = helper.getLevel().damageSources().mobAttack(zombie);
        int energy = energy(w);
        hit(w, claw, 20F);
        near(w, w.player.getHealth(), 20 - 1.3, 0.1, "health after a hit of 20");
        w.equal(energy(w), energy - 6_000, "FE for a hit of 20");
        int lost = 1_000 - vitals(w).nanobots();
        w.check(lost >= 35 && lost <= 45, "lost " + lost);
        nanobots(w, 0);
        hit(w, claw, 20F);
        near(w, w.player.getHealth(), 20 - 3.3, 0.1, "health without a reserve");
        w.equal(vitals(w).nanobots(), 0, "not less than none");
        nanobots(w, 10); // half a point is all they can do
        hit(w, claw, 20F);
        near(w, w.player.getHealth(), 20 - 2.8, 0.1, "health with the last ten");
        w.equal(vitals(w).nanobots(), 0, "the last ten");
        w.pass(1);
        w.equal(w.form().swarm(), 0, "shown to all");
        nanobots(w, 1_000);
        w.pass(1);
        w.equal(w.form().swarm(), 10, "shown to all, whole");
        hit(w, helper.getLevel().damageSources().source(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM, zombie), 1F);
        w.equal(vitals(w).nanobots(), 700, "scattered");
        w.check(!Forms.ready(w.player), "the boom cuts the power");
        // Without FE they are dead weight.
        ModAttachments.setVitals(w.player, vitals(w).withEnergy(0));
        hit(w, claw, 4F);
        w.equal(vitals(w).nanobots(), 700, "without FE");
        zombie.discard();
        w.done();
    }

    private static void rebuilds(GameTestHelper helper) {
        Ward w = ward(helper);
        for (boolean out : new boolean[] {false, true}) {
            String when = out ? "deployed" : "inside";
            if (out) {
                Forms.toggle(w.player);
                w.pass(OUT);
            }
            hit(w, w.player.damageSources().cactus(), 1F);
            nanobots(w, 500);
            int energy = energy(w);
            w.pass(90);
            w.equal(vitals(w).nanobots(), 500, when + ", not at once");
            w.pass(20);
            int start = vitals(w).nanobots();
            w.pass(200);
            near(w, vitals(w).nanobots() - start, 100, 5, when + ", in ten seconds");
            near(w, energy - energy(w), (vitals(w).nanobots() - 500) * 500 + (out ? 40 * 310 : 0), 500, when + ", FE");
            w.one(when);
            w.pass(1_000);
            w.equal(vitals(w).nanobots(), 1_000, when + ", whole again");
            energy = energy(w);
            w.pass(100);
            near(w, energy - energy(w), out ? 4_000 : 0, 1, when + ", then no more FE");
        }
        // The last FE.
        nanobots(w, 100);
        ModAttachments.setVitals(w.player, vitals(w).withEnergy(1_700));
        w.pass(100);
        w.check(energy(w) == 0 && vitals(w).nanobots() <= 103, "no more than it can pay: " + vitals(w));
        w.done();
    }

    /** Taken out with half of them, it has half of them. */
    private static void comesAlong(GameTestHelper helper) {
        Ward w = ward(helper);
        nanobots(w, 400);
        hit(w, w.player.damageSources().cactus(), 1F);
        w.check(w.lieDown(), "down: " + Implanting.answer(w.player, w.table));
        w.pass(90);
        int left = vitals(w).nanobots();
        w.pass(112);
        w.equal(vitals(w).nanobots(), 0, "none stay behind");
        int packed = w.table.implant().getOrDefault(ModComponents.NANOBOTS, -1);
        w.check(packed >= left && packed <= left + 70, "in the item: " + packed + " of " + left);
        w.check(w.lieDown(), "again");
        w.pass(202);
        w.check(vitals(w).nanobots() >= packed && vitals(w).nanobots() <= packed + 20 && !w.inside().item().has(ModComponents.NANOBOTS), "back in: " + vitals(w).nanobots());
        w.one("back in");
        w.done();
    }

    // ---- what it can do

    private static void flies(GameTestHelper helper) {
        Ward w = ward(helper);
        ServerPlayer player = w.player;
        w.pass(1);
        w.check(!player.mayFly(), "not while it is inside");
        Forms.toggle(player);
        w.pass(1);
        w.check(!player.mayFly(), "nor while it comes out");
        w.pass(OUT);
        w.check(player.mayFly(), "out");
        near(w, dev.scultech.form.Flight.speed(player, FlightMode.HOVER) * 20, 8, 0.01, "hovers");
        near(w, dev.scultech.form.Flight.speed(player, FlightMode.FLY) * 20, 26, 0.01, "flies");
        near(w, dev.scultech.form.Flight.speed(player, FlightMode.BOOST) * 20, 46, 0.01, "boosts");
        w.equal(dev.scultech.form.Flight.cost(player, FlightMode.HOVER), 120, "FE to hover");
        w.equal(dev.scultech.form.Flight.cost(player, FlightMode.FLY), 240, "FE to fly");
        w.equal(dev.scultech.form.Flight.cost(player, FlightMode.BOOST), 800, "FE to boost");
        player.setPos(player.getX(), player.getY() + 3, player.getZ());
        player.setOnGround(false);
        player.getAbilities().flying = true;
        w.pass(1);
        w.check(w.form().flight() == FlightMode.HOVER, "in the air: " + w.form());
        Forms.toggle(player);
        w.check(w.form().scene().isEmpty() && w.form().wears(FormType.SILT), "land first");
        int energy = energy(w);
        w.pass(200);
        near(w, energy - energy(w), 200 * 160, 2_000, "FE for ten seconds in the air");
        w.equal(player.getInventory().countItem(Items.DIRT), 0, "nothing");
        // A fall while it still comes out does not hurt: it was called for that.
        player.getAbilities().flying = false;
        player.setPos(player.getX(), player.getY() - 3, player.getZ());
        player.setOnGround(true);
        w.pass(1);
        Forms.toggle(player);
        w.pass(IN);
        Forms.toggle(player);
        player.setHealth(20F);
        player.causeFallDamage(30, 1F, player.damageSources().fall());
        near(w, player.getHealth(), 20, 0.01, "health after a fall");
        w.done();
    }

    private static void laser(GameTestHelper helper) {
        Ward w = ward(helper);
        w.check(Forms.wear(w.player, FormType.SILT), "worn");
        w.equal(Cutter.cost(w.player), 500, "FE per tick");
        near(w, Cutter.range(w.player), 24, 0.01, "range");
        near(w, Cutter.damage(w.player, 0), 10, 0.01, "at first");
        near(w, Cutter.damage(w.player, 1_000), 16, 0.01, "warm");
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, 2, 0, 8);
        golem.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 10_000));
        w.player.setXRot(0F);
        w.player.setYRot(0F);
        dev.scultech.ability.AbilityServer.use(w.player, new Use(Wish.CUT, 0F, 0F, 1));
        w.check(w.form().cutting(), "on");
        w.pass(1);
        near(w, golem.getMaxHealth() - golem.getHealth(), 10, 0.01, "damage");
        w.check(golem.hasEffect(MobEffects.SLOWNESS) && !golem.isOnFire(), "slows, and does not burn");
        w.pass(30);
        near(w, vitals(w).heat(), 31 * 0.8, 1, "heat");
        near(w, vitals(w).nanobots(), 1_000 - 31, 21, "one nanobot each tick, less what is rebuilt");
        ModAttachments.setVitals(w.player, vitals(w).withNanobots(0));
        w.check(!Cutter.usable(w.player), "a stream of nothing");
        w.done();
    }

    /** What is spelled wrong is simply not heard. */
    private static void sounds(GameTestHelper helper) {
        for (SceneType type : SceneType.values()) for (Beat beat : type.beats()) {
            helper.assertTrue(beat.sound() == null || BuiltInRegistries.SOUND_EVENT.containsKey(beat.sound()), type + ": no sound " + beat.sound());
            helper.assertTrue(beat.particle() == null || BuiltInRegistries.PARTICLE_TYPE.containsKey(beat.particle()), type + ": no particle " + beat.particle());
        }
        helper.assertTrue(ModConfig.SYNCED.nanobots.get() == 1_000, "config");
        helper.succeed();
    }
}
