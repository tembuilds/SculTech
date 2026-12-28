package dev.scultech.gametest;

import static dev.scultech.gametest.StarlingTests.FULL;
import static dev.scultech.gametest.StarlingTests.form;
import static dev.scultech.gametest.StarlingTests.pass;
import static dev.scultech.gametest.StarlingTests.vitals;

import dev.scultech.ModConfig;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.AbilityServer;
import dev.scultech.ability.Cutter;
import dev.scultech.form.Flight;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** In the air and with the laser. The mock player has no client: where they are and what they claim is set by hand, the rest is what the server makes of it. */
final class StarlingFlightTests {
    /** FE per tick for wearing it. */
    private static final int WORN = 15;

    static void add(Tests tests) {
        tests.test("starling_flight_permission", 5, StarlingFlightTests::permission);
        tests.test("starling_flight_creative", 5, StarlingFlightTests::creative);
        tests.test("starling_flight_modes", 5, StarlingFlightTests::modes);
        tests.test("starling_flight_price", 5, StarlingFlightTests::price);
        tests.test("starling_flight_in_secret", 5, StarlingFlightTests::secret);
        tests.test("starling_flight_runs_dry", 5, StarlingFlightTests::dry);
        tests.test("starling_flight_sonic_boom", 120, StarlingFlightTests::sonic);
        tests.test("starling_flight_falls", 5, StarlingFlightTests::falls);
        tests.test("starling_flight_not_undressed_up_there", 5, StarlingFlightTests::undress);
        tests.test("starling_flight_boost_ends", 5, StarlingFlightTests::boost);
        tests.test("starling_flight_launch", 40, StarlingFlightTests::launch);
        tests.test("starling_flight_after_login", 5, StarlingFlightTests::login);
        tests.test("starling_flight_dry_after_login", 5, StarlingFlightTests::dryLogin);
        tests.test("starling_flight_vines_and_boats", 5, StarlingFlightTests::vines);
        tests.test("starling_laser_ramp", 120, StarlingFlightTests::ramp);
        tests.test("starling_laser_heat", 220, StarlingFlightTests::heat);
        tests.test("starling_laser_targets", 20, StarlingFlightTests::targets);
        tests.test("starling_laser_dragon", 10, StarlingFlightTests::dragon);
        tests.test("starling_laser_ends", 5, StarlingFlightTests::ends);
        tests.test("starling_overdrive_and_solar", 5, StarlingFlightTests::overdrive);
        tests.test("starling_quarry_lens", 120, StarlingFlightTests::quarry);
        tests.test("starling_shrike_fins", 120, StarlingFlightTests::shrike);
    }

    // ---- helpers

    private static ServerPlayer wearing(GameTestHelper helper, int x, int z) {
        ServerPlayer player = Tests.player(helper, new BlockPos(x, 0, z));
        helper.assertTrue(Forms.wear(player, FormType.STARLING), "could not wear it");
        player.setOnGround(true);
        pass(player, 1);
        helper.assertTrue(player.mayFly(), "no permission: " + form(player));
        return player;
    }

    private static void energy(ServerPlayer player, int energy) {
        ModAttachments.setVitals(player, vitals(player).withEnergy(energy));
    }

    /** Off the ground, as the client would say it. */
    private static void takeOff(ServerPlayer player) {
        player.setPos(player.getX(), player.getY() + 3, player.getZ());
        player.setOnGround(false);
        player.getAbilities().flying = true;
    }

    private static void land(GameTestHelper helper, ServerPlayer player) {
        player.setPos(player.getX(), helper.absolutePos(BlockPos.ZERO).getY(), player.getZ());
        player.getAbilities().flying = false;
        player.setOnGround(true);
    }

    private static void fly(ServerPlayer player, int ticks, double step) {
        for (int i = 0; i < ticks; i++) {
            player.setPos(player.getX() + (i % 2 == 0 ? step : -step), player.getY(), player.getZ());
            pass(player, 1);
        }
    }

