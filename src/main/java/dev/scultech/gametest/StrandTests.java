package dev.scultech.gametest;

import static dev.scultech.ability.Abilities.*;

import dev.scultech.ModConfig;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.AbilityServer;
import dev.scultech.ability.Broodling;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.Growth;
import dev.scultech.form.Host;
import dev.scultech.form.Upgrade;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.level.gameevent.GameEvent;

/** Howler and Brood. The player looks south, towards higher z. */
final class StrandTests {
    static void add(Tests tests) {
        // Blasts of the tests around it reach 24 blocks and would hit the golem that must stay unhurt.
        tests.apart("howler_blast_line", 60, 24, helper -> {
            ServerPlayer player = wearing(helper, FormType.HOWLER, new BlockPos(4, 0, 0));
            LivingEntity near = golem(helper, 4, 3), far = golem(helper, 4, 7), beside = golem(helper, 7, 5);
            wish(player, Wish.BLAST);
            wish(player, Wish.CHARGE_BLAST);
            helper.runAfterDelay(15, () -> {
                wish(player, Wish.BLAST);
                damage(helper, near, 8);
                damage(helper, far, 8);
                damage(helper, beside, 0);
                equal(helper, FormType.HOWLER.capacity - 40, vitals(player).ichor(), "ichor");
                equal(helper, 60, remaining(player, BLAST), "cooldown");
                wish(player, Wish.CHARGE_BLAST);
                wish(player, Wish.CANCEL);
                damage(helper, near, 8);
                done(helper, player);
            });
        });
        tests.test("howler_blast_too_early", 60, helper -> {
            ServerPlayer player = wearing(helper, FormType.HOWLER, new BlockPos(4, 0, 0));
            LivingEntity near = golem(helper, 4, 3);
            wish(player, Wish.CHARGE_BLAST);
            wish(player, Wish.BLAST); // the server is behind, or the game cheats: it waits until the breath is drawn
            wish(player, Wish.CHARGE_BLAST);
            ticking(helper, player, 30);
            helper.runAfterDelay(9, () -> {
                damage(helper, near, 0);
                equal(helper, FormType.HOWLER.capacity, vitals(player).ichor(), "not paid yet");
            });
            helper.runAfterDelay(25, () -> {
                damage(helper, near, 8);
                double paid = FormType.HOWLER.capacity - vitals(player).ichor();
                helper.assertTrue(paid >= 40 && paid < 50, "paid once, and the upkeep: " + paid);
                done(helper, player);
            });
        });
        tests.test("howler_blast_dragon", 60, helper -> {
            ServerPlayer player = wearing(helper, FormType.HOWLER, new BlockPos(4, 0, 0));
            EnderDragon dragon = mob(helper, EntityTypes.ENDER_DRAGON, 4, 5);
            for (var part : dragon.getSubEntities()) part.setPos(dragon.position());
            blast(helper, player, () -> {
                damage(helper, dragon, 3); // its body takes a quarter, and 1
                dragon.discard();
                done(helper, player);
            });
        });
        tests.test("howler_blast_armour_and_walls", 60, helper -> {
            ServerPlayer player = wearing(helper, FormType.HOWLER, new BlockPos(4, 0, 0));
            Mob husk = mob(helper, EntityTypes.HUSK, 4, 3);
            husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            husk.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            husk.tick();
            for (int x = 0; x < 9; x++) for (int y = 0; y < 5; y++) helper.setBlock(new BlockPos(x, y, 5), Blocks.STONE);
            LivingEntity behind = golem(helper, 4, 7);
            blast(helper, player, () -> {
                damage(helper, husk, 8);
                damage(helper, behind, 0);
                done(helper, player);
            });
        });
        tests.test("howler_blast_grows_with_stage", 60, helper -> {
            ServerPlayer player = wearing(helper, FormType.HOWLER, new BlockPos(4, 0, 0), Upgrade.DEEP_VOICE, Upgrade.LONG_CALL, Upgrade.QUICK_BREATH, Upgrade.OPEN_THROAT);
            Genome g = ModAttachments.form(player).genome().orElseThrow();
            host(player, new Genome(g.strain(), 3, g.colour(), g.growth()));
            equal(helper, 16, blastDamage(player), "12 at stage III, and 4");
            equal(helper, 36, blastRange(player), "range");
            equal(helper, 8, blastCharge(player), "charge");
            equal(helper, 40, cooldown(player, BLAST), "cooldown");
            done(helper, player);
        });
        tests.test("howler_shockwave", 60, helper -> {
            ServerPlayer player = wearing(helper, FormType.HOWLER, new BlockPos(4, 0, 0), Upgrade.SHOCKWAVE), other = Tests.player(helper, new BlockPos(4, 0, 3));
            other.setYRot(180F);
            other.setYHeadRot(180F);
            other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
            other.startUsingItem(InteractionHand.MAIN_HAND);
            for (int i = 0; i < 10; i++) other.doTick();
            helper.assertTrue(other.isBlocking(), "blocks");
            blast(helper, player, () -> {
                helper.assertTrue(other.getCooldowns().isOnCooldown(new ItemStack(Items.SHIELD)) && !other.isBlocking(), "the shield is down");
                helper.assertTrue(other.getDeltaMovement().z > 0.6, "thrown back with " + other.getDeltaMovement().z);
                helper.assertTrue(other.getHealth() < other.getMaxHealth(), "hurt");
                Tests.remove(other);
                done(helper, player);
            });
        });
        tests.test("howler_resonance", 60, helper -> {
            ServerPlayer player = wearing(helper, FormType.HOWLER, new BlockPos(4, 0, 0), Upgrade.RESONANCE);
            LivingEntity hit = mob(helper, EntityTypes.HUSK, 4, 4), first = mob(helper, EntityTypes.HUSK, 7, 4), second = mob(helper, EntityTypes.HUSK, 7, 7), third = mob(helper, EntityTypes.HUSK, 1, 8), cow = mob(helper, EntityTypes.COW, 2, 4);
            blast(helper, player, () -> {
                damage(helper, hit, 8);
                damage(helper, first, 4);
                damage(helper, second, 4);
                damage(helper, third, 0);
                damage(helper, cow, 0);
                done(helper, player);
            });
        });
        tests.test("howler_hush", 60, helper -> {
            BlockPos sensor = new BlockPos(4, 0, 6);
            helper.setBlock(sensor, Blocks.SCULK_SENSOR);
            ServerPlayer player = wearing(helper, FormType.HOWLER, new BlockPos(4, 0, 1), Upgrade.HUSH);
            wish(player, Wish.SPECIAL);
            helper.assertTrue(remaining(player, HUSH) == 400, "cooldown " + remaining(player, HUSH));
            Mob cow = mob(helper, EntityTypes.COW, 6, 4);
            helper.runAfterDelay(5, () -> {
                cow.gameEvent(GameEvent.STEP);
                BlockPos at = helper.absolutePos(sensor);
                Blocks.SCULK_SENSOR.stepOn(helper.getLevel(), at, helper.getLevel().getBlockState(at), cow);
                helper.getLevel().gameEvent(null, GameEvent.EXPLODE, helper.absoluteVec(new net.minecraft.world.phys.Vec3(6, 1, 6)));
            });
            helper.runAfterDelay(25, () -> {
                helper.assertBlockProperty(sensor, SculkSensorBlock.PHASE, SculkSensorPhase.INACTIVE);
                Forms.wear(player, null);
                player.doTick();
                cow.gameEvent(GameEvent.HIT_GROUND);
            });
            helper.runAfterDelay(35, () -> {
                helper.assertBlockProperty(sensor, SculkSensorBlock.PHASE, SculkSensorPhase.ACTIVE);
                done(helper, player);
            });
        });

        tests.test("brood_call_and_limit", 300, helper -> {
            ServerPlayer player = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 4));
            wish(player, Wish.STRIKE);
            equal(helper, 1, brood(player).size(), "called");
            equal(helper, FormType.BROOD.capacity - 60, vitals(player).ichor(), "ichor");
            wish(player, Wish.STRIKE);
            equal(helper, 1, brood(player).size(), "not during the cooldown");
            Broodling one = brood(player).getFirst();
            equal(helper, 24, one.getMaxHealth(), "health");
            equal(helper, 600, one.ends() - one.born(), "lifetime");
            for (int i = 1; i <= 3; i++) helper.runAfterDelay(i * 101, () -> {
                player.doTick();
                wish(player, Wish.STRIKE);
            });
            for (int i = 1; i < 290; i++) helper.runAfterDelay(i, player::doTick);
            helper.runAfterDelay(210, () -> {
                equal(helper, 3, brood(player).size(), "three");
                fill(player);
                ready(player);
                wish(player, Wish.STRIKE);
                equal(helper, 3, brood(player).size(), "no fourth");
                equal(helper, FormType.BROOD.capacity, vitals(player).ichor(), "refused for free");
                // Retracting takes all of them along.
                Forms.wear(player, null);
                player.doTick();
                equal(helper, 0, brood(player).size(), "gone with the symbiote");
                done(helper, player);
            });
        });
        tests.test("brood_fights_for_its_owner", 200, helper -> {
            ServerPlayer player = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 2));
            Broodling creature = call(helper, player);
            Mob golem = helper.spawn(EntityTypes.COW, new BlockPos(4, 0, 7));
            golem.setNoAi(true);
            Wolf wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(7, 0, 7));
            wolf.tame(player);
            helper.assertTrue(!creature.canAttack(player) && !creature.canAttack(wolf), "neither owner nor pet");
            creature.doHurtTarget(helper.getLevel(), player);
            creature.doHurtTarget(helper.getLevel(), wolf);
            damage(helper, player, 0);
            damage(helper, wolf, 0);
            creature.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 5F);
            damage(helper, creature, 0);
            player.attack(golem);
            float after = golem.getHealth();
            ticking(helper, player, 160);
            helper.succeedWhen(() -> {
                helper.assertTrue(golem.getHealth() <= after - 4.9F || golem.isDeadOrDying(), "attacks what the player hit");
                damage(helper, wolf, 0);
                Tests.remove(player);
            });
        });
        tests.test("brood_players", 40, helper -> {
            ServerPlayer player = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 2)), other = Tests.player(helper, new BlockPos(4, 0, 6));
            Broodling creature = call(helper, player);
            helper.assertFalse(creature.canAttack(other), "a stranger who did nothing");
            creature.doHurtTarget(helper.getLevel(), other);
            damage(helper, other, 0);
            player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(other), 1F);
            helper.assertTrue(creature.canAttack(other), "somebody who attacks the owner");
            Tests.remove(other);
            done(helper, player);
        });
        tests.test("brood_against_brood", 40, helper -> {
            ServerPlayer player = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 2)), other = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 7));
            Broodling mine = call(helper, player), theirs = call(helper, other);
            var sources = helper.getLevel().damageSources();
            player.hurtServer(helper.getLevel(), sources.playerAttack(other), 1F);
            player.setInvulnerableTime(0);
            helper.assertTrue(theirs.doHurtTarget(helper.getLevel(), player), "their creature joins in");
            player.setInvulnerableTime(0);
            player.hurtServer(helper.getLevel(), sources.mobAttack(mob(helper, EntityTypes.HUSK, 7, 2)), 1F);
            helper.assertTrue(mine.canAttack(other) && mine.canAttack(theirs), "the fight goes on, whoever struck last");
            Tests.remove(other);
            done(helper, player);
        });
        tests.test("brood_pet_of_somebody_offline", 40, helper -> {
            ServerPlayer player = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 2));
            Broodling creature = call(helper, player);
            Wolf wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(4, 0, 6));
            helper.assertTrue(creature.canAttack(wolf), "a wild wolf");
            wolf.setOwnerReference(EntityReference.of(java.util.UUID.randomUUID()));
            helper.assertFalse(creature.canAttack(wolf), "the pet of somebody who is not there");
            done(helper, player);
        });
        tests.test("brood_drops_nothing", 60, helper -> {
            ServerPlayer player = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 4), Upgrade.ARCHERS), other = Tests.player(helper, new BlockPos(1, 0, 1));
            call(helper, player);
            ready(player);
            Broodling archer = call(helper, player);
            helper.assertTrue(archer.isArcher() && archer.getMainHandItem().is(Items.BOW), "every second one has a bow");
            DamageSource source = helper.getLevel().damageSources().playerAttack(other);
            for (Broodling each : List.copyOf(brood(player))) {
                each.hurtServer(helper.getLevel(), source, 1_000F);
                helper.assertTrue(each.isDeadOrDying(), "dead");
            }
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(helper.getEntities(EntityTypes.ITEM).isEmpty(), "no loot");
                helper.assertTrue(helper.getEntities(EntityTypes.EXPERIENCE_ORB).isEmpty(), "no experience");
                Tests.remove(other);
                done(helper, player);
            });
        });
        tests.test("brood_arrow", 120, helper -> {
            ServerPlayer player = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 0), Upgrade.ARCHERS, Upgrade.SHARP_TEETH);
            call(helper, player).discard();
            ready(player);
            Broodling archer = call(helper, player);
            Mob golem = mob(helper, EntityTypes.IRON_GOLEM, 4, 7);
            helper.runAfterDelay(20, () -> archer.performRangedAttack(golem, 1F));
            ticking(helper, player, 60);
            helper.runAfterDelay(45, () -> {
                damage(helper, golem, 5.6F); // 80 percent of 7
                done(helper, player);
            });
        });
        tests.test("brood_bloom_and_end", 60, helper -> {
            ServerPlayer player = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 2), Upgrade.THICK_SHELLS, Upgrade.LONG_LIFE, Upgrade.BIGGER_BROOD);
            equal(helper, 4, broodMost(player), "limit");
            Broodling creature = call(helper, player);
            equal(helper, 36, creature.getMaxHealth(), "health");
            long ends = creature.ends();
            equal(helper, 1_000, ends - creature.born(), "lifetime");
            mob(helper, EntityTypes.HUSK, 4, 6).hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1_000F);
            equal(helper, ends + 100, creature.ends(), "after the player's kill");
            mob(helper, EntityTypes.HUSK, 4, 6).hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(creature), 1_000F);
            equal(helper, ends + 200, creature.ends(), "after its own kill");
            player.kill(helper.getLevel());
            player.doTick();
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(creature.isRemoved(), "gone when the owner dies");
                done(helper, player);
            });
        });
        tests.test("brood_leaves_with_the_player", 40, helper -> {
            ServerPlayer player = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 2));
            Broodling creature = call(helper, player);
            Tests.remove(player);
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(creature.isRemoved(), "still there after logging out");
                helper.succeed();
            });
        });
        tests.test("brood_time_runs_out", 80, helper -> {
            var seconds = ModConfig.SYNCED.callSeconds;
            seconds.set(1);
            ServerPlayer player = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 2), Upgrade.BURST);
            Broodling creature;
            try {
                creature = call(helper, player);
            } finally {
                seconds.set(seconds.getDefault());
            }
            Mob husk = mob(helper, EntityTypes.CREEPER, 4, 6), cow = mob(helper, EntityTypes.COW, 5, 5);
            ticking(helper, player, 40);
            helper.runAfterDelay(15, () -> creature.setPos(husk.position().add(-1, 0, 0)));
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(creature.isRemoved(), "falls apart after a second");
                damage(helper, husk, 6);
                damage(helper, cow, 0);
                damage(helper, player, 0);
                done(helper, player);
            });
        });
        tests.test("brood_behemoth", 60, helper -> {
            ServerPlayer player = wearing(helper, FormType.BROOD, new BlockPos(4, 0, 2), Upgrade.BEHEMOTH);
            wish(player, Wish.SPECIAL);
            Broodling giant = brood(player).getFirst();
            helper.assertTrue(giant.isBehemoth(), "a giant");
            equal(helper, 80, giant.getMaxHealth(), "health");
            equal(helper, 400, giant.ends() - giant.born(), "lifetime");
            equal(helper, 1_200, remaining(player, BEHEMOTH), "cooldown");
            call(helper, player);
            equal(helper, 2, brood(player).size(), "it takes no place from the others");
            Mob golem = mob(helper, EntityTypes.IRON_GOLEM, 4, 6);
            giant.doHurtTarget(helper.getLevel(), golem);
            damage(helper, golem, 12);
            done(helper, player);
        });
    }

    // ---- helpers ----

    private static ServerPlayer wearing(GameTestHelper helper, FormType form, BlockPos feet, Upgrade... upgrades) {
        ServerPlayer player = Tests.player(helper, feet);
        helper.assertTrue(Forms.wear(player, form), "could not wear " + form);
        host(player, ModAttachments.form(player).genome().orElseThrow().withGrowth(
                new Growth(List.of(upgrades), 0, java.util.Arrays.stream(upgrades).filter(Upgrade::last).findFirst())));
        fill(player);
        return player;
    }

    private static void host(ServerPlayer player, Genome genome) {
        ModAttachments.setForm(player, ModAttachments.form(player).withHost(Host.SYMBIOTE, Optional.of(genome)));
    }

    private static void fill(ServerPlayer player) {
        FormType form = ModAttachments.form(player).worn().orElseThrow();
        ModAttachments.setVitals(player, vitals(player).withAmount(form, form.capacity));
    }

    /** Forgets every cooldown. */
    private static void ready(ServerPlayer player) {
        FormType form = ModAttachments.form(player).worn().orElseThrow();
        ModAttachments.setVitals(player, Vitals.EMPTY.withAmount(form, form.capacity));
    }

    private static void wish(ServerPlayer player, Wish wish) {
        AbilityServer.use(player, new Use(wish, 0F, 0F, 0));
    }

    private static void blast(GameTestHelper helper, ServerPlayer player, Runnable then) {
        wish(player, Wish.CHARGE_BLAST);
        helper.runAfterDelay(15, () -> {
            wish(player, Wish.BLAST);
            then.run();
        });
    }

    private static List<Broodling> brood(ServerPlayer player) {
        return player.level().getEntitiesOfClass(Broodling.class, player.getBoundingBox().inflate(40), b -> b.isAlive() && b.isFrom(player)).stream()
                .sorted(Comparator.comparingInt(Broodling::getId)).toList();
    }

    private static Broodling call(GameTestHelper helper, ServerPlayer player) {
        int before = brood(player).size();
        wish(player, Wish.STRIKE);
        List<Broodling> brood = brood(player);
        helper.assertTrue(brood.size() == before + 1, "nothing came");
        return brood.getLast();
    }

    private static void ticking(GameTestHelper helper, ServerPlayer player, int ticks) {
        for (int i = 1; i <= ticks; i++) helper.runAfterDelay(i, () -> {
            if (!player.isRemoved()) player.doTick();
        });
    }

    private static LivingEntity golem(GameTestHelper helper, int x, int z) {
        return mob(helper, EntityTypes.IRON_GOLEM, x, z);
    }

    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, int x, int z) {
        return helper.spawnWithNoFreeWill(type, new BlockPos(x, 0, z));
    }

    private static Vitals vitals(ServerPlayer player) {
        return ModAttachments.vitals(player);
    }

    private static void damage(GameTestHelper helper, LivingEntity target, float expected) {
        equal(helper, expected, target.getMaxHealth() - target.getHealth(), "damage to " + target.getType().getDescription().getString());
    }

    private static void equal(GameTestHelper helper, double expected, double actual, String what) {
        helper.assertTrue(Math.abs(expected - actual) < 0.01, what + ": expected " + expected + ", was " + actual);
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        Tests.remove(player);
        helper.succeed();
    }

    private StrandTests() {}
}
