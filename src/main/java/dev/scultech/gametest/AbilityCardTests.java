package dev.scultech.gametest;

import dev.scultech.ability.Abilities;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.AbilityServer;
import dev.scultech.ability.Mirror;
import dev.scultech.ability.SuitAbility;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Vitals;
import dev.scultech.form.Wardrobe;
import dev.scultech.gametest.SiltTests.Ward;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryMenu;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** The cards that unlock what Sneak + move does: which goes where, and each of the six. */
final class AbilityCardTests {
    private static final int ENERGY = 200_000;

    static void add(Tests tests) {
        tests.test("card_one_per_suit", 5, AbilityCardTests::one);
        tests.test("card_locked", 5, AbilityCardTests::locked);
        tests.test("card_ground_slam", 20, AbilityCardTests::slam);
        tests.test("card_bulwark", 120, AbilityCardTests::bulwark);
        tests.test("card_sonic_burst", 40, AbilityCardTests::sonic);
        tests.test("card_stasis_pulse", 120, AbilityCardTests::stasis);
        tests.test("card_dust_form", 280, AbilityCardTests::dust);
        for (String way : new String[] {"no time", "logout", "dimension", "press"}) tests.test("card_dust_ends_" + way.replace(' ', '_'), 20, helper -> dustEnds(helper, way));
        tests.test("card_mirror_swarm", 220, AbilityCardTests::mirror);
    }

