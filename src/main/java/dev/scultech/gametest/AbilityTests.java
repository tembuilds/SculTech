package dev.scultech.gametest;

import static dev.scultech.ability.Abilities.*;

import dev.scultech.ModConfig;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.AbilityServer;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SceneType;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** What abilities cost, hit and refuse. The player stands at (4, 0, y) and looks south, towards higher z. */
final class AbilityTests {
    private static final int FULL = FormType.RIVET.capacity;

    static void add(Tests tests) {
        tests.test("ability_lance_hits_first", 5, helper -> {
            ServerPlayer player = wearing(helper, FormType.RIVET, new BlockPos(4, 0, 0));
            LivingEntity near = golem(helper, 4, 3, 180), far = golem(helper, 4, 6, 180);
            check(helper, AbilityServer.lance(player, 0, 0, false), "refused");
            damage(helper, near, 8);
            damage(helper, far, 0);
            equal(helper, FULL - 1_500, vitals(player).energy(), "energy");
            equal(helper, 12, vitals(player).heat(), "heat");
            equal(helper, 12, remaining(player, ARC_LANCE), "cooldown");
            check(helper, !AbilityServer.lance(player, 0, 0, false), "shot again during the cooldown");
            equal(helper, FULL - 1_500, vitals(player).energy(), "energy after a refused shot");
            done(helper, player);
        });
        tests.test("ability_charged_lance_hits_all", 5, helper -> {
            ServerPlayer player = wearing(helper, FormType.RIVET, new BlockPos(4, 0, 0));
            LivingEntity near = cow(helper, 4, 3), far = golem(helper, 4, 6, 180);
            check(helper, AbilityServer.lance(player, 0, 0, true), "refused");
            check(helper, !near.isAlive(), "the near one survived 16 damage with 10 health");
            damage(helper, far, 16);
            equal(helper, FULL - 6_000, vitals(player).energy(), "energy");
            equal(helper, 40, vitals(player).heat(), "heat");
            done(helper, player);
        });
        tests.test("ability_charge_knocks_back", 5, helper -> {
            ServerPlayer player = wearing(helper, FormType.RIVET, new BlockPos(4, 0, 0));
            LivingEntity pig = helper.spawn(EntityTypes.HOGLIN, new BlockPos(4, 0, 3));
            AbilityServer.lance(player, 0, 0, true);
            check(helper, pig.getDeltaMovement().z > 0.5, "thrown back with only " + pig.getDeltaMovement().z);
            done(helper, player);
        });
        tests.test("ability_charge_must_be_held", 40, helper -> {
            ServerPlayer player = wearing(helper, FormType.RIVET, new BlockPos(4, 0, 0));
            use(player, Wish.CHARGE_LANCE, 0);
            use(player, Wish.LANCE, 20); // claims 20 ticks at once
            equal(helper, FULL - 1_500, vitals(player).energy(), "energy after a claimed charge");
            helper.runAfterDelay(13, () -> use(player, Wish.CHARGE_LANCE, 0));
            helper.runAfterDelay(33, () -> {
                use(player, Wish.LANCE, 20);
                equal(helper, FULL - 7_500, vitals(player).energy(), "energy after a real charge");
                done(helper, player);
            });
        });
        tests.test("ability_lance_overheats", 300, helper -> {
            ServerPlayer player = wearing(helper, FormType.RIVET, new BlockPos(4, 0, 4));
            int[] shots = {0, 0, 0}; // fired, tick, tick of the overheating
            helper.onEachTick(() -> {
                shots[1]++;
                player.doTick();
                if (shots[2] == 0) {
                    if (AbilityServer.lance(player, 180, -80, false)) shots[0]++;
                    if (Forms.ready(player)) return;
                    equal(helper, 16, shots[0], "shots until the vents open");
                    shots[2] = shots[1];
                } else if (shots[1] == shots[2] + 58) {
                    check(helper, !available(player, ARC_LANCE) && !AbilityServer.leap(player, 0, 5) && !AbilityServer.lance(player, 0, 0, false), "not locked for 60 ticks");
                } else if (shots[1] == shots[2] + 61) {
                    check(helper, AbilityServer.lance(player, 0, 0, false), "still locked after 60 ticks");
                    done(helper, player);
                }
            });
        });
        tests.test("ability_walls_protect", 5, helper -> {
            for (int x = 0; x < 9; x++) for (int y = 0; y < 5; y++) helper.setBlock(new BlockPos(x, y, 3), Blocks.STONE);
            LivingEntity golem = golem(helper, 4, 5, 180);
            ServerPlayer rivet = wearing(helper, FormType.RIVET, new BlockPos(4, 0, 1)), reaver = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 1));
            AbilityServer.lance(rivet, 0, 0, true);
            check(helper, AbilityServer.lash(reaver, 0, 0), "lash refused");
            damage(helper, golem, 0);
            Tests.remove(rivet);
            check(helper, AbilityServer.tendril(reaver, 0, 0, golem.getId()), "tendril refused");
            BlockPos grip = AbilityServer.gripBlock(reaver);
            check(helper, grip != null && helper.relativePos(grip).getZ() == 3, "tendril went through the wall: " + grip);
            done(helper, reaver);
        });
        tests.test("ability_lash_half_circle", 20, helper -> {
            ServerPlayer player = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 4));
            LivingEntity ahead = golem(helper, 4, 7, 180), right = golem(helper, 1, 5, 0), left = golem(helper, 7, 5, 0), behind = golem(helper, 4, 1, 0);
            check(helper, AbilityServer.lash(player, 0, 0), "refused");
            damage(helper, left, 0); // it comes round from the right
            each(helper, player, 6, () -> {
                damage(helper, ahead, 8);
                damage(helper, right, 8);
                damage(helper, left, 8);
                damage(helper, behind, 0);
                equal(helper, FormType.REAVER.capacity - 20, vitals(player).ichor(), "ichor");
            });
        });
        tests.test("ability_pounce_damage", 5, helper -> {
            ServerPlayer front = wearing(helper, FormType.STALKER, new BlockPos(2, 0, 2)), back = wearing(helper, FormType.STALKER, new BlockPos(6, 0, 2));
            LivingEntity facing = golem(helper, 2, 6, 180), away = golem(helper, 6, 6, 0);
            for (ServerPlayer player : new ServerPlayer[] {front, back}) {
                check(helper, AbilityServer.pounce(player, 0, 0), "refused");
                player.setPos(player.position().add(0, 0, 3)); // what the player's own game does
                player.doTick();
                equal(helper, FormType.STALKER.capacity - 25, vitals(player).ichor(), "ichor");
            }
            damage(helper, facing, 11);
            damage(helper, away, 22);
            check(helper, !AbilityServer.pounce(front, 0, 0), "again during the cooldown");
            Tests.remove(front);
            done(helper, back);
        });
        tests.test("ability_pounce_stops_at_wall", 30, helper -> {
            // Without moving nothing is hit, and the dash runs out.
            ServerPlayer player = wearing(helper, FormType.STALKER, new BlockPos(4, 0, 1));
            LivingEntity golem = golem(helper, 4, 6, 180);
            AbilityServer.pounce(player, 0, 0);
            each(helper, player, 20, () -> {
                player.setPos(player.position().add(0, 0, 3.5));
                player.doTick();
                damage(helper, golem, 0);
            });
        });
        tests.test("ability_tendril_mass", 60, helper -> {
            ServerPlayer player = wearing(helper, FormType.STALKER, new BlockPos(4, 0, 0));
            LivingEntity cow = helper.spawn(EntityTypes.COW, new BlockPos(4, 0, 7));
            check(helper, AbilityServer.tendril(player, 0, 10, cow.getId()), "refused");
            equal(helper, FormType.STALKER.capacity - 20, vitals(player).ichor(), "ichor");
            each(helper, player, 25, () -> {
                check(helper, cow.distanceTo(player) < 3, "the cow stopped at " + cow.distanceTo(player));
                damage(helper, cow, 0);
                LivingEntity golem = golem(helper, 4, 7, 180);
                cow.discard();
                double before = golem.position().z;
                check(helper, AbilityServer.tendril(player, 0, 0, golem.getId()), "refused with a golem");
                for (int i = 0; i < 5; i++) player.doTick();
                check(helper, golem.position().z == before && golem.getDeltaMovement().z > -0.01, "the golem was pulled");
            });
        });
        tests.test("ability_tendril_miss_is_free", 5, helper -> {
            ServerPlayer player = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 4));
            var ground = player.position();
            player.setPos(ground.add(0, 60, 0)); // the test box has a lid
            check(helper, !AbilityServer.tendril(player, 0, -90, -1), "held on to the sky");
            player.setPos(ground);
            equal(helper, FormType.REAVER.capacity, vitals(player).ichor(), "ichor");
            check(helper, AbilityServer.tendril(player, 0, 90, -1), "refused the floor");
            done(helper, player);
        });
        tests.test("ability_tendril_setting", 5, helper -> {
            ServerPlayer player = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 4));
            ModConfig.SYNCED.tendril.set(false);
            boolean allowed = AbilityServer.tendril(player, 0, 90, -1);
            ModConfig.SYNCED.tendril.set(true);
            check(helper, !allowed, "worked although switched off");
            done(helper, player);
        });
        tests.test("ability_spares_pets", 10, helper -> {
            ServerPlayer rivet = wearing(helper, FormType.RIVET, new BlockPos(4, 0, 0)), reaver = wearing(helper, FormType.REAVER, new BlockPos(2, 0, 1));
            Wolf wolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, new BlockPos(4, 0, 3));
            wolf.tame(rivet);
            LivingEntity golem = golem(helper, 4, 5, 180);
            AbilityServer.lance(rivet, 0, 12, false);
            damage(helper, wolf, 0);
            damage(helper, golem, 8); // past the wolf
            wolf.tame(reaver);
            check(helper, AbilityServer.lash(reaver, 0, 0), "refused");
            Tests.remove(rivet);
            each(helper, reaver, 5, () -> damage(helper, wolf, 0));
        });
        tests.test("ability_weaker_against_players", 5, helper -> {
            ServerPlayer player = wearing(helper, FormType.RIVET, new BlockPos(4, 0, 0)), other = Tests.player(helper, new BlockPos(4, 0, 4));
            AbilityServer.lance(player, 0, 0, false);
            damage(helper, other, 8 * 0.6F);
            Tests.remove(other);
            done(helper, player);
        });
        tests.test("ability_feast", 10, helper -> {
            ServerPlayer player = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 2));
            LivingEntity cow = cow(helper, 4, 4);
            cow.setHealth(1F);
            player.setHealth(10F);
            AbilityServer.lash(player, 0, 0);
            each(helper, player, 4, () -> {
                check(helper, !cow.isAlive(), "the cow lives");
                equal(helper, 12, player.getHealth(), "health");
            });
        });
        tests.test("ability_leap_from_ground", 10, helper -> {
            ServerPlayer player = wearing(helper, FormType.RIVET, new BlockPos(4, 0, 4));
            player.setOnGround(true);
            player.fallDistance = 9;
            check(helper, AbilityServer.leap(player, 0, 15), "refused on the ground");
            equal(helper, 0, player.fallDistance, "fall distance");
            equal(helper, FULL - 2_000, vitals(player).energy(), "energy");
            equal(helper, 15, vitals(player).heat(), "heat");
            ModAttachments.setVitals(player, Vitals.EMPTY.withEnergy(FULL));
            player.setOnGround(false);
            check(helper, !AbilityServer.leap(player, 0, 15), "leapt again in the air");
            done(helper, player);
        });
        tests.test("ability_cling_costs", 60, helper -> {
            for (int y = 0; y < 5; y++) helper.setBlock(new BlockPos(4, y, 5), Blocks.STONE);
            ServerPlayer player = wearing(helper, FormType.STALKER, new BlockPos(4, 1, 4));
            player.setPos(player.position().add(0, 0, 0.2)); // against the wall
            use(player, Wish.CLING, 1);
            for (int i = 0; i < 5; i++) player.doTick();
            equal(helper, FormType.STALKER.capacity - 2, vitals(player).ichor(), "ichor for the first moment");
            use(player, Wish.CLING, 0);
            player.setPos(player.position().add(0, 0, -2)); // away from it
            use(player, Wish.CLING, 1);
            helper.runAfterDelay(12, () -> {
                player.doTick();
                equal(helper, FormType.STALKER.capacity - 2, vitals(player).ichor(), "ichor away from the wall");
                done(helper, player);
            });
        });
        tests.test("ability_echo", 5, helper -> {
            ServerPlayer player = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 0));
            for (int x = 0; x < 9; x++) for (int y = 0; y < 5; y++) helper.setBlock(new BlockPos(x, y, 3), Blocks.STONE);
            LivingEntity hidden = golem(helper, 4, 5, 180);
            check(helper, AbilityServer.near(player).contains(hidden), "did not find it behind the wall");
            check(helper, AbilityServer.echo(player), "refused");
            equal(helper, FormType.REAVER.capacity - 40, vitals(player).ichor(), "ichor");
            equal(helper, 200, remaining(player, ECHO), "cooldown");
            done(helper, player);
        });
        tests.test("ability_nothing_without_form", 5, helper -> {
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 0));
            LivingEntity golem = golem(helper, 4, 3, 180);
            player.setOnGround(true);
            nothingWorks(helper, player, "unworn");
            for (FormType form : new FormType[] {FormType.RIVET, FormType.REAVER, FormType.STALKER}) {
                Forms.wear(player, form);
                fill(player);
                // Taking it off: worn, but in a scene.
                ModAttachments.setForm(player, ModAttachments.form(player).withScene(java.util.Optional.of(new dev.scultech.form.Scene(
                        form.isTech() ? SceneType.RIVET_EJECT : SceneType.SYMBIOTE_RETRACT, helper.getLevel().getGameTime(), 0F, 1F, player.position(), 0F, java.util.Optional.empty(), 1))));
                nothingWorks(helper, player, form + " in a scene");
                ModAttachments.setForm(player, ModAttachments.form(player).withScene(java.util.Optional.empty()));
                Forms.wear(player, null);
            }
            damage(helper, golem, 0);
            done(helper, player);
        });
        tests.test("ability_only_of_own_form", 5, helper -> {
            ServerPlayer reaver = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 0)), stalker = wearing(helper, FormType.STALKER, new BlockPos(4, 0, 0));
            check(helper, !AbilityServer.pounce(reaver, 0, 0) && !AbilityServer.lance(reaver, 0, 0, false), "Reaver did something foreign");
            check(helper, !AbilityServer.lash(stalker, 0, 0) && !AbilityServer.leap(stalker, 0, 5), "Stalker did something foreign");
            Tests.remove(reaver);
            done(helper, stalker);
        });
        tests.test("ability_too_poor", 5, helper -> {
            ServerPlayer rivet = wearing(helper, FormType.RIVET, new BlockPos(4, 0, 0)), reaver = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 0));
            ModAttachments.setVitals(rivet, Vitals.EMPTY.withEnergy(1_499));
            check(helper, !AbilityServer.lance(rivet, 0, 0, false), "shot with too little energy");
            ModAttachments.setVitals(rivet, Vitals.EMPTY.withEnergy(5_999));
            check(helper, AbilityServer.lance(rivet, 0, 0, true), "a full charge without the energy should be a normal shot");
            equal(helper, 4_499, vitals(rivet).energy(), "energy");
            ModAttachments.setVitals(reaver, Vitals.EMPTY.withIchor(FormType.REAVER.capacity / 10 - 1));
            check(helper, !AbilityServer.lash(reaver, 0, 0), "a starving symbiote obeyed");
            Tests.remove(rivet);
            done(helper, reaver);
        });
        tests.test("ability_free_in_creative", 5, helper -> {
            ServerPlayer player = wearing(helper, FormType.RIVET, new BlockPos(4, 0, 0));
            ModAttachments.setVitals(player, Vitals.EMPTY);
            player.setGameMode(GameType.CREATIVE);
            check(helper, AbilityServer.lance(player, 0, 0, true), "refused");
            equal(helper, 0, vitals(player).heat(), "heat");
            done(helper, player);
        });
    }

    private static void nothingWorks(GameTestHelper helper, ServerPlayer player, String when) {
        check(helper, !AbilityServer.lance(player, 0, 0, false) && !AbilityServer.lance(player, 0, 0, true), "lance " + when);
        check(helper, !AbilityServer.leap(player, 0, 5), "leap " + when);
        check(helper, !AbilityServer.lash(player, 0, 0) && !AbilityServer.pounce(player, 0, 0), "strike " + when);
        check(helper, !AbilityServer.tendril(player, 0, 90, -1) && !AbilityServer.echo(player), "Z " + when);

    }

    private static ServerPlayer wearing(GameTestHelper helper, FormType form, BlockPos feet) {
        ServerPlayer player = Tests.player(helper, feet);
        check(helper, Forms.wear(player, form), "could not wear " + form);
        fill(player);
        return player;
    }

    private static void fill(ServerPlayer player) {
        FormType form = ModAttachments.form(player).worn().orElseThrow();
        ModAttachments.setVitals(player, Vitals.EMPTY.withAmount(form, form.capacity));
    }

    private static void use(ServerPlayer player, Wish wish, int number) {
        AbilityServer.use(player, new Use(wish, 0F, 0F, number));
    }

    private static LivingEntity golem(GameTestHelper helper, int x, int z, float yaw) {
        return mob(helper, EntityTypes.IRON_GOLEM, x, z, yaw);
    }

    private static LivingEntity cow(GameTestHelper helper, int x, int z) {
        return mob(helper, EntityTypes.COW, x, z, 0);
    }

    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, int x, int z, float yaw) {
        T mob = helper.spawnWithNoFreeWill(type, new BlockPos(x, 0, z));
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        return mob;
    }

    private static Vitals vitals(ServerPlayer player) {
        return ModAttachments.vitals(player);
    }

    private static void damage(GameTestHelper helper, LivingEntity target, float expected) {
        equal(helper, expected, target.getMaxHealth() - target.getHealth(), "damage to " + target.getType().getDescription().getString());
    }

    private static void check(GameTestHelper helper, boolean ok, String problem) {
        helper.assertTrue(ok, problem);
    }

    private static void equal(GameTestHelper helper, double expected, double actual, String what) {
        helper.assertTrue(Math.abs(expected - actual) < 0.01, what + ": expected " + expected + ", was " + actual);
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        Tests.remove(player);
        helper.succeed();
    }

    /** Ticks the player that often, then checks and ends the test. */
    private static void each(GameTestHelper helper, ServerPlayer player, int ticks, Runnable last) {
        for (int i = 1; i <= ticks; i++) helper.runAfterDelay(i, () -> {
            try {
                player.doTick();
            } catch (net.minecraft.ReportedException e) { // its own message says nothing
                throw new IllegalStateException(e.getCause() + " at " + e.getCause().getStackTrace()[0], e);
            }
        });
        helper.runAfterDelay(ticks + 1, () -> {
            last.run();
            done(helper, player);
        });
    }

    private AbilityTests() {}
}
