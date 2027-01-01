package dev.scultech.gametest;

import static dev.scultech.gametest.ScultechAbilityTests.*;

import dev.scultech.ModConfig;
import dev.scultech.ability.Abilities;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.AbilityServer;
import dev.scultech.ability.Fusion;
import dev.scultech.ability.Sculk;
import dev.scultech.form.Forms;
import dev.scultech.form.Growth;
import dev.scultech.form.Implanting;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Upgrade;
import dev.scultech.gametest.SiltTests.Ward;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** What the sculk half of a SculTech suit learns, and what both halves can do together with a module. */
final class ScultechUpgradeTests {
    static void add(Tests tests) {
        tests.test("scultech_growth", 5, ScultechUpgradeTests::learning);
        tests.test("scultech_growth_stays", 5, ScultechUpgradeTests::stays);
        tests.apart("scultech_growth_tendril", 110, 40, ScultechUpgradeTests::tendril);
        tests.apart("scultech_growth_blast", 60, 40, ScultechUpgradeTests::blast);
        tests.apart("scultech_growth_infest", 120, 40, ScultechUpgradeTests::infest);
        tests.apart("scultech_growth_beam", 80, 40, ScultechUpgradeTests::beam);
        tests.apart("scultech_growth_undertow", 120, 40, ScultechUpgradeTests::undertow);
    }

    private static Growth growth(Ward w) {
        return ModAttachments.growth(w.player);
    }

    private static void teach(Ward w, int reserve, List<SuitModule> modules, Upgrade... learned) {
        ItemStack suit = Implanting.current(w.player);
        suit.set(ModComponents.SUIT, Gantry.data(suit).withModules(modules));
        suit.set(ModComponents.GROWTH, new Growth(List.of(learned), reserve, Optional.empty()));
        Implanting.change(w.player, suit);
    }

    private static Mob strong(GameTestHelper helper, int x, int z) {
        Mob husk = still(helper, EntityTypes.HUSK, x, z);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(70);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
        husk.setHealth(70F);
        return husk;
    }

    private static void learning(GameTestHelper helper) {
        Ward w = worn(helper);
        w.check(!Forms.grow(w.player, Upgrade.DEEP_WELL) && !Forms.grow(w.player, Upgrade.THICK_HIDE), "with an empty reserve, or what is for symbiotes");
        LivingEntity husk = still(helper, EntityTypes.HUSK, 4, 3);
        husk.hurtServer(helper.getLevel(), w.player.damageSources().playerAttack(w.player), 1000F);
        w.equal(growth(w).reserve(), 100, "reserve after a husk");
        teach(w, 3_700, List.of());
        w.check(!Forms.grow(w.player, Upgrade.BARBS), "without what it needs");
        near(w, Sculk.most(w.player), 100, 0.01, "charge before");
        w.check(Forms.grow(w.player, Upgrade.DEEP_WELL) && Upgrade.DEEP_WELL.in(w.player), "first tier");
        near(w, Sculk.most(w.player), 150, 0.01, "charge with a Deep Well");
        w.equal(growth(w).reserve(), 3_500, "paid");

        int energy = vitals(w).energy();
        w.check(!Forms.grow(w.player, Upgrade.CLOSED_LOOP), "without the module");
        teach(w, 3_500, List.of(SuitModule.RESERVE_CELL), Upgrade.DEEP_WELL);
        ModAttachments.setVitals(w.player, vitals(w).withEnergy(999_999));
        w.check(!Forms.grow(w.player, Upgrade.CLOSED_LOOP), "without the power");
        ModAttachments.setVitals(w.player, vitals(w).withEnergy(energy));
        w.check(Forms.grow(w.player, Upgrade.CLOSED_LOOP), "with both");
        w.equal(energy - vitals(w).energy(), 1_000_000, "FE");
        w.equal(growth(w).reserve(), 500, "ichor");

        fill(w, 10F);
        energy = vitals(w).energy();
        w.pass(20);
        int less = energy - vitals(w).energy();
        fill(w, 150F);
        energy = vitals(w).energy();
        w.pass(20);
        w.equal(vitals(w).energy() - energy + less, 2_000, "FE in a second of full charge");
        teach(w, 0, List.of(), Upgrade.DEEP_WELL, Upgrade.CLOSED_LOOP);
        w.check(!Upgrade.CLOSED_LOOP.in(w.player) && growth(w).has(Upgrade.CLOSED_LOOP), "sleeps without its module, but is not forgotten");

        teach(w, 10_000, List.of(), Upgrade.DEEP_WELL, Upgrade.BARBS, Upgrade.CLEAR_TONE, Upgrade.WIDE_INFEST, Upgrade.ECHO_CHAIN);
        w.check(Forms.grow(w.player, Upgrade.HIVE) && Forms.grow(w.player, Upgrade.UNDERTOW) && Upgrade.UNDERTOW.in(w.player) && !Upgrade.HIVE.in(w.player), "one of the last two at a time");
        w.check(Forms.grow(w.player, Upgrade.HIVE) && Upgrade.HIVE.in(w.player) && growth(w).reserve() == 0, "back for free");
        w.player.setGameMode(GameType.SPECTATOR);
        w.check(!Forms.grow(w.player, Upgrade.UNDERTOW), "spectators only watch");
        w.player.setGameMode(GameType.SURVIVAL);
        done(w);
    }