    private static ServerPlayer wearing(GameTestHelper helper, FormType kind, SuitModule... modules) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        ItemStack suit = Gantry.sample(kind);
        suit.set(ModComponents.SUIT, Gantry.data(suit).withModules(List.of(modules)).withEnergy(ENERGY));
        ModAttachments.setWardrobe(player, new Wardrobe(suit, List.of()));
        ModAttachments.setForm(player, ModAttachments.form(player).withSuit(suit, true));
        helper.assertTrue(Forms.wear(player, kind), "could not wear it");
        ModAttachments.setVitals(player, vitals(player).withEnergy(ENERGY));
        player.setOnGround(true);
        return player;
    }

    private static Vitals vitals(ServerPlayer player) {
        return ModAttachments.vitals(player);
    }

    private static long left(Ward w) {
        return Math.max(0, vitals(w.player).cooldowns().getOrDefault(Abilities.DUST_FORM, 0L) - w.player.level().getGameTime());
    }

    private static void use(ServerPlayer player) {
        AbilityServer.use(player, new Use(Wish.CARD, player.getYRot(), player.getXRot(), 0));
    }

    private static void near(GameTestHelper helper, double is, double expected, double by, String what) {
        helper.assertTrue(Math.abs(is - expected) <= by, what + ": expected " + expected + " but was " + is);
    }

    private static double lost(LivingEntity entity) {
        return entity.getMaxHealth() - entity.getHealth();
    }

    private static void done(GameTestHelper helper, ServerPlayer player, LivingEntity... others) {
        for (LivingEntity other : others) other.discard();
        Tests.remove(player);
        helper.succeed();
    }

    private static void one(GameTestHelper helper) {
        for (SuitModule card : SuitModule.values()) if (card.kind == SuitModule.Kind.ABILITY) {
            helper.assertTrue(List.of(FormType.values()).stream().filter(card::fits).count() == 1, card + " is for one suit");
        }
        for (FormType suit : List.of(FormType.RIVET, FormType.STARLING, FormType.SILT)) {
            helper.assertTrue(List.of(SuitModule.values()).stream().filter(card -> card.kind == SuitModule.Kind.ABILITY && card.fits(suit)).count() == 2, "two for a " + suit);
        }
        helper.setBlock(new BlockPos(4, 0, 4), Gantry.PAD.get());
        GantryPadBlockEntity pad = helper.getBlockEntity(new BlockPos(4, 0, 4), GantryPadBlockEntity.class);
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 6));
        for (SuitModule module : List.of(SuitModule.GROUND_SLAM, SuitModule.BULWARK, SuitModule.SONIC_BURST, SuitModule.FOCUS_LENS)) player.getInventory().add(new ItemStack(Gantry.MODULES.get(module).get()));
        player.openMenu(pad);
        GantryMenu menu = (GantryMenu) player.containerMenu;
        int first = menu.slots.size() - GantryMenu.PLACES, hotbar = first - 9;
        pad.dock(Gantry.sample(FormType.RIVET));
        for (int i = 0; i < 4; i++) menu.clicked(hotbar + i, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertTrue(Gantry.data(pad.suit()).modules().equals(List.of(SuitModule.GROUND_SLAM, SuitModule.FOCUS_LENS)), "one card of this suit: " + Gantry.data(pad.suit()).modules());
        menu.clicked(hotbar + 1, 0, ContainerInput.PICKUP, player);
        menu.clicked(first + 2, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(Gantry.data(pad.suit()).modules().size() == 2, "not beside the other");
        menu.clicked(first, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(Gantry.data(pad.suit()).modules().equals(List.of(SuitModule.BULWARK, SuitModule.FOCUS_LENS)) && menu.getCarried().is(Gantry.MODULES.get(SuitModule.GROUND_SLAM)), "swapped: " + Gantry.data(pad.suit()).modules());
        player.closeContainer();
        done(helper, player);
    }

    private static void locked(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.RIVET);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 4, 0, 6);
        use(player);
        helper.assertTrue(vitals(player).energy() == ENERGY && lost(husk) == 0, "locked, but something happened");
        done(helper, player, husk);
    }

    private static void slam(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.RIVET, SuitModule.GROUND_SLAM);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 4, 0, 6), golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, 2, 0, 4);
        use(player);
        near(helper, lost(golem), 10, 0.1, "damage");
        helper.assertTrue(husk.getDeltaMovement().z > 0.2, "not thrown back: " + husk.getDeltaMovement());
        near(helper, ENERGY - vitals(player).energy(), 8_000, 0, "FE");
        use(player);
        near(helper, lost(golem), 10, 0.1, "cooldown");
        // Out of the air: nothing until the ground, then harder, and unhurt.
        ModAttachments.setVitals(player, vitals(player).withCooldown(Abilities.GROUND_SLAM, helper.getLevel().getGameTime(), 0));
        Vec3 ground = player.position();
        player.setPos(ground.add(0, 6, 0));
        player.setOnGround(false);
        helper.runAfterDelay(8, () -> {
            golem.damageCooldownTime = 0;
            golem.setHealth(golem.getMaxHealth());
            use(player);
            player.doTick();
            near(helper, lost(golem), 0, 0, "still in the air");
            player.setPos(ground);
            player.causeFallDamage(20, 1F, player.damageSources().fall());
            player.setOnGround(true);
            player.doTick();
            near(helper, lost(golem), 13, 0.1, "damage out of the air");
            near(helper, player.getHealth(), player.getMaxHealth(), 0, "fell");
            done(helper, player, husk, golem);
        });
    }

    private static void bulwark(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.RIVET, SuitModule.BULWARK);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, 2, 0, 4);
        player.hurtServer(helper.getLevel(), player.damageSources().generic(), 8F);
        double plain = lost(player);
        player.setHealth(player.getMaxHealth());
        player.damageCooldownTime = 0;
        use(player);
        helper.assertTrue(SuitAbility.rooted(player) && player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == 0, "feet are free");
        player.hurtServer(helper.getLevel(), player.damageSources().generic(), 8F);
        near(helper, lost(player), plain * 0.3, 0.05, "damage while it stands");
        helper.assertTrue(!AbilityServer.leap(player, 0F, 5), "leapt with locked feet");
        helper.onEachTick(() -> {
            if (!player.hasDisconnected()) player.doTick();
        });
        helper.runAfterDelay(70, () -> near(helper, lost(golem), 0, 0, "burst too early"));
        helper.runAfterDelay(90, () -> {
            near(helper, lost(golem), plain * 0.7, 0.05, "what it gives back");
            helper.assertTrue(!SuitAbility.rooted(player), "still locked");
            done(helper, player, golem);
        });
    }

    private static void sonic(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.STARLING, SuitModule.SONIC_BURST);
        player.setPos(helper.absoluteVec(new Vec3(4.5, 0, 0.5)));
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, 4, 0, 4), beside = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, 0, 0, 4);
        use(player);
        near(helper, ENERGY - vitals(player).energy(), 12_000, 0, "FE");
        for (int i = 0; i < 4; i++) {
            player.setPos(player.position().add(0, 0, SuitAbility.BURST_SPEED));
            player.doTick();
        }
        near(helper, lost(golem), 8, 0.1, "in the way, once");
        near(helper, lost(beside), 0, 0, "beside it");
        done(helper, player, golem, beside);
    }

    private static Arrow arrow(GameTestHelper helper, @org.jspecify.annotations.Nullable ServerPlayer owner, double x) {
        Vec3 at = helper.absoluteVec(new Vec3(x, 2.5, 1.5));
        Arrow arrow = new Arrow(helper.getLevel(), at.x, at.y, at.z, new ItemStack(Items.ARROW), null);
        arrow.setOwner(owner);
        arrow.setDeltaMovement(0, 0, 0.3);
        helper.getLevel().addFreshEntity(arrow);
        return arrow;
    }

    private static void stasis(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, FormType.STARLING, SuitModule.STASIS_PULSE);
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 6, 0, 6), cow = helper.spawnWithNoFreeWill(EntityTypes.COW, 2, 0, 6);
        use(player);
        near(helper, ENERGY - vitals(player).energy(), 15_000, 0, "FE");
        helper.assertTrue(husk.hasEffect(MobEffects.SLOWNESS) && !cow.hasEffect(MobEffects.SLOWNESS), "slows enemies only");
        Arrow theirs = arrow(helper, null, 2.5), own = arrow(helper, player, 6.5);
        Vec3 there = theirs.position(), here = own.position();
        helper.onEachTick(() -> {
            if (!player.hasDisconnected()) player.doTick();
        });
        helper.runAfterDelay(5, () -> helper.assertTrue(own.position().distanceTo(here) > 0.5, "their own arrow hangs too"));
        helper.runAfterDelay(50, () -> near(helper, theirs.position().distanceTo(there), 0, 1.0E-6, "the arrow moved"));
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(theirs.getY() < there.y - 1 && Math.abs(theirs.getZ() - there.z) < 0.1, "did not fall straight down: " + theirs.position().subtract(there));
            theirs.discard();
            own.discard();
            done(helper, player, husk, cow);
        });
    }

    private static void dust(GameTestHelper helper) {
        Ward w = SiltModuleTests.worn(helper, SuitModule.DUST_FORM);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, 2, 0, 7);
        int before = vitals(w.player).energy(), units = vitals(w.player).nanobots();
        ModAttachments.setVitals(w.player, vitals(w.player).withNanobots(59));
        use(w.player);
        w.check(vitals(w.player).nanobots() == 59 && vitals(w.player).energy() == before, "too few of them: free");
        ModAttachments.setVitals(w.player, vitals(w.player).withNanobots(units));
        use(w.player);
        w.equal(units - vitals(w.player).nanobots(), 60, "reserve");
        w.equal(before - vitals(w.player).energy(), 10_000, "FE");
        w.check(!w.player.hurtServer(helper.getLevel(), w.player.damageSources().generic(), 10F) && vitals(w.player).nanobots() == units - 60, "dust was hit");
        w.player.attack(golem);
        near(helper, lost(golem), 0, 0, "dust hit back");
        helper.setBlock(new BlockPos(3, 0, 5), Blocks.STONE);
        BlockPos stone = helper.absolutePos(new BlockPos(3, 0, 5));
        w.check(!w.player.gameMode.destroyBlock(stone), "dust broke a block");
        helper.setBlock(new BlockPos(3, 0, 5), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        w.player.gameMode.useItemOn(w.player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(stone), Direction.UP, stone, false));
        w.check(!helper.getBlockState(new BlockPos(3, 0, 5)).getValue(LeverBlock.POWERED), "dust pulled a lever");
        w.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENDER_PEARL));
        w.player.gameMode.useItem(w.player, helper.getLevel(), w.player.getMainHandItem(), InteractionHand.MAIN_HAND);
        w.equal(w.player.getMainHandItem().getCount(), 1, "dust threw a pearl");
        w.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        w.check(left(w) == 0, "the wait begins too early");
        for (int x = 4; x <= 6; x++) for (int y = 0; y <= 2; y++) for (int z = 1; z <= 3; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        Vec3 inside = helper.absoluteVec(new Vec3(5.5, 0.5, 2.5));
        float health = w.player.getHealth();
        for (int i = 1; i < 200; i++) helper.runAfterDelay(i, () -> {
            w.player.setPos(inside);
            w.pass(1);
            w.check(w.form().dust() && w.player.noPhysics, "over too early");
        });
        helper.runAfterDelay(203, () -> {
            w.pass(1);
            w.check(!w.form().dust() && !w.player.noPhysics, "dust for ever");
            near(helper, w.player.getHealth(), health, 0.01, "health");
            w.check(helper.getLevel().noBlockCollision(w.player, w.player.getBoundingBox().deflate(1.0E-5)) && w.player.position().distanceTo(inside) < 3.5, "ends in a block: " + w.player.position() + ", was in " + inside);
            near(helper, left(w), 800, 5, "the wait after it");
            w.check(w.player.hurtServer(helper.getLevel(), w.player.damageSources().generic(), 1F), "nothing can hurt");
            golem.discard();
            w.done();
        });
    }

    /** Whatever ends it early, nobody stays dust and nobody stays in a wall. */
    private static void dustEnds(GameTestHelper helper, String way) {
        Ward w = SiltModuleTests.worn(helper, SuitModule.DUST_FORM);
        use(w.player);
        for (int x = 4; x <= 6; x++) for (int y = 0; y <= 2; y++) for (int z = 1; z <= 3; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        w.player.setPos(helper.absoluteVec(new Vec3(5.5, 0.5, 2.5)));
        w.pass(1);
        w.check(w.form().dust(), "not dust");
        switch (way) {
            case "no time" -> { // after a crash, or as the copy of somebody who died
                w.player.removeData(Abilities.MOTION);
                w.pass(1);
            }
            case "logout" -> EventHooks.firePlayerLoggedOut(w.player);
            case "dimension" -> EventHooks.firePlayerChangedDimensionEvent(w.player, Level.OVERWORLD, Level.NETHER);
            default -> use(w.player);
        }
        w.check(!w.form().dust() && !w.player.noPhysics, "still dust");
        w.check(helper.getLevel().noBlockCollision(w.player, w.player.getBoundingBox().deflate(1.0E-5)), "in a block");
        if (!way.equals("logout")) w.check(left(w) > 700, "no wait");
        w.done();
    }

    private static void mirror(GameTestHelper helper) {
        Ward w = SiltModuleTests.worn(helper, SuitModule.MIRROR_SWARM);
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 4, 0, 7), cow = helper.spawnWithNoFreeWill(EntityTypes.COW, 3, 0, 7);
        husk.setTarget(w.player);
        int units = vitals(w.player).nanobots();
        use(w.player);
        w.equal(units - vitals(w.player).nanobots(), 150, "reserve");
        Mirror mirror = helper.getLevel().getEntitiesOfClass(Mirror.class, w.player.getBoundingBox().inflate(4)).getFirst();
        w.check(husk.getTarget() == mirror && mirror.getOwner() == w.player, "not drawn to it");
        w.check(!mirror.hurtServer(helper.getLevel(), mirror.damageSources().mobAttack(husk), 50F) && mirror.isAlive(), "it can be hurt");
        for (int i = 1; i < 180; i++) helper.runAfterDelay(i, () -> w.pass(1));
        helper.runAfterDelay(150, () -> w.check(mirror.isAlive() && lost(husk) == 0, "over too early"));
        helper.runAfterDelay(180, () -> {
            w.check(mirror.isRemoved(), "still there");
            near(helper, lost(husk), 6, 0.6, "damage of the burst");
            near(helper, lost(cow), 0, 0, "a cow");
            husk.discard();
            cow.discard();
            w.done();
        });
    }

    private AbilityCardTests() {}
}
