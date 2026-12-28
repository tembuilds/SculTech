package dev.scultech.gametest;

import dev.scultech.ModConfig;
import dev.scultech.ability.AbilityServer;
import dev.scultech.ability.Aim;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;

/** How far the repulsor reaches. High above the other tests, where nothing is in the way. */
final class RepulsorTests {
    private static final int UP = 100, NEAR = 50, FAR = 70;
    /** Far from all other tests: letting go of the chunks at the end would also stop those that run in them. */
    private static final int EAST = 4 + 80 * 16;

    static void add(Tests tests) {
        tests.test("repulsor_range", 20_000, helper -> {
            ServerLevel level = helper.getLevel();
            ServerPlayer player = Tests.player(helper, new BlockPos(EAST, UP, 0));
            helper.assertTrue(Forms.wear(player, FormType.RIVET), "could not wear the suit");
            BlockPos start = player.blockPosition();
            chunks(level, start, true);
            // Chunks load in their own time, and ticks are short here: 20 of them were sometimes not enough. A line ends where the world does, and creatures are only found in a chunk that ticks.
            helper.startSequence().thenWaitUntil(() -> {
                for (int z = 0; z <= FAR + 16; z += 16) helper.assertTrue(level.isPositionEntityTicking(start.south(z)), "not loaded yet, " + z + " blocks away");
            }).thenExecute(() -> {
                IronGolem near = golem(helper, NEAR), far = golem(helper, FAR);
                try {
                    shoot(helper, player);
                    helper.assertTrue(lost(near) == 16, "at " + NEAR + " blocks: " + lost(near) + " damage");
                    helper.assertTrue(lost(far) == 0, "hit at " + FAR + " blocks, the range is " + ModConfig.SYNCED.repulsorRange.get());
                    ModConfig.SYNCED.repulsorRange.set(128.0);
                    shoot(helper, player);
                    helper.assertTrue(lost(far) == 16, "not hit at " + FAR + " blocks with a range of 128");
                } finally {
                    ModConfig.SYNCED.repulsorRange.set(ModConfig.SYNCED.repulsorRange.getDefault());
                    near.discard();
                    far.discard();
                    chunks(level, start, false);
                    Tests.remove(player);
                }
            }).thenSucceed();
        });
        tests.test("repulsor_loads_no_chunks", 20, helper -> {
            ServerLevel level = helper.getLevel();
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 0));
            level.getChunk(6250, 6250); // the only one far and wide
            player.setPos(100_008, 200, 100_008);
            for (float yaw : new float[] {0, 37, 90, 180, 225, 270}) {
                Aim.Line line = Aim.line(player, Aim.look(yaw, 0), 128, 0.3);
                double off = Math.max(Math.abs(line.to().x - 100_008), Math.abs(line.to().z - 100_008));
                helper.assertTrue(line.side() == null && off > 7.9 && off < 8, "yaw " + yaw + " went " + off + " blocks, the chunk ends after 8");
            }
            helper.assertTrue(Aim.line(player, Aim.look(0, -90), 128, 0.3).to().y > 320, "straight up was cut short");
            helper.assertTrue(level.getChunkSource().getChunkNow(6251, 6250) == null && level.getChunkSource().getChunkNow(6250, 6251) == null, "loaded a chunk");
            Tests.remove(player);
            helper.succeed();
        });
    }

    private static void shoot(GameTestHelper helper, ServerPlayer player) {
        ModAttachments.setVitals(player, Vitals.EMPTY.withEnergy(FormType.RIVET.capacity));
        helper.assertTrue(AbilityServer.lance(player, 0, 0, true), "refused");
    }

    private static IronGolem golem(GameTestHelper helper, int away) {
        IronGolem golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(EAST, UP, away));
        golem.setNoGravity(true);
        return golem;
    }

    private static float lost(IronGolem golem) {
        return golem.getMaxHealth() - golem.getHealth();
    }

    private static void chunks(ServerLevel level, BlockPos start, boolean keep) {
        for (int z = 0; z <= 128; z += 16) level.setChunkForced(start.getX() >> 4, start.getZ() + z >> 4, keep);
    }

    private RepulsorTests() {}
}
