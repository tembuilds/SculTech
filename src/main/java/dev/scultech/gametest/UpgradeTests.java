package dev.scultech.gametest;

import static dev.scultech.ability.Abilities.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.AbilityServer;
import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.cradle.CradleMenu;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.Growth;
import dev.scultech.form.Host;
import dev.scultech.form.Strain;
import dev.scultech.form.SymbioteData;
import dev.scultech.form.Upgrade;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** What symbiotes learn: what it costs, what it does, and that it is never lost. */
final class UpgradeTests {
    static void add(Tests tests) {
        tests.test("upgrade_tree_is_sound", 5, UpgradeTests::tree);
        tests.test("upgrade_learning", 10, UpgradeTests::learning);
        tests.test("upgrade_old_symbiotes", 5, UpgradeTests::oldOnes);
        tests.test("upgrade_reserve_from_kills", 10, UpgradeTests::kills);
        tests.test("upgrade_cradle_feeds", 10, UpgradeTests::feeds);
        tests.test("upgrade_stays_with_symbiote", 20, UpgradeTests::stays);
        tests.test("upgrade_body", 60, UpgradeTests::body);
        tests.test("upgrade_second_heart", 10, UpgradeTests::secondHeart);
        tests.test("upgrade_tendril_and_echo", 60, UpgradeTests::tendril);
        tests.test("upgrade_lash", 20, UpgradeTests::lash);
        tests.test("upgrade_feast", 10, UpgradeTests::feast);
        tests.test("upgrade_frenzy", 200, UpgradeTests::frenzy);
        tests.test("upgrade_devour", 10, UpgradeTests::devour);
        tests.test("upgrade_pounce", 10, UpgradeTests::pounce);
        tests.test("upgrade_sky_dive", 10, UpgradeTests::skyDive);
        tests.test("upgrade_shade", 20, UpgradeTests::shade);
        tests.test("upgrade_glide", 10, UpgradeTests::glide);
    }

    private static ServerPlayer wearing(GameTestHelper helper, FormType form, BlockPos feet, Upgrade... learned) {
        ServerPlayer player = Tests.player(helper, feet);
        helper.assertTrue(Forms.wear(player, form), "could not wear " + form);
        ModAttachments.setVitals(player, Vitals.EMPTY.withIchor(form.capacity));
        teach(player, learned);
        return player;
    }

    private static void teach(ServerPlayer player, Upgrade... learned) {
        grow(player, new Growth(List.of(learned), 0, Optional.empty()));
    }

    private static void grow(ServerPlayer player, Growth growth) {
        var form = ModAttachments.form(player);
        ModAttachments.setForm(player, form.withHost(Host.SYMBIOTE, Optional.of(form.genome().orElseThrow().withGrowth(growth))));
    }

