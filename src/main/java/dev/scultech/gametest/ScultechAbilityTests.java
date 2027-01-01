package dev.scultech.gametest;

import static dev.scultech.ability.Abilities.*;

import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.AbilityServer;
import dev.scultech.ability.Brood;
import dev.scultech.ability.NanoCombat;
import dev.scultech.ability.Sculk;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitData;
import dev.scultech.form.Implanting;
import dev.scultech.form.SceneType;
import dev.scultech.form.Vitals;
import dev.scultech.gametest.SiltTests.Ward;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.silt.Silt;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What each half of the SculTech suit does, what both do together, and what each of them lives on. The player looks south, towards higher z. */
final class ScultechAbilityTests {
    private static final int FE = 8_000_000;

    static void add(Tests tests) {
        tests.test("scultech_charge", 5, ScultechAbilityTests::charge);
        tests.apart("scultech_tendril", 80, 40, helper -> tendril(helper, true));
        tests.apart("scultech_tendril_in_the_air", 80, 40, helper -> tendril(helper, false));
        tests.apart("scultech_blast", 60, 40, ScultechAbilityTests::blast);
        tests.apart("scultech_infest", 120, 40, ScultechAbilityTests::infest);
        tests.apart("scultech_crossfire", 120, 40, ScultechAbilityTests::crossfire);
        tests.apart("scultech_confluence", 140, 40, ScultechAbilityTests::confluence);
        tests.apart("scultech_confluence_power_cut", 80, 40, ScultechAbilityTests::cut);
        tests.test("scultech_nanoforge", 5, ScultechAbilityTests::nanoforge);
    }

    private static Ward worn(GameTestHelper helper) {
        Ward w = new Ward(helper);
        ItemStack suit = new ItemStack(Silt.SCULTECH.get());
        suit.set(ModComponents.SUIT, SuitData.core(FormType.SCULTECH).withEnergy(FE));
        w.player.setItemInHand(InteractionHand.MAIN_HAND, suit);
        w.check(Implanting.settle(w.player, suit), "moves in");
        // Beside the fabricator of the ward.
        Vec3 at = helper.absoluteVec(new Vec3(7.5, 0, 0.5));
        w.player.snapTo(at.x, at.y, at.z, 0F, 0F);
        w.player.setOnGround(true);
        Forms.toggle(w.player);
        w.pass(SceneType.SCULTECH_DEPLOY.length + 2);
        w.check(Forms.ready(w.player), "deployed: " + w.form());
        fill(w, 100F);
        return w;
    }

    private static void fill(Ward w, float charge) {
        ModAttachments.setVitals(w.player, vitals(w).withCharge(charge));
    }

    private static Vitals vitals(Ward w) {
        return ModAttachments.vitals(w.player);
    }

    private static void use(Ward w, Wish wish, int number) {
        AbilityServer.use(w.player, new Use(wish, 0F, 0F, number));
    }

    private static void near(Ward w, double is, double expected, double by, String what) {
        w.check(Math.abs(is - expected) <= by, what + ": expected " + expected + " but was " + is);
    }

    private static void ticking(Ward w, int ticks) {
        for (int i = 1; i <= ticks; i++) w.helper.runAfterDelay(i, () -> {
            if (!w.player.isRemoved()) w.player.doTick();
        });
    }

    private static void done(Ward w) {
        w.clean();
        ModAttachments.setForm(w.player, FormState.NONE);
        Tests.remove(w.player);
        w.helper.succeed();
    }

    private static Mob still(GameTestHelper helper, EntityType<? extends Mob> type, int x, int z) {
        return helper.spawnWithNoFreeWill(type, new BlockPos(x, 0, z));
    }

    private static float lost(LivingEntity target) {
        return target.getMaxHealth() - target.getHealth();
    }

    private static List<Mob> risen(Ward w) {
        return w.helper.getLevel().getEntitiesOfClass(Mob.class, w.player.getBoundingBox().inflate(20), mob -> mob.isAlive() && Sculk.risen(mob));
    }

