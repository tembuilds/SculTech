package dev.scultech.gametest;

import dev.scultech.ability.Cutter;
import dev.scultech.form.Flight;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormEvents;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Host;
import dev.scultech.form.Implanting;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.form.Vitals;
import dev.scultech.gametest.SiltTests.Ward;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.silt.Silt;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** The SculTech suit: exactly one of it, whatever happens to its wearer, never beside another suit or a symbiote, and what it does for them. */
final class ScultechTests {
    private static final int OUT = SceneType.SCULTECH_DEPLOY.length + 2, IN = SceneType.SCULTECH_RETRACT.length + 2, FE = 5_123_456;

    static void add(Tests tests) {
        tests.test("scultech_moves_in", 5, ScultechTests::movesIn);
        tests.test("scultech_never_with_others", 5, ScultechTests::alone);
        tests.test("scultech_deploys_over_armour", 5, ScultechTests::deploys);
        tests.test("scultech_needs_energy", 5, ScultechTests::price);
        tests.test("scultech_stopped_halfway", 5, ScultechTests::halfway);
        tests.test("scultech_death", 5, ScultechTests::death);
        tests.test("scultech_gravestone", 5, ScultechTests::gravestone);
        tests.test("scultech_flies", 5, ScultechTests::flies);
        tests.test("scultech_protects_and_heals", 5, ScultechTests::protects);
    }

    private static ItemStack suit() {
        ItemStack suit = new ItemStack(Silt.SCULTECH.get());
        suit.set(ModComponents.SUIT, SuitData.core(FormType.SCULTECH).withModules(List.of(SuitModule.RESERVE_CELL, SuitModule.LONG_ARM)).withEnergy(FE));
        Gantry.paint(suit, SuitPaint.Channel.PRIMARY, 0xFF102030);
        return suit;
    }

    private static Ward ward(GameTestHelper helper) {
        Ward w = new Ward(helper);
        w.player.setItemInHand(InteractionHand.MAIN_HAND, suit());
        w.check(Implanting.settle(w.player, w.player.getMainHandItem()), "moves in: " + w.form());
        w.player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        w.player.setOnGround(true);
        one(w, "moved in");
        return w;
    }

    /** One suit with all that was in it, in them, and their armour once. */
    private static void one(Ward w, String when) {
        w.equal(w.count(Silt.SCULTECH.get()), 1, when + ", suits");
        w.check(w.form().host() == Host.FUSED && w.inside().item().is(Silt.SCULTECH.get()), when + ": not in them: " + w.form());
        w.equal(Gantry.data(w.inside().item()).modules().size(), 2, when + ", modules");
        w.check(Gantry.colours(w.inside().item()).equals(Gantry.colours(suit())), when + ": other paint");
    }

    private static void armour(Ward w, boolean on, String when) {
        ItemStack worn = w.player.getItemBySlot(EquipmentSlot.CHEST), stored = w.inside().armour().getOrDefault(EquipmentSlot.CHEST, ItemStack.EMPTY);
        w.equal(w.count(Items.DIAMOND_CHESTPLATE) + stored.getCount(), 1, when + ", chestplates");
        w.check(worn.is(Items.DIAMOND_CHESTPLATE) == on, when + ": armour on: " + worn);
    }

    private static boolean out(Ward w) {
        return w.form().wears(FormType.SCULTECH) && w.form().scene().isEmpty();
    }

    private static int energy(Ward w) {
        return Gantry.data(Implanting.current(w.player)).energy();
    }

    private static Vitals vitals(Ward w) {
        return ModAttachments.vitals(w.player);
    }

    private static void near(Ward w, double is, double expected, double by, String what) {
        w.check(Math.abs(is - expected) <= by, what + ": expected " + expected + " but was " + is);
    }

    private static void end(Ward w) {
        w.clean();
        ModAttachments.setForm(w.player, FormState.NONE);
        Tests.remove(w.player);
    }

    private static void movesIn(GameTestHelper helper) {
        Ward w = new Ward(helper);
        w.player.setItemInHand(InteractionHand.MAIN_HAND, suit());
        w.player.getMainHandItem().use(helper.getLevel(), w.player, InteractionHand.MAIN_HAND);
        w.check(w.form().host() == Host.EMPTY && !w.player.getMainHandItem().isEmpty(), "not by hand in survival: " + w.form());
        w.player.setGameMode(GameType.CREATIVE);
        w.player.getMainHandItem().use(helper.getLevel(), w.player, InteractionHand.MAIN_HAND);
        w.check(w.form().asleep() && w.form().suit() == FormType.SCULTECH, "by hand in creative: " + w.form());
        w.equal(energy(w), FE, "FE");
        w.equal(w.form().modules().size(), 2, "modules are known to all");
        w.check(Forms.host(w.player, null, 0), "out by command");
        w.check(w.form().host() == Host.EMPTY && w.inside().item().isEmpty(), "out: " + w.form());
        w.player.setGameMode(GameType.SURVIVAL);
        end(w);
        helper.succeed();
    }

