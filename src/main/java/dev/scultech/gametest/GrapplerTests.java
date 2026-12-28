package dev.scultech.gametest;

import static dev.scultech.ability.Abilities.*;

import dev.scultech.ModConfig;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.AbilityServer;
import dev.scultech.ability.Grapple;
import dev.scultech.ability.Tentacles;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Growth;
import dev.scultech.form.Host;
import dev.scultech.form.Upgrade;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The player looks south, towards higher z. */
final class GrapplerTests {
    static void add(Tests tests) {
        tests.test("grappler_strike", 40, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 0));
            Mob near = mob(helper, EntityTypes.HOGLIN, 4, 4), far = mob(helper, EntityTypes.HOGLIN, 4, 7);
            wish(player, Wish.STRIKE);
            damage(helper, near, 6);
            damage(helper, far, 0);
            equal(helper, FormType.GRAPPLER.capacity - 20, vitals(player).ichor(), "ichor");
            equal(helper, 16, remaining(player, JAB), "cooldown");
            wish(player, Wish.STRIKE);
            damage(helper, near, 6);
            helper.assertTrue(near.getDeltaMovement().z > 0.1, "pushed away");
            done(helper, player);
        });
        tests.test("grappler_ground_slam", 40, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 1));
            Mob left = mob(helper, EntityTypes.HOGLIN, 2, 3), right = mob(helper, EntityTypes.HOGLIN, 6, 3), far = mob(helper, EntityTypes.HOGLIN, 4, 7);
            use(player, Wish.SPECIAL, 38F, 0);
            equal(helper, 80, remaining(player, POUND), "cooldown");
            ticking(helper, player, 10);
            damage(helper, left, 0);
            helper.runAfterDelay(8, () -> {
                damage(helper, left, 10);
                damage(helper, right, 10);
                damage(helper, far, 0);
                damage(helper, player, 0);
                done(helper, player);
            });
        });
        tests.test("grappler_holds_and_slams", 80, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 1));
            Mob held = mob(helper, EntityTypes.HOGLIN, 4, 6);
            grab(helper, player, held);
            equal(helper, 0, remaining(player, GRAB), "the cooldown begins when it is let go");
            ticking(helper, player, 60);
            helper.runAfterDelay(15, () -> {
                Vec3 to = held.getBoundingBox().getCenter().subtract(player.getEyePosition());
                helper.assertTrue(to.horizontalDistance() > 3 && to.horizontalDistance() < 6 && to.x > 0.8, "hangs beside the crosshair: " + to);
                player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(held), 4F);
                damage(helper, player, 0);
                wish(player, Wish.STRIKE);
                equal(helper, 30, remaining(player, SMASH), "cooldown");
            });
            Mob near = mob(helper, EntityTypes.HOGLIN, 7, 5);
            helper.runAfterDelay(30, () -> {
                damage(helper, held, 8);
                damage(helper, near, 4);
                equal(helper, 1, Grapple.holding(player).size(), "still holds it");
                wish(player, Wish.SPECIAL);
                equal(helper, 0, Grapple.holding(player).size(), "set down");
                equal(helper, 20, remaining(player, GRAB), "cooldown");
            });
            helper.runAfterDelay(50, () -> {
                damage(helper, held, 8);
                helper.assertTrue(held.onGround(), "on the ground");
                done(helper, player);
            });
        });
        tests.test("grappler_throws", 80, helper -> {
            for (int x = 0; x < 9; x++) for (int y = 0; y < 6; y++) helper.setBlock(new BlockPos(x, y, 8), Blocks.STONE);
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 0));
            Mob held = mob(helper, EntityTypes.HOGLIN, 4, 4);
            grab(helper, player, held);
            ticking(helper, player, 70);
            helper.runAfterDelay(10, () -> use(player, Wish.WIND_UP, 0F, 1));
            helper.runAfterDelay(31, () -> {
                use(player, Wish.THROW, 0F, 20);
                equal(helper, 0, Grapple.holding(player).size(), "gone");
                helper.assertTrue(held.getDeltaMovement().z > 1, "fast: " + held.getDeltaMovement());
            });
            helper.runAfterDelay(60, () -> {
                damage(helper, held, 10);
                done(helper, player);
            });
        });
        tests.test("grappler_throw_hits_another", 80, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 0), Upgrade.WRECKER);
            Mob held = mob(helper, EntityTypes.HOGLIN, 4, 3), other = mob(helper, EntityTypes.IRON_GOLEM, 4, 7);
            grab(helper, player, held);
            ticking(helper, player, 60);
            helper.runAfterDelay(8, () -> use(player, Wish.WIND_UP, 0F, 1));
            // Claims a full wind-up at once: the server counts for itself.
            helper.runAfterDelay(9, () -> use(player, Wish.THROW, 0F, 20));
            helper.runAfterDelay(50, () -> {
                float power = 0.25F + 0.75F * 5 / 20;
                damage(helper, held, 10 * power + 4);
                damage(helper, other, 10 * power + 4);
                done(helper, player);
            });
        });
        tests.test("grappler_who_can_be_grabbed", 40, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 0));
            for (EntityType<? extends LivingEntity> type : List.of(EntityTypes.ARMOR_STAND, EntityTypes.SHULKER, EntityTypes.WARDEN, EntityTypes.WITHER, EntityTypes.ELDER_GUARDIAN, EntityTypes.IRON_GOLEM)) {
                LivingEntity target = helper.spawn(type, new BlockPos(4, 0, 4));
                helper.assertFalse(Tentacles.grabbable(player, target), type.getDescription().getString());
                target.discard();
            }
            Mob golem = mob(helper, EntityTypes.IRON_GOLEM, 4, 4);
            learn(player, Upgrade.HEAVY_CATCH);
            helper.assertTrue(Tentacles.grabbable(player, golem), "100 health with Heavy Catch");
            golem.discard();

            ServerPlayer other = Tests.player(helper, new BlockPos(4, 0, 4), "other-player");
            helper.assertFalse(Tentacles.grabbable(player, other), "players are off by default");
            var players = ModConfig.SYNCED.grabPlayers;
            players.set(true);
            try {
                use(player, Wish.GRAB, 0F, other.getId());
                equal(helper, 1, Grapple.holding(player).size(), "a player, when the config allows it");
                equal(helper, 60, Tentacles.grabTicks(player, other), "3 seconds");
                Tests.remove(other);
                equal(helper, 0, Grapple.holding(player).size(), "logged out");
            } finally {
                players.set(false);
            }
            done(helper, player);
        });
        tests.test("grappler_pets", 60, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 0));
            Wolf wolf = mob(helper, EntityTypes.WOLF, 4, 4);
            wolf.tame(player);
            grab(helper, player, wolf);
            wish(player, Wish.STRIKE);
            equal(helper, 0, remaining(player, SMASH), "no slam with a pet");
            ticking(helper, player, 40);
            helper.runAfterDelay(5, () -> use(player, Wish.THROW, 0F, 20));
            helper.runAfterDelay(30, () -> {
                damage(helper, wolf, 0);
                equal(helper, 0, Grapple.holding(player).size(), "set down");
                done(helper, player);
            });
        });
        tests.test("grappler_lets_go", 100, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 1));
            Mob held = mob(helper, EntityTypes.HOGLIN, 4, 5);
            grab(helper, player, held);
            player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 3F);
            equal(helper, 1, Grapple.holding(player).size(), "a small hit");
            player.setInvulnerableTime(0);
            player.setHealth(20F);
            player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 18F);
            equal(helper, 0, Grapple.holding(player).size(), "a hard hit");
            ready(player);
            grab(helper, player, held);
            Forms.wear(player, null);
            player.doTick();
            equal(helper, 0, Grapple.holding(player).size(), "retracted");
            Forms.wear(player, FormType.GRAPPLER);
            ready(player);
            var seconds = ModConfig.SYNCED.grabSeconds;
            seconds.set(1D);
            try {
                grab(helper, player, held);
            } finally {
                seconds.set(seconds.getDefault());
            }
            ticking(helper, player, 90);
            helper.runAfterDelay(15, () -> equal(helper, 1, Grapple.holding(player).size(), "not yet"));
            helper.runAfterDelay(25, () -> {
                equal(helper, 0, Grapple.holding(player).size(), "after a second");
                ready(player);
                held.snapTo(helper.absoluteVec(new Vec3(4.5, 0, 5.5)));
                grab(helper, player, held);
            });
            helper.runAfterDelay(45, () -> {
                equal(helper, 1, Grapple.holding(player).size(), "again");
                for (int x = 0; x < 9; x++) for (int y = 0; y < 6; y++) helper.setBlock(new BlockPos(x, y, 2), Blocks.STONE);
            });
            helper.runAfterDelay(70, () -> {
                equal(helper, 0, Grapple.holding(player).size(), "a wall between them");
                done(helper, player);
            });
        });
        tests.test("grappler_two_at_once", 60, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 1), Upgrade.DOUBLE_GRASP);
            Mob one = mob(helper, EntityTypes.HOGLIN, 4, 5);
            grab(helper, player, one);
            ticking(helper, player, 50);
            Mob[] two = new Mob[1];
            helper.runAfterDelay(10, () -> {
                two[0] = mob(helper, EntityTypes.HOGLIN, 4, 6);
                use(player, Wish.GRAB, 0F, two[0].getId());
                equal(helper, 2, Grapple.holding(player).size(), "both");
            });
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(one.getX() > two[0].getX() + 1.5, "one on each side: " + (one.getX() - two[0].getX()));
                wish(player, Wish.STRIKE);
            });
            helper.runAfterDelay(35, () -> {
                damage(helper, one, 8);
                damage(helper, two[0], 8);
                done(helper, player);
            });
        });
        tests.test("grappler_climbs", 60, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 4));
            player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
            // The room itself has walls, 4.5 blocks away.
            var range = ModConfig.SYNCED.gripRange;
            range.set(2D);
            use(player, Wish.GRIP, 0F, 1);
            helper.assertFalse(Tentacles.hangs(player), "there is nothing to hold on to");
            for (int x = 3; x < 6; x++) for (int y = 0; y < 5; y++) helper.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
            use(player, Wish.GRIP, 0F, 2);
            helper.assertTrue(Tentacles.hangs(player), "a wall");
            player.fallDistance = 30;
            ticking(helper, player, 30);
            helper.runAfterDelay(15, () -> {
                helper.assertTrue(Tentacles.hangs(player) && player.fallDistance < 1, "no fall while it holds: " + player.fallDistance);
                double paid = FormType.GRAPPLER.capacity - vitals(player).ichor();
                helper.assertTrue(paid >= 4 && paid < 8, "paid " + paid);
                for (int x = 3; x < 6; x++) for (int y = 0; y < 5; y++) helper.setBlock(new BlockPos(x, y, 6), Blocks.AIR);
            });
            helper.runAfterDelay(20, () -> {
                helper.assertFalse(Tentacles.hangs(player), "the wall is gone");
                for (int x = 3; x < 6; x++) for (int z = 3; z < 6; z++) helper.setBlock(new BlockPos(x, 4, z), Blocks.STONE);
                player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
                use(player, Wish.GRIP, 0F, 2);
                helper.assertTrue(Tentacles.hangs(player), "a ceiling");
                range.set(range.getDefault());
                done(helper, player);
            });
        });
        tests.test("grappler_walks_on_tentacles", 60, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 4));
            var range = ModConfig.SYNCED.gripRange;
            range.set(2D);
            double ground = Tentacles.floor(player, Vec3.ZERO, 2);
            helper.assertTrue(Math.abs(ground - helper.absoluteVec(Vec3.ZERO).y) < 0.01, "the floor is at " + ground);
            player.snapTo(helper.absoluteVec(new Vec3(4.5, 4, 4.5)));
            use(player, Wish.GRIP, 0F, Grapple.STRIDE);
            helper.assertFalse(Tentacles.hangs(player), "too high: that would be flight");
            player.snapTo(helper.absoluteVec(new Vec3(4.5, 1.1, 4.5)));
            player.fallDistance = 20;
            use(player, Wish.GRIP, 0F, Grapple.STRIDE);
            helper.assertFalse(Tentacles.hangs(player), "nobody escapes a hard fall like that");
            player.resetFallDistance();
            use(player, Wish.GRIP, 0F, 2);
            helper.assertFalse(Tentacles.hangs(player), "the floor is no wall");
            use(player, Wish.GRIP, 0F, Grapple.STRIDE);
            helper.assertTrue(Tentacles.hangs(player), "carried");
            // Steps become a slope, and a gap is stepped over.
            helper.setBlock(new BlockPos(4, 0, 5), Blocks.STONE);
            double slope = Tentacles.floor(player, new Vec3(0, 0, 1), 2) - ground;
            helper.assertTrue(slope > 0.3 && slope < 0.9, "a step ahead raises the floor by " + slope);
            net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(), player.getX(), ground, player.getZ(), new ItemStack(Items.DIAMOND));
            item.setNoPickUpDelay();
            helper.getLevel().addFreshEntity(item);
            ticking(helper, player, 30);
            helper.runAfterDelay(15, () -> {
                helper.assertTrue(Tentacles.hangs(player), "it let go by itself");
                helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 1, "what lies below is not picked up");
                ModConfig.SYNCED.stride.set(false);
            });
            helper.runAfterDelay(20, () -> {
                ModConfig.SYNCED.stride.set(true);
                range.set(range.getDefault());
                helper.assertFalse(Tentacles.hangs(player), "switched off");
                done(helper, player);
            });
        });
        tests.test("grappler_far_blocks", 60, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 0));
            equal(helper, 10, player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE), "reach");
            learn(player, Upgrade.LONG_REACH);
            player.doTick();
            equal(helper, 14, player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE), "with Long Reach");
            equal(helper, player.getAttributeBaseValue(Attributes.ENTITY_INTERACTION_RANGE), player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE), "weapons as ever");

            // The last block of a stack, then the next stack out of the inventory.
            helper.setBlock(new BlockPos(4, 1, 8), Blocks.STONE);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
            player.getInventory().setItem(20, new ItemStack(Items.DIRT, 7));
            place(helper, player, new BlockPos(4, 1, 8), Direction.NORTH);
            helper.assertBlockPresent(Blocks.DIRT, new BlockPos(4, 1, 7));
            player.doTick();
            equal(helper, 7, player.getMainHandItem().getCount(), "the next stack");
            helper.assertTrue(player.getInventory().getItem(20).isEmpty(), "taken, not copied");
            Forms.wear(player, null);
            player.doTick();
            equal(helper, player.getAttributeBaseValue(Attributes.BLOCK_INTERACTION_RANGE), player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE), "retracted");
            done(helper, player);
        });
        tests.test("grappler_fetch", 40, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 0), Upgrade.FETCH);
            BlockPos far = new BlockPos(4, 1, 8), near = new BlockPos(4, 1, 2), hard = new BlockPos(5, 1, 8);
            for (BlockPos pos : List.of(far, near, hard)) helper.setBlock(pos, Blocks.STONE);
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(hard)), "broken by hand");
            equal(helper, 0, player.getInventory().countItem(Items.COBBLESTONE), "a bare hand still gets nothing");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            player.gameMode.destroyBlock(helper.absolutePos(far));
            equal(helper, 1, player.getInventory().countItem(Items.COBBLESTONE), "from afar into the inventory");
            player.gameMode.destroyBlock(helper.absolutePos(near));
            equal(helper, 1, player.getInventory().countItem(Items.COBBLESTONE), "from nearby as ever");
            equal(helper, 1, helper.getEntities(EntityTypes.ITEM).size(), "on the ground");
            helper.getEntities(EntityTypes.ITEM).forEach(item -> item.discard());
            done(helper, player);
        });
        tests.test("grappler_four_hands", 60, helper -> {
            ServerPlayer player = wearing(helper, new BlockPos(4, 0, 0), Upgrade.FOUR_HANDS);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            for (int z = 2; z < 9; z++) helper.setBlock(new BlockPos(4, 1, z), Blocks.STONE);
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 1, 2)));
            for (int z = 2; z < 6; z++) helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 1, z));
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(4, 1, 6));
            player.setShiftKeyDown(true);
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 1, 6)));
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(4, 1, 7));
            player.setShiftKeyDown(false);
            // Mining something soft does not take the hard block behind it, nor what the tool cannot harvest.
            helper.setBlock(new BlockPos(4, 1, 6), Blocks.DIRT);
            helper.setBlock(new BlockPos(4, 1, 7), Blocks.OBSIDIAN);
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 1, 6)));
            helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(4, 1, 7));

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COBBLESTONE, 2));
            player.getInventory().setItem(20, new ItemStack(Items.COBBLESTONE, 10));
            int before = player.getInventory().countItem(Items.COBBLESTONE);
            place(helper, player, new BlockPos(4, 1, 7), Direction.NORTH);
            player.doTick();
            for (int z = 3; z < 7; z++) helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(4, 1, z));
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 1, 2));
            equal(helper, before - 4, player.getInventory().countItem(Items.COBBLESTONE), "paid for all four");
            // One chest, not four.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHEST, 8));
            place(helper, player, new BlockPos(4, 1, 7), Direction.UP);
            player.doTick();
            equal(helper, 7, player.getMainHandItem().getCount(), "chests");
            helper.getEntities(EntityTypes.ITEM).forEach(item -> item.discard());
            done(helper, player);
        });
    }

    // ---- helpers ----

    private static ServerPlayer wearing(GameTestHelper helper, BlockPos feet, Upgrade... upgrades) {
        ServerPlayer player = Tests.player(helper, feet);
        helper.assertTrue(Forms.wear(player, FormType.GRAPPLER), "could not wear it");
        learn(player, upgrades);
        ready(player);
        player.doTick();
        ready(player);
        return player;
    }

    private static void learn(ServerPlayer player, Upgrade... upgrades) {
        ModAttachments.setForm(player, ModAttachments.form(player).withHost(Host.SYMBIOTE, Optional.of(ModAttachments.form(player).genome().orElseThrow().withGrowth(
                new Growth(List.of(upgrades), 0, java.util.Arrays.stream(upgrades).filter(Upgrade::last).findFirst())))));
    }

    private static void ready(ServerPlayer player) {
        ModAttachments.setVitals(player, Vitals.EMPTY.withAmount(FormType.GRAPPLER, FormType.GRAPPLER.capacity));
    }

    private static void wish(ServerPlayer player, Wish wish) {
        use(player, wish, 0F, 0);
    }

    private static void use(ServerPlayer player, Wish wish, float pitch, int number) {
        AbilityServer.use(player, new Use(wish, 0F, pitch, number));
    }

    private static void grab(GameTestHelper helper, ServerPlayer player, LivingEntity target) {
        int before = Grapple.holding(player).size();
        use(player, Wish.GRAB, 0F, target.getId());
        equal(helper, before + 1, Grapple.holding(player).size(), "holds it");
    }

    private static void place(GameTestHelper helper, ServerPlayer player, BlockPos against, Direction face) {
        BlockPos pos = helper.absolutePos(against);
        Vec3 at = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.5));
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(at, face, pos, false));
    }

    private static void ticking(GameTestHelper helper, ServerPlayer player, int ticks) {
        for (int i = 1; i <= ticks; i++) helper.runAfterDelay(i, () -> {
            if (!player.isRemoved()) player.doTick();
        });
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

    private GrapplerTests() {}
}