    private static void mode(GameTestHelper helper, ServerPlayer player, FlightMode expected, String when) {
        helper.assertTrue(form(player).flight() == expected, when + ": expected " + expected + ", was " + form(player).flight());
    }

    private static void equal(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.01, what + ": expected " + expected + ", was " + actual);
    }

    private static void use(ServerPlayer player, Wish wish, int number) {
        AbilityServer.use(player, new Use(wish, player.getYRot(), player.getXRot(), number));
    }

    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, int x, int z) {
        T mob = helper.spawnWithNoFreeWill(type, new BlockPos(x, 0, z));
        mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 10_000)); // only the laser itself counts
        return mob;
    }

    private static float lost(LivingEntity target) {
        return target.getMaxHealth() - target.getHealth();
    }

    private static void ticking(GameTestHelper helper, ServerPlayer player) {
        helper.onEachTick(() -> {
            if (!player.hasDisconnected() && player.isAlive()) StarlingTests.tick(player);
        });
    }

    private static void done(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) Tests.remove(player);
        helper.succeed();
    }

    // ---- flight

    private static void permission(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        helper.assertTrue(!player.getAbilities().mayfly, "the game's own switch is not ours");
        energy(player, 0);
        pass(player, 1);
        helper.assertTrue(!player.mayFly(), "without power");
        energy(player, 1_000);
        pass(player, 1);
        helper.assertTrue(player.mayFly(), "with power again");
        ModConfig.SYNCED.flight.set(false);
        pass(player, 1);
        boolean may = player.mayFly();
        ModConfig.SYNCED.flight.set(true);
        helper.assertTrue(!may, "switched off by the server");
        pass(player, 1);
        Forms.toggle(player);
        pass(player, 1);
        helper.assertTrue(form(player).scene().isPresent() && !player.mayFly(), "while it leaves");
        pass(player, 40);
        helper.assertTrue(form(player).worn().isEmpty() && !player.mayFly(), "without it: " + form(player));
        Forms.wear(player, null);
        Forms.wear(player, FormType.RIVET);
        pass(player, 2);
        helper.assertTrue(!player.mayFly(), "in a Rivet");
        done(helper, player);
    }

    private static void creative(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        player.setGameMode(GameType.CREATIVE);
        takeOff(player);
        pass(player, 3);
        helper.assertTrue(player.getAbilities().flying && form(player).flight() == FlightMode.NONE, "without a suit it is none of ours: " + form(player));
        Forms.wear(player, FormType.STARLING);
        pass(player, 3);
        mode(helper, player, FlightMode.HOVER, "creative");
        energy(player, 0);
        use(player, Wish.BOOST, 1);
        pass(player, 20);
        mode(helper, player, FlightMode.BOOST, "creative needs no power");
        equal(helper, vitals(player).energy(), 0, "energy");
        Forms.wear(player, null);
        pass(player, 3);
        helper.assertTrue(player.getAbilities().flying && player.mayFly() && form(player).flight() == FlightMode.NONE, "creative flight goes on: " + form(player));
        Forms.wear(player, FormType.STARLING);
        pass(player, 2);
        player.setGameMode(GameType.SPECTATOR);
        pass(player, 3);
        helper.assertTrue(player.getAbilities().flying && player.mayFly() && form(player).flight() == FlightMode.NONE, "a spectator flies as ever: " + form(player));
        done(helper, player);
    }

    private static void modes(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        use(player, Wish.BOOST, 1);
        pass(player, 1);
        mode(helper, player, FlightMode.NONE, "boosting on the ground");
        takeOff(player);
        pass(player, 1);
        mode(helper, player, FlightMode.HOVER, "flying");
        player.setSprinting(true);
        pass(player, 1);
        mode(helper, player, FlightMode.FLY, "sprinting");
        use(player, Wish.BOOST, 1);
        pass(player, 1);
        mode(helper, player, FlightMode.BOOST, "boosting");
        use(player, Wish.BOOST, 0);
        pass(player, 1);
        mode(helper, player, FlightMode.FLY, "let go");
        player.setSprinting(false);
        land(helper, player);
        pass(player, 1);
        mode(helper, player, FlightMode.NONE, "landed");
        done(helper, player);
    }

    /** What the server sees or what the client says, whichever is dearer. */
    private static void price(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        player.setNoGravity(true);
        for (boolean says : new boolean[] {true, false}) {
            for (FlightMode mode : new FlightMode[] {FlightMode.HOVER, FlightMode.FLY, FlightMode.BOOST}) {
                energy(player, FULL);
                if (!player.getAbilities().flying) takeOff(player);
                player.setSprinting(says && mode == FlightMode.FLY);
                use(player, Wish.BOOST, says && mode == FlightMode.BOOST ? 1 : 0);
                double step = says ? 0 : Flight.speed(FormType.STARLING, mode);
                fly(player, 20, step);
                int before = vitals(player).energy();
                fly(player, 100, step);
                equal(helper, before - vitals(player).energy(), 100 * (WORN + Flight.cost(FormType.STARLING, mode)), mode + (says ? " only claimed" : " only seen"));
            }
        }
        double fast = 3 * Flight.speed(FormType.STARLING, FlightMode.BOOST);
        fly(player, 20, fast);
        int before = vitals(player).energy();
        fly(player, 100, fast);
        helper.assertTrue(before - vitals(player).energy() > 100 * (WORN + 2 * Flight.cost(FormType.STARLING, FlightMode.BOOST)), "faster than allowed is dearer still: " + (before - vitals(player).energy()));
        land(helper, player);
        pass(player, 20);
        before = vitals(player).energy();
        pass(player, 100);
        equal(helper, before - vitals(player).energy(), 100 * WORN, "on foot");
        done(helper, player);
    }

    private static void secret(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        takeOff(player);
        player.getAbilities().flying = false;
        pass(player, 70);
        helper.assertTrue(!player.getAbilities().flying, "noticed too early");
        pass(player, 15);
        helper.assertTrue(player.getAbilities().flying, "nobody notices");
        mode(helper, player, FlightMode.HOVER, "noticed");
        int before = vitals(player).energy();
        pass(player, 100);
        helper.assertTrue(before - vitals(player).energy() >= 100 * Flight.cost(FormType.STARLING, FlightMode.HOVER), "and it costs");
        land(helper, player);
        pass(player, 100);
        helper.assertTrue(!player.getAbilities().flying, "standing is not flying");
        done(helper, player);
    }

    private static void sink(ServerPlayer player, double step) {
        player.setPos(player.getX(), player.getY() - step, player.getZ());
        player.fallDistance += step;
        pass(player, 1);
    }

    private static void dry(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        takeOff(player);
        player.setPos(player.getX(), player.getY() + 40, player.getZ());
        energy(player, 500);
        pass(player, 20);
        mode(helper, player, FlightMode.SINK, "out of power");
        helper.assertTrue(!player.getAbilities().flying && !player.mayFly() && vitals(player).energy() == 0, "still flying");
        double slow = Flight.speed(FormType.STARLING, FlightMode.SINK);
        for (int i = 0; i < 30; i++) {
            sink(player, slow);
            mode(helper, player, FlightMode.SINK, "sinking");
            equal(helper, player.fallDistance, 0, "fall distance while sinking");
        }
        // The server lets them fall by itself in every tick and then takes its own landing for theirs.
        player.setOnGround(true);
        pass(player, 1);
        mode(helper, player, FlightMode.SINK, "ground is only where there is some");
        player.setOnGround(false);
        energy(player, 50_000);
        pass(player, 1);
        mode(helper, player, FlightMode.HOVER, "charged on the way down");
        helper.assertTrue(player.getAbilities().flying && player.mayFly(), "not caught");
        energy(player, 0);
        pass(player, 2);
        mode(helper, player, FlightMode.SINK, "empty again");
        sink(player, slow);
        player.causeFallDamage(player.fallDistance, 1F, player.damageSources().fall());
        land(helper, player);
        pass(player, 1);
        mode(helper, player, FlightMode.NONE, "on the ground");
        equal(helper, player.getHealth(), 20, "health after landing");
        // Who does not sink but drops, falls.
        energy(player, 50_000);
        takeOff(player);
        player.setPos(player.getX(), player.getY() + 10, player.getZ());
        pass(player, 1);
        energy(player, 0);
        pass(player, 1);
        for (int i = 0; i < 5; i++) sink(player, 2);
        helper.assertTrue(player.fallDistance > 7, "dropping like a stone counts: " + player.fallDistance);
        done(helper, player);
    }

    private static void sonic(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        takeOff(player);
        pass(player, 1);
        player.hurtServer(helper.getLevel(), player.damageSources().sonicBoom(mob(helper, EntityTypes.IRON_GOLEM, 7, 7)), 2F);
        pass(player, 1);
        mode(helper, player, FlightMode.SINK, "the power is cut");
        helper.assertTrue(!player.mayFly() && !player.getAbilities().flying, "still flying");
        helper.runAfterDelay(35, () -> {
            pass(player, 1);
            mode(helper, player, FlightMode.SINK, "after 35 ticks");
        });
        helper.runAfterDelay(45, () -> {
            pass(player, 1);
            mode(helper, player, FlightMode.HOVER, "after 45 ticks");
            helper.assertTrue(player.getAbilities().flying && player.mayFly(), "not caught");
            done(helper, player);
        });
    }

    private static void falls(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        ModConfig.SYNCED.flight.set(false); // whoever may fly never falls, that is the game's own rule
        pass(player, 1);
        player.causeFallDamage(100, 1F, player.damageSources().fall());
        float health = player.getHealth();
        energy(player, 0);
        pass(player, 1);
        player.causeFallDamage(12, 1F, player.damageSources().fall());
        ModConfig.SYNCED.flight.set(true);
        equal(helper, health, 20, "health after 100 blocks with power");
        helper.assertTrue(player.getHealth() < 20, "without power it hurts");
        done(helper, player);
    }

    private static void undress(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        takeOff(player);
        pass(player, 1);
        Forms.toggle(player);
        helper.assertTrue(form(player).scene().isEmpty() && form(player).wears(FormType.STARLING), "taken off in the air: " + form(player));
        energy(player, 0);
        pass(player, 1);
        Forms.toggle(player);
        helper.assertTrue(form(player).scene().isEmpty(), "taken off while sinking");
        energy(player, FULL);
        pass(player, 1);
        // By command it goes at once, and they still come down gently.
        StarlingTests.command(player, "scultech form none");
        pass(player, 1);
        helper.assertTrue(form(player).worn().isEmpty() && !player.mayFly(), "form none: " + form(player));
        mode(helper, player, FlightMode.SINK, "without the suit");
        for (int i = 0; i < 5; i++) sink(player, Flight.speed(FormType.STARLING, FlightMode.SINK));
        equal(helper, player.fallDistance, 0, "fall distance");
        land(helper, player);
        pass(player, 1);
        mode(helper, player, FlightMode.NONE, "down");
        pass(player, 100);
        mode(helper, player, FlightMode.NONE, "and it stays so");
        Forms.wear(player, FormType.STARLING);
        pass(player, 1);
        Forms.toggle(player);
        helper.assertTrue(form(player).scene().map(scene -> scene.type() == SceneType.STARLING_LEAVE).orElse(false), "on the ground: " + form(player));
        done(helper, player);
    }

    private static void boost(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        takeOff(player);
        energy(player, FULL * 8 / 100 + 1_000);
        use(player, Wish.BOOST, 1);
        pass(player, 1);
        mode(helper, player, FlightMode.BOOST, "a little above 8 percent");
        pass(player, 30);
        helper.assertTrue(vitals(player).energy() < FULL * 8 / 100, "not used up: " + vitals(player).energy());
        mode(helper, player, FlightMode.HOVER, "below 8 percent");
        use(player, Wish.BOOST, 1);
        pass(player, 1);
        mode(helper, player, FlightMode.HOVER, "asked again below 8 percent");
        energy(player, FULL);
        pass(player, 2);
        mode(helper, player, FlightMode.HOVER, "charged, but the key has to be pressed again");
        use(player, Wish.BOOST, 1);
        pass(player, 1);
        mode(helper, player, FlightMode.BOOST, "pressed again");
        done(helper, player);
    }

    private static void launch(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        player.fallDistance = 30;
        use(player, Wish.LAUNCH, 0);
        equal(helper, vitals(player).energy(), FULL - 5_000, "price"); // the first tick is before the first bill
        equal(helper, player.fallDistance, 0, "caught");
        use(player, Wish.LAUNCH, 0);
        equal(helper, vitals(player).energy(), FULL - 5_000, "only once a second");
        helper.runAfterDelay(21, () -> {
            energy(player, 4_999);
            use(player, Wish.LAUNCH, 0);
            equal(helper, vitals(player).energy(), 4_999, "too little");
            energy(player, FULL);
            takeOff(player);
            use(player, Wish.LAUNCH, 0);
            equal(helper, vitals(player).energy(), FULL, "in flight there is nothing to start");
            player.getAbilities().flying = false;
            use(player, Wish.LAUNCH, 0);
            equal(helper, vitals(player).energy(), FULL - 5_000, "again after a second");
            done(helper, player);
        });
    }

    private static void login(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        takeOff(player);
        pass(player, 1);
        player = StarlingTests.relog(helper, player);
        helper.assertTrue(player.getAbilities().flying && player.mayFly(), "in the air at login: flying " + player.getAbilities().flying + ", allowed " + player.mayFly());
        player.setOnGround(false);
        pass(player, 1);
        helper.assertTrue(player.getAbilities().flying, "dropped in the first tick");
        mode(helper, player, FlightMode.HOVER, "after login");
        done(helper, player);
    }

    private static void dryLogin(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        takeOff(player);
        player.setPos(player.getX(), player.getY() + 40, player.getZ());
        energy(player, 0);
        pass(player, 2);
        mode(helper, player, FlightMode.SINK, "out of power");
        player = StarlingTests.relog(helper, player);
        player.setOnGround(false);
        double slow = Flight.speed(FormType.STARLING, FlightMode.SINK);
        for (int i = 0; i < 20; i++) {
            sink(player, slow);
            mode(helper, player, FlightMode.SINK, "sinking after login");
            equal(helper, player.fallDistance, 0, "fall distance after login");
        }
        land(helper, player);
        pass(player, 1);
        mode(helper, player, FlightMode.NONE, "on the ground");
        done(helper, player);
    }

    private static void vines(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        BlockPos wall = new BlockPos(4, 3, 5), vine = new BlockPos(4, 3, 4);
        helper.setBlock(wall, net.minecraft.world.level.block.Blocks.STONE);
        helper.setBlock(vine, net.minecraft.world.level.block.Blocks.LADDER);
        takeOff(player);
        player.setPos(player.getX(), helper.absolutePos(vine).getY() + 2, player.getZ());
        energy(player, 0);
        pass(player, 2);
        mode(helper, player, FlightMode.SINK, "out of power");
        player.setPos(player.getX(), helper.absolutePos(vine).getY() + 0.2, player.getZ());
        pass(player, 1);
        helper.assertTrue(player.onClimbable(), "not at the ladder");
        mode(helper, player, FlightMode.SINK, "past a ladder");
        // Vanilla leaves the flag on for riders. They are carried, they do not fly.
        energy(player, 100_000);
        land(helper, player);
        pass(player, 1);
        net.minecraft.world.entity.Entity mount = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new BlockPos(2, 0, 2));
        helper.assertTrue(player.startRiding(mount, true, false), "could not ride");
        player.getAbilities().flying = true;
        pass(player, 5);
        mode(helper, player, FlightMode.NONE, "on a pig");
        player.stopRiding();
        done(helper, player);
    }

    // ---- laser

    private static void ramp(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 0);
        LivingEntity golem = mob(helper, EntityTypes.IRON_GOLEM, 4, 5);
        int start = vitals(player).energy();
        ticking(helper, player);
        use(player, Wish.CUT, 1);
        helper.assertTrue(form(player).cutting(), "off");
        float[] damage = {8, 9, 10, 11, 12, 12};
        float sum = 0;
        for (int i = 0; i < damage.length; i++) {
            float expected = sum += damage[i];
            helper.runAfterDelay(5 + 10 * i, () -> equal(helper, lost(golem), expected, "damage so far"));
        }
        helper.runAfterDelay(59, () -> {
            long ticks = Math.round(vitals(player).heat()); // 1.5 more and 0.5 less in every tick
            double used = start - vitals(player).energy();
            helper.assertTrue(ticks >= 57 && ticks <= 60, "heat after 59 ticks: " + ticks);
            helper.assertTrue(used >= ticks * 300 && used <= (ticks + 1) * (300 + WORN + 20), "energy for " + ticks + " ticks: " + used);
            helper.assertTrue(golem.isOnFire(), "it burns");
            use(player, Wish.CUT, 0);
            helper.assertTrue(!form(player).cutting(), "still on");
            float now = lost(golem);
            helper.runAfterDelay(12, () -> {
                equal(helper, lost(golem), now, "let go");
                use(player, Wish.CUT, 1); // from the beginning again
                helper.runAfterDelay(5, () -> {
                    equal(helper, lost(golem), now + 8, "a new start");
                    done(helper, player);
                });
            });
        });
    }

    private static void heat(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        player.setXRot(-90F);
        takeOff(player);
        ticking(helper, player);
        use(player, Wish.CUT, 1);
        helper.runAfterDelay(90, () -> helper.assertTrue(form(player).cutting(), "off after 90 ticks, heat " + vitals(player).heat()));
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(!form(player).cutting() && vitals(player).heat() == 0, "the vents did not open: heat " + vitals(player).heat());
            helper.assertTrue(!Cutter.usable(player), "usable with open vents");
            use(player, Wish.CUT, 1);
            helper.assertTrue(!form(player).cutting(), "on with open vents");
            mode(helper, player, FlightMode.HOVER, "flight goes on");
            helper.assertTrue(Flight.allowed(player) && Forms.ready(player), "everything is locked");
        });
        helper.runAfterDelay(175, () -> {
            helper.assertTrue(!form(player).cutting(), "came back by itself");
            use(player, Wish.CUT, 1);
            helper.assertTrue(form(player).cutting(), "still locked after three seconds");
            done(helper, player);
        });
    }

    private static void targets(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 0), other = Tests.player(helper, new BlockPos(1, 0, 5), "other");
        Wolf wolf = mob(helper, EntityTypes.WOLF, 4, 3);
        wolf.tame(player);
        LivingEntity golem = mob(helper, EntityTypes.IRON_GOLEM, 4, 5), behind = mob(helper, EntityTypes.IRON_GOLEM, 4, 8);
        player.setXRot(12F); // through the wolf
        use(player, Wish.CUT, 1);
        pass(player, 1);
        equal(helper, lost(wolf), 0, "damage to their own wolf");
        equal(helper, lost(golem), 8, "damage behind the wolf");
        equal(helper, lost(behind), 0, "damage behind the first");
        use(player, Wish.CUT, 0);
        // A lens makes it stronger, a player takes less, a wall stops it.
        golem.discard();
        wolf.discard();
        helper.runAfterDelay(2, () -> {
            player.setXRot(0F);
            float yaw = (float) Math.toDegrees(Math.atan2(player.getX() - other.getX(), other.getZ() - player.getZ()));
            player.setYRot(yaw);
            Cutter.Beam beam = Cutter.aim(player, yaw, 0F);
            helper.assertTrue(beam.target() == other, "misses the player: " + beam);
        });
        helper.runAfterDelay(8, () -> {
            for (int y = 0; y < 3; y++) helper.setBlock(new BlockPos(4, y, 6), Blocks.STONE);
            Cutter.Beam wall = Cutter.aim(player, 0F, 0F);
            helper.assertTrue(wall.target() == null && wall.block() != null, "through the wall: " + wall);
            ModAttachments.setForm(player, form(player).withSuit(lens(), false));
            equal(helper, Cutter.damage(player, 0), 8 + ModConfig.SYNCED.focusLens.get(), "with a Focus Lens");
            equal(helper, Cutter.damage(player, 1_000), 12 + ModConfig.SYNCED.focusLens.get(), "with a Focus Lens, warm");
            ModAttachments.setForm(player, form(player).withSuit(StarlingTests.suit(FULL), false));
        });
        helper.runAfterDelay(9, () -> {
            // Hits are ten ticks apart, so this one starts from zero.
            helper.assertTrue(lost(other) == 0, "hurt before");
            ServerPlayer second = wearing(helper, 1, 0);
            use(second, Wish.CUT, 1);
            pass(second, 1);
            equal(helper, lost(other), 8 * 0.6F, "damage to a player");
            behind.discard();
            done(helper, player, other, second);
        });
    }

    private static net.minecraft.world.item.ItemStack lens() {
        return with(SuitModule.FOCUS_LENS);
    }

    private static net.minecraft.world.item.ItemStack with(SuitModule... modules) {
        var suit = StarlingTests.suit(FULL);
        suit.set(ModComponents.SUIT, dev.scultech.gantry.Gantry.data(suit).withModules(List.of(modules)));
        return suit;
    }

    private static void overdrive(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        equal(helper, Flight.speed(player, FlightMode.BOOST) * 20, 36, "blocks per second as built");
        ModAttachments.setForm(player, form(player).withSuit(with(SuitModule.OVERDRIVE_THRUSTERS), false));
        equal(helper, Flight.speed(player, FlightMode.BOOST) * 20, 48, "blocks per second");
        equal(helper, Flight.cost(player, FlightMode.BOOST), 800, "energy per tick");
        equal(helper, Flight.cost(player, FlightMode.FLY), Flight.cost(FormType.STARLING, FlightMode.FLY), "flying costs what it did");
        ModAttachments.setForm(player, form(player).withSuit(with(SuitModule.SOLAR_SKIN), false));
        energy(player, 100_000);
        BlockPos head = BlockPos.containing(player.getEyePosition());
        boolean sun = helper.getLevel().isBrightOutside() && helper.getLevel().canSeeSky(head) && !helper.getLevel().isRainingAt(head);
        pass(player, 20);
        equal(helper, vitals(player).energy(), 100_000 + 20 * ((sun ? 40 : 0) - WORN), "energy after a second, sun: " + sun);
        done(helper, player);
    }

    private static void quarry(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 0);
        ModAttachments.setForm(player, form(player).withSuit(with(SuitModule.QUARRY_LENS, SuitModule.BORING_GAUNTLET), false));
        BlockPos eyes = new BlockPos(4, 1, 7), next = eyes.south();
        helper.setBlock(eyes, Blocks.STONE);
        helper.setBlock(next, Blocks.OBSIDIAN);
        helper.setBlock(eyes.above(), Blocks.STONE);
        ticking(helper, player);
        player.setXRot(0F);
        use(player, Wish.CUT, 1);
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(helper.getBlockState(eyes).is(Blocks.STONE), "mined without a pickaxe");
            helper.assertTrue(vitals(player).heat() > 5, "burning makes heat");
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
        });
        helper.runAfterDelay(18, () -> {
            helper.assertTrue(helper.getBlockState(eyes).is(Blocks.STONE), "faster than by hand"); // five ticks with the bonus of the suit
            player.setOnGround(false); // no slower in the air
        });
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(helper.getBlockState(eyes).isAir(), "not mined");
            equal(helper, player.getMainHandItem().getDamageValue(), 2, "wear of the pickaxe");
            helper.assertTrue(helper.getBlockState(eyes.above()).isAir(), "the Boring Gauntlet did not help from afar");
        });
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(helper.getBlockState(next).is(Blocks.OBSIDIAN), "obsidian with an iron pickaxe");
            use(player, Wish.CUT, 0);
            for (var item : helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(12))) item.discard();
            done(helper, player);
        });
    }

    private static void shrike(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 0);
        ModAttachments.setForm(player, form(player).withSuit(with(SuitModule.SHRIKE_FINS), false));
        LivingEntity golem = mob(helper, EntityTypes.IRON_GOLEM, 4, 4), other = mob(helper, EntityTypes.IRON_GOLEM, 1, 4);
        Wolf wolf = mob(helper, EntityTypes.WOLF, 6, 2);
        wolf.tame(player);
        ticking(helper, player);
        helper.runAfterDelay(15, () -> {
            equal(helper, lost(golem) + lost(other), 0, "struck without a fight");
            energy(player, 100_000);
            golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1F);
            wolf.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1F);
        });
        helper.runAfterDelay(30, () -> {
            equal(helper, lost(golem), 1 + 5, "one strike after the immune time");
            float before = lost(golem);
            golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2F);
            equal(helper, lost(golem), before + 2, "their own blow is not swallowed");
        });
        helper.runAfterDelay(90, () -> {
            equal(helper, lost(other), 0, "struck a bystander");
            helper.assertTrue(lost(wolf) <= 1, "struck their own wolf");
            helper.assertTrue(lost(golem) >= 1 + 2 + 3 * 5 && lost(golem) <= 3 + 5 * 5, "one strike a second: " + lost(golem));
            long strikes = Math.round((lost(golem) - 3) / 5);
            double worn = 100_000 - vitals(player).energy() - 1_000 * strikes; // taken ten ticks at a time
            helper.assertTrue(Math.abs(worn - 75 * WORN) <= 10 * WORN, "energy besides the strikes: " + worn);
            golem.discard();
            other.discard();
            wolf.discard();
            done(helper, player);
        });
    }

    private static void dragon(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 0);
        EnderDragon dragon = mob(helper, EntityTypes.ENDER_DRAGON, 4, 5);
        for (var part : dragon.getSubEntities()) part.setPos(dragon.position());
        use(player, Wish.CUT, 1);
        pass(player, 1);
        float lost = lost(dragon);
        dragon.discard();
        equal(helper, lost, 3, "damage"); // its body takes a quarter, and 1
        done(helper, player);
    }

    private static void ends(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, 4, 4);
        player.setXRot(-90F);
        for (String way : new String[] {"boost", "power", "undress", "command", "sonic", "death"}) {
            if (form(player).worn().isEmpty()) Forms.wear(player, FormType.STARLING);
            ModAttachments.setVitals(player, dev.scultech.form.Vitals.EMPTY.withEnergy(FULL));
            land(helper, player);
            pass(player, 1);
            use(player, Wish.CUT, 1);
            pass(player, 1);
            helper.assertTrue(form(player).cutting(), "off before " + way);
            switch (way) {
                case "boost" -> {
                    takeOff(player);
                    pass(player, 1);
                    helper.assertTrue(form(player).cutting(), "hovering is no reason to stop");
                    use(player, Wish.BOOST, 1);
                }
                case "power" -> energy(player, 299);
                case "undress" -> Forms.toggle(player);
                case "command" -> Forms.wear(player, null);
                case "sonic" -> Forms.lock(player, 40);
                default -> player.hurtServer(helper.getLevel(), player.damageSources().genericKill(), Float.MAX_VALUE);
            }
            pass(player, 2);
            helper.assertTrue(!form(player).cutting(), "still on after " + way);
            if (way.equals("boost")) {
                use(player, Wish.CUT, 1);
                helper.assertTrue(!form(player).cutting(), "on while boosting");
                use(player, Wish.BOOST, 0);
                pass(player, 2);
                helper.assertTrue(!form(player).cutting(), "came back by itself");
            }
            if (way.equals("undress")) Forms.interrupt(player);
        }
        done(helper, player);
    }

    private StarlingFlightTests() {}
}