    /** Whoever has one gets nothing else, and whoever has something else does not get this. */
    private static void alone(GameTestHelper helper) {
        Ward w = ward(helper);
        w.check(Implanting.answer(w.player, w.table) == Implanting.Answer.FUSED && !w.lieDown(), "no SILT: " + Implanting.answer(w.player, w.table));
        w.check(!Implanting.settle(w.player, suit()), "not a second one");
        for (FormType other : FormType.values()) if (other != FormType.SCULTECH) {
            Forms.wear(w.player, other);
            w.check(!w.form().wears(other) || w.form().host() != Host.FUSED, "both at once: " + w.form());
            w.equal(w.count(Silt.SCULTECH.get()), 1, "after " + other);
            end(w);
            w = new Ward(helper);
            if (other.isTech() && !other.implanted()) Forms.wear(w.player, other);
            else Forms.host(w.player, other, 0x29DFEB);
            FormState before = w.form();
            w.check(before.worn().isPresent() || before.host() != Host.EMPTY, "has a " + other + ": " + before);
            w.check(!Implanting.settle(w.player, suit()), "with a " + other);
            w.check(w.form().equals(before), other + " is unchanged: " + w.form());
            end(w);
            w = ward(helper);
        }
        end(w);
        helper.succeed();
    }

    private static void deploys(GameTestHelper helper) {
        Ward w = ward(helper);
        for (int round = 0; round < 2; round++) {
            int energy = energy(w);
            Forms.toggle(w.player);
            w.check(w.form().scene().orElseThrow().type() == SceneType.SCULTECH_DEPLOY, "comes out: " + w.form());
            w.equal(energy(w), energy - 40_000, "FE for it");
            w.pass(OUT);
            w.check(out(w), "out: " + w.form());
            one(w, "out");
            armour(w, false, "out");
            near(w, w.player.getAttributeValue(Attributes.ARMOR), 24, 0.01, "armour");
            near(w, w.player.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 20, 0.01, "toughness");
            Forms.toggle(w.player);
            w.check(w.form().scene().orElseThrow().type() == SceneType.SCULTECH_RETRACT, "goes in: " + w.form());
            w.pass(IN);
            w.check(w.form().asleep() && w.form().scene().isEmpty(), "in: " + w.form());
            one(w, "in");
            armour(w, true, "in");
            near(w, energy(w), energy - 40_000 - 60 * (OUT + IN), 800, "FE inside");
            int asleep = energy(w);
            w.pass(50);
            w.equal(energy(w), asleep, "inside it costs nothing");
            w.equal(ModAttachments.charge(w.player), asleep, "what the display of its owner says");
        }
        end(w);
        helper.succeed();
    }

    private static void price(GameTestHelper helper) {
        Ward w = ward(helper);
        ItemStack poor = w.inside().item().copy();
        poor.set(ModComponents.SUIT, Gantry.data(poor).withEnergy(39_999));
        Implanting.change(w.player, poor);
        Forms.toggle(w.player);
        w.check(w.form().asleep() && w.form().scene().isEmpty(), "one FE short: " + w.form());
        w.equal(energy(w), 39_999, "nothing paid");
        Forms.charge(w.player, 1);
        Forms.toggle(w.player);
        w.pass(OUT);
        w.check(out(w), "enough: " + w.form());
        end(w);
        helper.succeed();
    }