    private static void charge(GameTestHelper helper) {
        Ward w = worn(helper);
        fill(w, 0F);
        int energy = vitals(w).energy();
        w.pass(100);
        near(w, vitals(w).charge(), 10, 1.01, "two per second");
        w.check(!usable(w.player, BLAST, blastCost(w.player)), "too little for a blast");
        LivingEntity husk = still(helper, EntityTypes.HUSK, 4, 3);
        float before = vitals(w).charge();
        husk.hurtServer(helper.getLevel(), w.player.damageSources().playerAttack(w.player), 1000F);
        near(w, vitals(w).charge() - before, 20, 0.01, "for a kill");
        LivingEntity cow = still(helper, EntityTypes.COW, 4, 3);
        cow.hurtServer(helper.getLevel(), w.player.damageSources().playerAttack(w.player), 1000F);
        near(w, vitals(w).charge() - before, 20, 0.01, "not for a cow");
        fill(w, 99.5F);
        w.pass(30);
        near(w, vitals(w).charge(), 100, 0.001, "never more");
        ModAttachments.setVitals(w.player, vitals(w).withEnergy(0));
        w.check(Sculk.ready(w.player) && !Forms.ready(w.player) && usable(w.player, TENDRIL, tendrilCost(w.player)) && !usable(w.player, CUTTER, 1), "without FE only the sculk goes on");
        w.check(energy > 0, "had FE");
        w.player.hurtServer(helper.getLevel(), w.player.damageSources().genericKill(), Float.MAX_VALUE);
        SiltTests.respawn(w);
        near(w, vitals(w).charge(), 0, 0.01, "after death");
        done(w);
    }

    /** Small things come to the player and cannot go on, big ones do not move. Costs charge, no FE, and works without any. */
    private static void tendril(GameTestHelper helper, boolean ground) {
        Ward w = worn(helper);
        if (!ground) {
            w.player.getAbilities().flying = true;
            w.player.setOnGround(false);
            w.player.setPos(w.player.position().add(0, 1, 0));
        } else ModAttachments.setVitals(w.player, vitals(w).withEnergy(0));
        Mob husk = helper.spawn(EntityTypes.HUSK, new BlockPos(7, 0, 7));
        int energy = vitals(w).energy();
        AbilityServer.use(w.player, new Use(Wish.TENDRIL, 0F, ground ? 0F : 5F, husk.getId()));
        near(w, vitals(w).charge(), 90, 0.01, "charge");
        w.equal(vitals(w).energy(), energy, "FE");
        ticking(w, 50);
        float[] far = new float[1];
        helper.runAfterDelay(26, () -> {
            far[0] = husk.distanceTo(w.player);
            w.check(far[0] < 3F, "comes: " + far[0]);
        });
        helper.runAfterDelay(34, () -> {
            w.check(Math.abs(husk.distanceTo(w.player) - far[0]) < 1.2F, "held there: " + far[0] + ", " + husk.distanceTo(w.player));
            husk.discard();
            done(w);
        });
    }

    private static void blast(GameTestHelper helper) {
        Ward w = worn(helper);
        LivingEntity golem = still(helper, EntityTypes.IRON_GOLEM, 7, 6);
        ModAttachments.setVitals(w.player, vitals(w).withEnergy(0));
        use(w, Wish.CHARGE_BLAST, 0);
        helper.runAfterDelay(13, () -> {
            use(w, Wish.BLAST, 0);
            near(w, lost(golem), 16, 0.01, "damage");
            near(w, vitals(w).charge(), 70, 0.01, "charge");
            w.equal((int) remaining(w.player, BLAST), 60, "cooldown");
            golem.discard();
            done(w);
        });
    }