    private static Growth growth(ServerPlayer player) {
        return ModAttachments.form(player).genome().orElseThrow().growth();
    }

    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, int x, int z, float yaw) {
        T mob = helper.spawnWithNoFreeWill(type, new BlockPos(x, 0, z));
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        return mob;
    }

    private static float hurt(Mob mob) {
        return mob.getMaxHealth() - mob.getHealth();
    }

    private static void equal(GameTestHelper helper, double expected, double actual, String what) {
        helper.assertTrue(Math.abs(expected - actual) < 0.01, what + ": expected " + expected + ", was " + actual);
    }

    private static void done(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) Tests.remove(player);
        helper.succeed();
    }

    private static DamageSources sources(GameTestHelper helper) {
        return helper.getLevel().damageSources();
    }

    private static void tree(GameTestHelper helper) {
        for (Upgrade upgrade : Upgrade.values()) {
            if (upgrade.needs == null) helper.assertTrue(upgrade.tier == 1, upgrade + " starts above the first tier");
            else helper.assertTrue(upgrade.needs.tier < upgrade.tier && upgrade.needs.ordinal() < upgrade.ordinal() && (upgrade.needs.strain == null || upgrade.needs.strain == upgrade.strain), upgrade + " needs " + upgrade.needs);
        }
        for (Strain strain : Strain.values()) equal(helper, 2, Upgrade.of(strain).stream().filter(Upgrade::last).count(), "last upgrades of " + strain);
        equal(helper, 2, java.util.Arrays.stream(Upgrade.values()).filter(upgrade -> upgrade.fused && upgrade.last()).count(), "last upgrades of the suit");
        int before = 0;
        for (var price : dev.scultech.ModConfig.SYNCED.prices) {
            helper.assertTrue(price.get() > before, "dearer from tier to tier");
            before = price.get();
        }
        helper.succeed();
    }

    private static void learning(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 4));
        helper.assertTrue(!Forms.grow(player, Upgrade.THICK_HIDE), "with an empty reserve");
        Forms.nourish(player, 899);
        helper.assertTrue(!Forms.grow(player, Upgrade.CHITIN), "without what it needs");
        helper.assertTrue(!Forms.grow(player, Upgrade.LONG_POUNCE), "of the other strain");
        helper.assertTrue(Forms.grow(player, Upgrade.THICK_HIDE) && growth(player).has(Upgrade.THICK_HIDE), "first tier");
        equal(helper, 699, growth(player).reserve(), "reserve");
        helper.assertTrue(!Forms.grow(player, Upgrade.THICK_HIDE), "twice");
        helper.assertTrue(Forms.grow(player, Upgrade.CHITIN), "second tier");
        helper.assertTrue(!Forms.grow(player, Upgrade.LONG_WHIP), "199 is too little");
        equal(helper, 199, growth(player).reserve(), "reserve after a refusal");

        grow(player, new Growth(List.of(Upgrade.LONG_WHIP, Upgrade.SHARP_CLAWS, Upgrade.HEAVY_LASH, Upgrade.BIG_FEAST, Upgrade.HOOKS), 10_000, Optional.empty()));
        helper.assertTrue(Forms.grow(player, Upgrade.FRENZY) && growth(player).has(Upgrade.FRENZY), "first of the last");
        helper.assertTrue(Forms.grow(player, Upgrade.DEVOUR) && growth(player).has(Upgrade.DEVOUR) && !growth(player).has(Upgrade.FRENZY), "only the second works now");
        equal(helper, 0, growth(player).reserve(), "both paid");
        helper.assertTrue(Forms.grow(player, Upgrade.FRENZY) && growth(player).has(Upgrade.FRENZY) && !growth(player).has(Upgrade.DEVOUR), "back again, for free");
        helper.assertTrue(growth(player).learned().size() == 7, "nothing forgotten: " + growth(player));

        teach(player);
        player.setGameMode(GameType.CREATIVE);
        helper.assertTrue(Forms.grow(player, Upgrade.THICK_HIDE) && !Forms.grow(player, Upgrade.ASH_SKIN), "free in creative, but in order");
        player.setGameMode(GameType.SPECTATOR);
        helper.assertTrue(!Forms.grow(player, Upgrade.CHITIN), "spectators only watch");
        player.setGameMode(GameType.SURVIVAL);
        Forms.clear(player);
        helper.assertTrue(!Forms.grow(player, Upgrade.THICK_HIDE) && !Forms.nourish(player, 5), "nobody there");
        done(helper, player);
    }

    private static void oldOnes(GameTestHelper helper) {
        Genome old = parse("{\"strain\": \"stalker\", \"stage\": 1, \"colour\": 255}");
        helper.assertTrue(old.equals(new Genome(Strain.STALKER, 1, 255)) && old.growth().equals(Growth.NONE), "one from before: " + old);
        Growth strange = parse("{\"strain\": \"stalker\", \"growth\": {\"learned\": [\"gone\", \"long_pounce\", \"long_pounce\"], \"reserve\": -5, \"active\": \"nonsense\"}}").growth();
        helper.assertTrue(strange.equals(new Growth(List.of(Upgrade.LONG_POUNCE), 0, Optional.empty())), "what is known stays: " + strange);
        Genome rich = new Genome(Strain.STALKER, 1, 7, new Growth(List.of(Upgrade.SHADE, Upgrade.SKY_DIVE), 1_234, Optional.of(Upgrade.SKY_DIVE)));
        helper.assertTrue(parse(Genome.CODEC.encodeStart(JsonOps.INSTANCE, rich).getOrThrow().toString()).equals(rich), "saved and loaded");
        helper.assertTrue(rich.growth().withReserve(Long.MAX_VALUE).reserve() == Integer.MAX_VALUE, "no overflow");
        helper.succeed();
    }

    private static Genome parse(String json) {
        return Genome.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static void kills(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 4));
        Mob husk = mob(helper, EntityTypes.HUSK, 4, 6, 0);
        husk.hurtServer(helper.getLevel(), sources(helper).playerAttack(player), 1_000F);
        equal(helper, 100, growth(player).reserve(), "a husk is worth five points");
        Forms.wear(player, null);
        Forms.host(player, FormType.REAVER, 0);
        helper.assertTrue(ModAttachments.form(player).worn().isEmpty() && growth(player).reserve() == 100, "retracted, the reserve stays");
        mob(helper, EntityTypes.HUSK, 4, 6, 0).hurtServer(helper.getLevel(), sources(helper).playerAttack(player), 1_000F);
        equal(helper, 100, growth(player).reserve(), "only while it is worn");
        done(helper, player);
    }

    private static CradleBlockEntity cradle(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 0, 4);
        helper.setBlock(at, Cradle.INCUBATION_CRADLE.get());
        return helper.getBlockEntity(at, CradleBlockEntity.class);
    }

    private static void feeds(GameTestHelper helper) {
        CradleBlockEntity cradle = cradle(helper);
        cradle.fill(1_300);
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        player.openMenu(cradle);
        CradleMenu menu = (CradleMenu) player.containerMenu;
        helper.assertTrue(!menu.clickMenuButton(player, CradleMenu.FEED) && cradle.ichor() == 1_300, "nobody to feed");
        Forms.host(player, FormType.STALKER, 0);
        helper.assertTrue(menu.clickMenuButton(player, CradleMenu.FEED) && cradle.ichor() == 300 && growth(player).reserve() == 1_000, "a thousand at once");
        helper.assertTrue(menu.clickMenuButton(player, CradleMenu.FEED) && cradle.ichor() == 0 && growth(player).reserve() == 1_300, "the rest");
        helper.assertTrue(!menu.clickMenuButton(player, CradleMenu.FEED), "empty");
        done(helper, player);
    }

    private static void stays(GameTestHelper helper) {
        CradleBlockEntity cradle = cradle(helper);
        Growth grown = new Growth(List.of(Upgrade.THICK_HIDE, Upgrade.LONG_POUNCE), 777, Optional.empty());
        ItemStack item = new ItemStack(Cradle.SYMBIOTE.get());
        item.set(ModComponents.SYMBIOTE, new SymbioteData(new Genome(Strain.STALKER, 1, 5, grown), 0));
        cradle.insert(item);
        cradle.dye(0x123456);
        helper.assertTrue(cradle.symbiote().genome().equals(new Genome(Strain.STALKER, 1, 0x123456, grown)), "a new colour only: " + cradle.symbiote());
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        helper.assertTrue(Forms.bond(player, cradle.symbiote().genome(), 100, helper.absolutePos(new BlockPos(4, 0, 4))) && growth(player).equals(grown), "bonded");
        Forms.interrupt(player);
        Forms.wear(player, FormType.STALKER);
        helper.assertTrue(growth(player).equals(grown), "worn: " + growth(player));
        player.hurtServer(helper.getLevel(), sources(helper).genericKill(), 1_000F);
        helper.assertTrue(player.isDeadOrDying() && growth(player).equals(grown), "through death");
        done(helper, player);
    }

    private static void body(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 4));
        player.doTick();
        double armour = player.getAttributeValue(Attributes.ARMOR), damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float plain = fire(helper, player), hit = hit(helper, player);
        teach(player, Upgrade.THICK_HIDE, Upgrade.SHARP_CLAWS);
        player.doTick();
        equal(helper, armour + 2, player.getAttributeValue(Attributes.ARMOR), "armour");
        equal(helper, damage + 2, player.getAttributeValue(Attributes.ATTACK_DAMAGE), "melee damage");
        teach(player, Upgrade.CHITIN, Upgrade.ASH_SKIN);
        player.doTick();
        helper.assertTrue(fire(helper, player) < plain * 0.7, "fire: " + plain + ", then " + fire(helper, player));
        equal(helper, hit - 0.5, hit(helper, player), "damage with Chitin, of ten");

        int slow = healing(player);
        teach(player, Upgrade.QUICK_HEALING);
        int quick = healing(player);
        helper.assertTrue(slow > 0 && quick == 2 * slow, "healed " + slow + ", then " + quick);
        Forms.wear(player, FormType.REAVER);
        done(helper, player);
    }

    private static float fire(GameTestHelper helper, ServerPlayer player) {
        return lost(helper, player, true);
    }

    private static float hit(GameTestHelper helper, ServerPlayer player) {
        return lost(helper, player, false);
    }

    private static float lost(GameTestHelper helper, ServerPlayer player, boolean fire) {
        player.setHealth(20F);
        player.damageCooldownTime = 0;
        player.hurtServer(helper.getLevel(), fire ? sources(helper).inFire() : sources(helper).magic(), 10F);
        return 20F - player.getHealth();
    }

    /** Health back after ten seconds, the first three of which are only waited. */
    private static int healing(ServerPlayer player) {
        for (int i = 0; i < 80; i++) player.doTick();
        player.getFoodData().setFoodLevel(10); // or it heals by eating
        player.setHealth(1F);
        for (int i = 0; i < 160; i++) player.doTick();
        return Math.round(player.getHealth() - 1F);
    }

    private static void secondHeart(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.STALKER, new BlockPos(4, 0, 4), Upgrade.SECOND_HEART);
        player.hurtServer(helper.getLevel(), sources(helper).generic(), 1_000F);
        helper.assertTrue(player.isAlive() && ModAttachments.form(player).worn().isPresent(), "saved, and still worn");
        equal(helper, 4, player.getHealth(), "health");
        player.damageCooldownTime = 0;
        player.hurtServer(helper.getLevel(), sources(helper).generic(), 1_000F);
        helper.assertTrue(player.isDeadOrDying(), "only once");
        ServerPlayer other = wearing(helper, FormType.STALKER, new BlockPos(4, 0, 4), Upgrade.SECOND_HEART);
        other.hurtServer(helper.getLevel(), sources(helper).genericKill(), 1_000F);
        helper.assertTrue(other.isDeadOrDying(), "/kill kills");
        done(helper, player, other);
    }

    private static void tendril(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.STALKER, new BlockPos(4, 0, 0));
        equal(helper, 24, tendrilRange(player), "tendril");
        equal(helper, 40, yankHealth(player), "pulls up to");
        equal(helper, 24, echoRange(player), "echo");
        teach(player, Upgrade.LONG_TENDRIL, Upgrade.STRONG_GRIP, Upgrade.DEEP_ECHO);
        equal(helper, 32, tendrilRange(player), "long tendril");
        equal(helper, 48, echoRange(player), "deep echo");
        equal(helper, 200, echoTicks(player), "for");
        Mob bear = mob(helper, EntityTypes.RAVAGER, 4, 6, 180);
        bear.setNoAi(false);
        equal(helper, 80, yankHealth(player), "pulls up to, now");
        bear.discard();
        Mob heavy = helper.spawn(EntityTypes.ENDERMAN, new BlockPos(4, 0, 7));
        heavy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(80);
        double before = heavy.distanceTo(player);
        helper.assertTrue(AbilityServer.tendril(player, 0, 0, heavy.getId()), "refused");
        for (int i = 1; i <= 12; i++) helper.runAfterDelay(i, player::doTick);
        helper.runAfterDelay(13, () -> {
            helper.assertTrue(heavy.distanceTo(player) < before - 2 || heavy.isRemoved(), "80 health still comes: " + before + " to " + heavy.distanceTo(player));
            done(helper, player);
        });
    }

    private static void lash(GameTestHelper helper) {
        ServerPlayer plain = wearing(helper, FormType.REAVER, new BlockPos(1, 0, 1)), long_ = wearing(helper, FormType.REAVER, new BlockPos(6, 0, 1), Upgrade.LONG_WHIP, Upgrade.HEAVY_LASH, Upgrade.HOOKS);
        Mob far = mob(helper, EntityTypes.HUSK, 1, 7, 180), far2 = mob(helper, EntityTypes.HUSK, 6, 7, 180);
        far.setPos(far.position().add(0, 0, 0.1));
        far2.setPos(far2.position().add(0, 0, 0.1));
        double start = far2.position().z;
        AbilityServer.lash(plain, 0, 0);
        AbilityServer.lash(long_, 0, 0);
        for (int i = 1; i <= 5; i++) helper.runAfterDelay(i, () -> {
            plain.doTick();
            long_.doTick();
        });
        helper.runAfterDelay(6, () -> {
            equal(helper, 0, hurt(far), "out of reach");
            helper.assertTrue(hurt(far2) > 9, "in reach, and harder: " + hurt(far2));
            helper.assertTrue(far2.position().z < start - 0.3, "pulled closer: from " + start + " to " + far2.position().z);
            done(helper, plain, long_);
        });
    }

    private static void feast(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 4), Upgrade.BIG_FEAST);
        player.setHealth(10F);
        player.getFoodData().setFoodLevel(10);
        mob(helper, EntityTypes.HUSK, 4, 6, 0).hurtServer(helper.getLevel(), sources(helper).playerAttack(player), 1_000F);
        equal(helper, 14, player.getHealth(), "health");
        equal(helper, 12, player.getFoodData().getFoodLevel(), "food");
        done(helper, player);
    }

    private static void frenzy(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 4), Upgrade.FRENZY);
        player.doTick();
        double before = player.getAttributeValue(Attributes.ATTACK_SPEED), base = player.getAttribute(Attributes.ATTACK_SPEED).getBaseValue();
        for (int kills = 1; kills <= 7; kills++) {
            mob(helper, EntityTypes.HUSK, 4, 6, 0).hurtServer(helper.getLevel(), sources(helper).playerAttack(player), 1_000F);
            player.doTick();
            equal(helper, before + base * Math.min(0.5, 0.1 * kills), player.getAttributeValue(Attributes.ATTACK_SPEED), "attack speed after kill " + kills);
        }
        for (int i = 0; i < 165; i++) player.doTick();
        equal(helper, before, player.getAttributeValue(Attributes.ATTACK_SPEED), "attack speed after eight seconds");
        done(helper, player);
    }

    private static void devour(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.REAVER, new BlockPos(4, 0, 2), Upgrade.DEVOUR);
        player.setHealth(5F);
        Mob husk = mob(helper, EntityTypes.HUSK, 4, 4, 0);
        husk.setHealth(6F);
        helper.assertTrue(!AbilityServer.devour(player, 0, 0) && husk.isAlive(), "30 percent is not below");
        husk.setHealth(5.9F);
        helper.assertTrue(!AbilityServer.devour(player, 180, 0), "looks away");
        AbilityServer.use(player, new Use(Wish.SPECIAL, 0F, 0F, 0));
        helper.assertTrue(husk.isDeadOrDying(), "finished");
        equal(helper, 5 + 6 + 2, player.getHealth(), "health, with the usual feast");
        husk.discard();
        ModAttachments.setVitals(player, Vitals.EMPTY.withIchor(FormType.REAVER.capacity));
        Mob wither = mob(helper, EntityTypes.WITHER, 4, 4, 0);
        wither.setHealth(5F);
        helper.assertTrue(!AbilityServer.devour(player, 0, 0) && wither.isAlive(), "no bosses");
        wither.discard();
        ServerPlayer other = Tests.player(helper, new BlockPos(4, 0, 4));
        other.setHealth(1F);
        helper.assertTrue(!AbilityServer.devour(player, 0, 0) && other.isAlive(), "no players");
        done(helper, player, other);
    }

    private static void pounce(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.STALKER, new BlockPos(4, 0, 2), Upgrade.LONG_POUNCE, Upgrade.BACKSTAB, Upgrade.LIGHT_FEET);
        equal(helper, 7, pounceTicks(player), "ticks in the air, eleven blocks");
        Mob golem = mob(helper, EntityTypes.IRON_GOLEM, 4, 6, 0);
        AbilityServer.pounce(player, 0, 0);
        player.setPos(player.position().add(0, 0, 3));
        player.doTick();
        equal(helper, 27.5, hurt(golem), "from behind");
        helper.assertTrue(remaining(player, POUNCE) > 0, "no kill, no second pounce");
        golem.discard();
        Tests.remove(player); // or the next one pounces on them
        ServerPlayer chain = wearing(helper, FormType.STALKER, new BlockPos(4, 0, 2), Upgrade.CHAIN_POUNCE);
        mob(helper, EntityTypes.COW, 4, 6, 180);
        AbilityServer.pounce(chain, 0, 0);
        chain.setPos(chain.position().add(0, 0, 3));
        chain.doTick();
        equal(helper, 0, remaining(chain, POUNCE), "cooldown after a kill");
        helper.assertTrue(AbilityServer.pounce(chain, 0, 0), "again at once");
        done(helper, chain);
    }

    private static void skyDive(GameTestHelper helper) {
        for (int fallen : new int[] {0, 6, 40}) {
            ServerPlayer player = wearing(helper, FormType.STALKER, new BlockPos(4, 0, 2), Upgrade.SKY_DIVE);
            Mob golem = mob(helper, EntityTypes.IRON_GOLEM, 4, 6, 180);
            player.fallDistance = fallen;
            AbilityServer.pounce(player, 0, 0);
            player.setPos(player.position().add(0, 0, 3));
            player.doTick();
            equal(helper, 11 + Math.min(15, fallen), hurt(golem), "after falling " + fallen);
            equal(helper, 0, player.fallDistance, "the fall itself is forgotten");
            golem.discard();
            Tests.remove(player);
        }
        helper.succeed();
    }

    private static void shade(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.STALKER, new BlockPos(4, 0, 2), Upgrade.SHADE);
        Mob hunter = mob(helper, EntityTypes.HUSK, 7, 7, 0), golem = mob(helper, EntityTypes.IRON_GOLEM, 4, 6, 180);
        hunter.setTarget(player);
        helper.assertTrue(hunter.getTarget() == player, "hunted");
        AbilityServer.use(player, new Use(Wish.SPECIAL, 0F, 0F, 0));
        helper.assertTrue(player.hasEffect(MobEffects.INVISIBILITY) && hunter.getTarget() == null, "lost sight of");
        hunter.setTarget(player);
        helper.assertTrue(hunter.getTarget() == null, "and cannot find them");
        helper.assertTrue(!AbilityServer.shade(player), "cooldown");
        equal(helper, 400, remaining(player, SHADE), "cooldown");
        AbilityServer.pounce(player, 0, 0);
        player.setPos(player.position().add(0, 0, 3));
        player.doTick();
        equal(helper, 22, hurt(golem), "the first hit");
        helper.assertTrue(!player.hasEffect(MobEffects.INVISIBILITY), "seen again");
        hunter.setTarget(player);
        helper.assertTrue(hunter.getTarget() == player, "hunted again");
        golem.setHealth(golem.getMaxHealth());
        golem.damageCooldownTime = 0;
        golem.hurtServer(helper.getLevel(), sources(helper).playerAttack(player), 10F);
        equal(helper, 10, hurt(golem), "the second hit");
        done(helper, player);
    }

    private static void glide(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.STALKER, new BlockPos(4, 0, 2), Upgrade.GLIDE);
        player.setOnGround(false);
        player.fallDistance = 20;
        player.doTick();
        helper.assertTrue(player.fallDistance >= 20, "falls without the key");
        player.setLastClientInput(new Input(false, false, false, false, true, false, false));
        player.doTick();
        equal(helper, 0, player.fallDistance, "glides");
        teach(player);
        player.fallDistance = 20;
        player.doTick();
        helper.assertTrue(player.fallDistance >= 20, "only those who learned it");
        done(helper, player);
    }

    private UpgradeTests() {}
}