    private static void halfway(GameTestHelper helper) {
        for (int at : new int[] {0, 25, OUT, OUT + 1, OUT + 12}) for (String how : List.of("relogged", "crashed", "portal", "spectator", "command")) {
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
                    EventHooks.firePlayerLoggedOut(w.player);
                    SiltTests.relog(w);
                }
                case "crashed" -> SiltTests.relog(w);
                case "portal" -> EventHooks.firePlayerChangedDimensionEvent(w.player, Level.OVERWORLD, Level.NETHER);
                case "spectator" -> {
                    w.player.setGameMode(GameType.SPECTATOR);
                    w.pass(3);
                    w.player.setGameMode(GameType.SURVIVAL);
                }
                default -> Forms.interrupt(w.player);
            }
            w.pass(1);
            String when = how + " at " + at;
            one(w, when);
            w.check(w.form().scene().isEmpty() && w.form().worn().isPresent() == settled, when + ": " + w.form());
            armour(w, !settled, when);
            near(w, energy(w), energy, 600, when + ", FE");
            end(w);
        }
        helper.succeed();
    }

    private static void death(GameTestHelper helper) {
        GameRules rules = helper.getLevel().getGameRules();
        boolean before = rules.get(GameRules.KEEP_INVENTORY);
        try {
            for (boolean keep : new boolean[] {false, true}) for (int at : new int[] {-1, 0, 30, OUT, OUT + 8}) {
                rules.set(GameRules.KEEP_INVENTORY, keep, helper.getLevel().getServer());
                Ward w = ward(helper);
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
                one(w, when);
                armour(w, keep, when);
                SiltTests.respawn(w);
                w.pass(1);
                one(w, when + " and respawned");
                armour(w, keep, when + " and respawned");
                w.check(w.form().asleep(), when + ": " + w.form());
                w.equal(energy(w), energy, when + ", FE");
                end(w);
            }
        } finally {
            rules.set(GameRules.KEEP_INVENTORY, before, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    /** As gravestone mods do it: one empties the inventory before all others hear of the death, one collects what drops. Neither gets hold of the suit, and the armour is there once. */
    private static void gravestone(GameTestHelper helper) {
        for (boolean early : new boolean[] {true, false}) for (int at : new int[] {-1, 30, OUT}) {
            Ward w = ward(helper);
            List<ItemStack> grave = new ArrayList<>();
            Consumer<LivingDeathEvent> empties = event -> {
                if (event.getEntity() != w.player) return;
                for (int slot = 0; slot < w.player.getInventory().getContainerSize(); slot++) grave.add(w.player.getInventory().removeItemNoUpdate(slot));
            };
            Consumer<LivingDropsEvent> collects = event -> {
                if (event.getEntity() != w.player) return;
                event.getDrops().forEach(drop -> grave.add(drop.getItem()));
                event.setCanceled(true);
            };
            if (early) NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, LivingDeathEvent.class, empties);
            else NeoForge.EVENT_BUS.addListener(LivingDropsEvent.class, collects);
            try {
                if (at >= 0) Forms.toggle(w.player);
                w.pass(Math.max(at, 0));
                String when = (early ? "emptied" : "collected") + ", died at " + at;
                w.player.hurtServer(helper.getLevel(), w.player.damageSources().genericKill(), Float.MAX_VALUE);
                w.pass(2);
                SiltTests.respawn(w);
                w.pass(1);
                one(w, when);
                w.check(grave.stream().noneMatch(stack -> stack.is(Silt.SCULTECH.get())), when + ": a suit in the grave");
                long buried = grave.stream().filter(stack -> stack.is(Items.DIAMOND_CHESTPLATE)).count();
                w.equal(w.count(Items.DIAMOND_CHESTPLATE) + (int) buried, 1, when + ", chestplates");
                if (!early) w.equal((int) buried, 1, when + ", chestplates in the grave");
            } finally {
                NeoForge.EVENT_BUS.unregister(early ? empties : collects);
            }
            end(w);
        }
        helper.succeed();
    }

    private static void flies(GameTestHelper helper) {
        Ward w = ward(helper);
        w.pass(1);
        w.check(!w.player.mayFly(), "not while it is inside");
        Forms.toggle(w.player);
        w.pass(OUT);
        w.check(w.player.mayFly(), "out");
        near(w, Flight.speed(w.player, FlightMode.HOVER) * 20, 9, 0.01, "hovers");
        near(w, Flight.speed(w.player, FlightMode.FLY) * 20, 30, 0.01, "flies");
        near(w, Flight.speed(w.player, FlightMode.BOOST) * 20, 54, 0.01, "boosts");
        near(w, Cutter.range(w.player), 64, 0.01, "range of the beam");
        w.player.setPos(w.player.getX(), w.player.getY() + 3, w.player.getZ());
        w.player.setOnGround(false);
        w.player.getAbilities().flying = true;
        w.pass(1);
        w.check(w.form().flight() == FlightMode.HOVER, "in the air: " + w.form());
        int energy = energy(w);
        w.pass(100);
        near(w, energy - energy(w), 100 * 220, 2_000, "FE for five seconds in the air");
        end(w);
        helper.succeed();
    }

    private static void protects(GameTestHelper helper) {
        Ward w = ward(helper);
        w.check(FormEvents.kin(w.player), "wardens know it even while it sleeps");
        Forms.toggle(w.player);
        w.pass(OUT);
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(6, 0, 1));
        DamageSource claw = helper.getLevel().damageSources().mobAttack(zombie);
        float[] lost = new float[2];
        for (boolean power : new boolean[] {true, false}) {
            if (!power) ModAttachments.setVitals(w.player, vitals(w).withEnergy(0));
            w.player.damageCooldownTime = 0;
            w.player.setHealth(20F);
            int energy = energy(w);
            w.player.hurtServer(helper.getLevel(), claw, 20F);
            lost[power ? 0 : 1] = 20F - w.player.getHealth();
            if (power) w.equal(energy(w), energy - 20 * 300, "FE for a hit of 20");
        }
        w.check(lost[0] > 0F && lost[0] < lost[1] && lost[1] < 12F, "without FE half of it still protects: lost " + lost[0] + " and " + lost[1]);
        w.player.setHealth(10F);
        w.player.getFoodData().setFoodLevel(10); // no healing from food
        w.pass(50);
        near(w, w.player.getHealth(), 10, 0.01, "not right after a hit");
        w.pass(111);
        near(w, w.player.getHealth(), 15, 1.01, "then one health per second, without FE too");
        zombie.discard();
        end(w);
        helper.succeed();
    }

    private ScultechTests() {}
}