    /** It belongs to the suit: in the item, while it sleeps, and after death. */
    private static void stays(GameTestHelper helper) {
        Ward w = worn(helper);
        teach(w, 777, List.of(SuitModule.FOCUS_LENS), Upgrade.DEEP_WELL, Upgrade.CLEAR_TONE);
        Growth before = growth(w);
        Forms.toggle(w.player);
        w.pass(SceneType.SCULTECH_RETRACT.length + 2);
        w.check(w.form().asleep() && before.equals(growth(w)) && before.equals(Implanting.current(w.player).get(ModComponents.GROWTH)), "asleep, and in the item");
        ItemStack copy = ItemStack.CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),
                ItemStack.CODEC.encodeStart(helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), Implanting.current(w.player)).getOrThrow()).getOrThrow();
        w.check(before.equals(copy.get(ModComponents.GROWTH)), "saved with the item");
        w.player.hurtServer(helper.getLevel(), w.player.damageSources().genericKill(), Float.MAX_VALUE);
        SiltTests.respawn(w);
        w.check(before.equals(growth(w)) && Upgrade.CLEAR_TONE.in(w.player), "after death: " + growth(w));
        done(w);
    }

    /** Barbs when it gets there, then Live Wire for the three seconds that it holds. */
    private static void tendril(GameTestHelper helper) {
        Ward w = worn(helper);
        teach(w, 0, List.of(SuitModule.SHOCK_PLATING), Upgrade.DEEP_WELL, Upgrade.BARBS, Upgrade.LIVE_WIRE);
        Mob husk = strong(helper, 7, 6);
        AbilityServer.use(w.player, new Use(Wish.TENDRIL, 0F, 0F, husk.getId()));
        ticking(w, 100);
        helper.runAfterDelay(4, () -> near(w, lost(husk), 8, 0.01, "barbs"));
        helper.runAfterDelay(95, () -> {
            near(w, lost(husk), 20, 0.01, "and twelve more while it is held");
            husk.discard();
            done(w);
        });
    }

    private static void blast(GameTestHelper helper) {
        Ward w = worn(helper);
        teach(w, 0, List.of(), Upgrade.DEEP_WELL, Upgrade.CLEAR_TONE, Upgrade.ECHO_CHAIN);
        near(w, Abilities.blastRange(w.player), 44, 0.01, "range");
        Mob first = strong(helper, 7, 6);
        List<Mob> others = IntStream.of(4, 2, 0).mapToObj(x -> strong(helper, x, 7)).toList();
        use(w, Wish.CHARGE_BLAST, 0);
        helper.runAfterDelay(13, () -> {
            use(w, Wish.BLAST, 0);
            near(w, lost(first), 22, 0.01, "damage");
            w.check(others.stream().map(ScultechAbilityTests::lost).toList().equals(List.of(11F, 11F, 0F)), "two more: " + others.stream().map(ScultechAbilityTests::lost).toList());
            first.discard();
            others.forEach(Mob::discard);
            done(w);
        });
    }

    /** Five at once, for longer, and each of them bursts when it falls. */
    private static void infest(GameTestHelper helper) {
        Ward w = worn(helper);
        teach(w, 0, List.of(), Upgrade.DEEP_WELL, Upgrade.BARBS, Upgrade.WIDE_INFEST, Upgrade.HIVE);
        fill(w, 150F);
        List<Mob> husks = IntStream.range(0, 6).<Mob>mapToObj(i -> helper.spawn(EntityTypes.HUSK, new BlockPos(5 + i % 3, 0, 7))).toList();
        use(w, Wish.CHARGE_BLAST, 0);
        ticking(w, 90);
        helper.runAfterDelay(13, () -> {
            for (Mob husk : husks) {
                husk.setHealth(5F);
                Vec3 at = helper.absoluteVec(new Vec3(7.5, 0, 5.5));
                husk.snapTo(at.x, at.y, at.z, 0F, 0F);
            }
            use(w, Wish.BLAST, 0);
        });
        helper.runAfterDelay(40, () -> {
            List<Mob> risen = risen(w);
            w.equal(risen.size(), 5, "risen");
            risen.stream().skip(1).forEach(Mob::discard);
            Mob enemy = strong(helper, 3, 3), ally = risen.getFirst();
            ally.snapTo(enemy.position().add(1, 0, 0));
            float health = w.player.getHealth();
            ally.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000F);
            near(w, lost(enemy), 10, 0.01, "the burst");
            near(w, w.player.getHealth(), health, 0.01, "not for its master");
            enemy.discard();
            done(w);
        });
    }

    private static void beam(GameTestHelper helper) {
        Ward w = worn(helper);
        teach(w, 0, List.of(SuitModule.FOCUS_LENS), Upgrade.DEEP_WELL, Upgrade.CLEAR_TONE, Upgrade.LIVING_BEAM);
        Mob husk = still(helper, EntityTypes.HUSK, 7, 6);
        use(w, Wish.CUT, 1);
        ticking(w, 70);
        helper.runAfterDelay(25, () -> {
            use(w, Wish.CUT, 0);
            w.check(!husk.isAlive(), "killed by the beam: " + husk.getHealth());
        });
        helper.runAfterDelay(50, () -> {
            w.equal(risen(w).size(), 1, "rises");
            risen(w).forEach(Mob::discard);
            done(w);
        });
    }

    private static void undertow(GameTestHelper helper) {
        Ward w = worn(helper);
        teach(w, 0, List.of(), Upgrade.DEEP_WELL, Upgrade.CLEAR_TONE, Upgrade.ECHO_CHAIN, Upgrade.UNDERTOW);
        near(w, Fusion.confluenceRange(w.player), 24, 0.01, "range");
        List<Mob> husks = List.of(still(helper, EntityTypes.HUSK, 7, 6), still(helper, EntityTypes.HUSK, 4, 6));
        use(w, Wish.CHARGE_FUSION, 0);
        ticking(w, 100);
        helper.runAfterDelay(30, () -> use(w, Wish.CONFLUENCE, 0));
        helper.runAfterDelay(76, () -> w.player.setHealth(4F));
        float[] last = new float[1];
        for (int i = 77; i < 90; i++) helper.runAfterDelay(i, () -> last[0] = Math.max(last[0], w.player.getHealth()));
        helper.runAfterDelay(90, () -> {
            w.check(husks.stream().noneMatch(LivingEntity::isAlive), "both hit");
            w.check(last[0] >= 4 + 2 * ModConfig.SYNCED.undertowHeal.get() && last[0] <= 10, "two health for each of two: " + last[0]);
            done(w);
        });
    }

    private ScultechUpgradeTests() {}
}