    /** What the sculk touched rises when it dies, three at once at most; it drops nothing and is never saved. */
    private static void infest(GameTestHelper helper) {
        Ward w = worn(helper);
        List<Mob> husks = IntStream.range(0, 4).<Mob>mapToObj(i -> helper.spawn(EntityTypes.HUSK, new BlockPos(5 + i % 3, 0, 7))).toList();
        LivingEntity other = still(helper, EntityTypes.HUSK, 2, 1);
        husks.forEach(husk -> husk.setHealth(5F));
        use(w, Wish.CHARGE_BLAST, 0);
        ticking(w, 60);
        helper.runAfterDelay(13, () -> {
            for (Mob husk : husks) { // all of them into the line
                Vec3 at = helper.absoluteVec(new Vec3(7.5, 0, 5.5));
                husk.snapTo(at.x, at.y, at.z, 0F, 0F);
            }
            use(w, Wish.BLAST, 0);
            w.check(husks.stream().noneMatch(LivingEntity::isAlive), "killed by the blast");
            other.hurtServer(helper.getLevel(), w.player.damageSources().playerAttack(w.player), 1000F);
        });
        helper.runAfterDelay(40, () -> {
            List<Mob> risen = risen(w);
            w.equal(risen.size(), 3, "risen");
            w.check(risen.stream().noneMatch(Mob::shouldBeSaved), "never saved");
            w.check(risen.stream().allMatch(mob -> mob.getHealth() == mob.getMaxHealth()), "whole again");
            float health = w.player.getHealth();
            w.player.hurtServer(helper.getLevel(), w.player.damageSources().mobAttack(risen.getFirst()), 5F);
            near(w, w.player.getHealth(), health, 0.01, "they do not hurt their master");
            w.dropped().forEach(net.minecraft.world.entity.Entity::discard);
            risen.forEach(mob -> mob.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000F));
            w.check(w.dropped().isEmpty(), "dropped something: " + w.dropped());
        });
        helper.runAfterDelay(58, () -> {
            w.equal(risen(w).size(), 0, "nobody rises twice");
            done(w);
        });
    }

    private static void crossfire(GameTestHelper helper) {
        Ward w = worn(helper);
        use(w, Wish.CHARGE_FUSION, 0);
        use(w, Wish.CROSSFIRE, 0);
        near(w, vitals(w).charge(), 100, 0.01, "free without a target");
        List<Mob> husks = IntStream.range(0, 6).<Mob>mapToObj(i -> still(helper, EntityTypes.HUSK, 1 + i, 7)).toList();
        husks.forEach(husk -> {
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            husk.setHealth(200F);
        });
        int energy = vitals(w).energy();
        use(w, Wish.CHARGE_FUSION, 0);
        use(w, Wish.CROSSFIRE, 0);
        near(w, vitals(w).charge(), 60, 0.01, "charge");
        w.equal(energy - vitals(w).energy(), 60_000, "FE");
        w.equal((int) remaining(w.player, CROSSFIRE), 400, "cooldown");
        ticking(w, 75);
        helper.runAfterDelay(72, () -> {
            List<Mob> hit = husks.stream().filter(husk -> lost(husk) > 0F).toList();
            w.equal(hit.size(), 5, "hit");
            hit.forEach(husk -> w.check(lost(husk) >= 60F && lost(husk) <= 75F, "damage in three seconds: " + lost(husk))); // less their armour
            husks.forEach(Mob::discard);
            done(w);
        });
    }

    private static void confluence(GameTestHelper helper) {
        Ward w = worn(helper);
        Mob husk = helper.spawn(EntityTypes.HUSK, new BlockPos(7, 0, 7));
        LivingEntity golem = still(helper, EntityTypes.COW, 5, 2);
        use(w, Wish.CHARGE_FUSION, 0);
        use(w, Wish.CONFLUENCE, 0);
        near(w, vitals(w).charge(), 100, 0.01, "has to be held");
        use(w, Wish.CHARGE_FUSION, 0);
        ticking(w, 125);
        int[] energy = new int[1];
        helper.runAfterDelay(30, () -> {
            energy[0] = vitals(w).energy();
            use(w, Wish.CONFLUENCE, 0);
            near(w, vitals(w).charge(), 0, 0.01, "all the charge");
            w.equal(energy[0] - vitals(w).energy(), 500_000, "FE");
            w.check(dev.scultech.ability.SuitAbility.rooted(w.player), "stays where they are");
        });
        helper.runAfterDelay(74, () -> w.check(husk.isAlive() && husk.distanceTo(w.player) < 4F, "drawn in: " + husk.distanceTo(w.player)));
        helper.runAfterDelay(85, () -> {
            w.check(!husk.isAlive(), "60 damage");
            near(w, lost(golem), 0, 0.01, "a cow is no enemy");
            w.check(!dev.scultech.ability.SuitAbility.rooted(w.player), "free again");
            w.equal((int) remaining(w.player, CONFLUENCE) / 200, 17, "cooldown");
        });
        helper.runAfterDelay(112, () -> {
            w.equal(risen(w).size(), 1, "rises for nothing");
            risen(w).forEach(Mob::discard);
            golem.discard();
            done(w);
        });
    }

    /** No FE, no fusion: it ends at once and hurts nobody. */
    private static void cut(GameTestHelper helper) {
        Ward w = worn(helper);
        Mob husk = still(helper, EntityTypes.HUSK, 7, 6);
        use(w, Wish.CHARGE_FUSION, 0);
        ticking(w, 75);
        helper.runAfterDelay(30, () -> use(w, Wish.CONFLUENCE, 0));
        helper.runAfterDelay(40, () -> ModAttachments.setVitals(w.player, vitals(w).withEnergy(0)));
        helper.runAfterDelay(45, () -> w.check(!dev.scultech.ability.SuitAbility.rooted(w.player), "ended"));
        helper.runAfterDelay(72, () -> {
            w.check(husk.isAlive() && lost(husk) == 0F, "nobody is hurt");
            w.check(Sculk.ready(w.player) && w.form().wears(FormType.SCULTECH), "still on");
            husk.discard();
            done(w);
        });
    }

    private static void nanoforge(GameTestHelper helper) {
        Ward w = worn(helper);
        near(w, w.player.getAttributeValue(Attributes.ATTACK_DAMAGE), 22, 0.01, "blade of 12 and the 10 of the suit");
        w.check(NanoCombat.mayShield(w.player), "shield without a module");
        done(w);
    }

    private ScultechAbilityTests() {}
}
