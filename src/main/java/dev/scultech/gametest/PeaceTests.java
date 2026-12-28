package dev.scultech.gametest;

import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.level.gameevent.GameEvent;

/** Sculk leaves hosts alone, worn or hidden, and nobody else. Always with a second player next to them. */
final class PeaceTests {
    private static final BlockPos SENSOR = new BlockPos(4, 0, 4);

    static void add(Tests tests) {
        tests.test("peace_warden", 5, helper -> pair(helper, (host, other) -> {
            Warden warden = helper.spawn(EntityTypes.WARDEN, new BlockPos(4, 0, 7));
            helper.assertFalse(warden.canTargetEntity(host), "targets a host");
            helper.assertTrue(warden.canTargetEntity(other), "leaves everyone alone");
            warden.increaseAngerAt(host, 150, false);
            warden.increaseAngerAt(other, 150, false);
            helper.assertTrue(warden.getEntityAngryAt().filter(other::equals).isPresent(), "angry at " + warden.getEntityAngryAt());
            Forms.clear(host);
            helper.assertTrue(warden.canTargetEntity(host), "no longer a host");
            warden.discard();
        }));
        tests.test("peace_darkness", 5, helper -> pair(helper, (host, other) -> {
            Warden.applyDarknessAround(helper.getLevel(), helper.absoluteVec(new net.minecraft.world.phys.Vec3(4, 0, 4)), null, 40); // what a shrieker does
            helper.assertFalse(host.hasEffect(MobEffects.DARKNESS), "a host in the dark");
            helper.assertTrue(other.hasEffect(MobEffects.DARKNESS), "nobody in the dark");
            host.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20));
            helper.assertTrue(host.hasEffect(MobEffects.BLINDNESS), "other effects still work");
        }));
        for (Block sensor : new Block[] {Blocks.SCULK_SENSOR, Blocks.CALIBRATED_SCULK_SENSOR}) {
            tests.test("peace_" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(sensor).getPath(), 120, helper -> {
                helper.setBlock(SENSOR, sensor);
                ServerPlayer host = Tests.player(helper, new BlockPos(2, 0, 4)), other = Tests.player(helper, new BlockPos(6, 0, 4));
                Forms.host(host, FormType.STALKER, Genome.DEFAULT_COLOUR);
                helper.runAfterDelay(5, () -> {
                    host.gameEvent(GameEvent.HIT_GROUND);
                    sensor.stepOn(helper.getLevel(), helper.absolutePos(SENSOR), helper.getBlockState(SENSOR), host);
                });
                helper.runAfterDelay(20, () -> {
                    helper.assertTrue(quiet(helper), "it heard a host");
                    other.gameEvent(GameEvent.HIT_GROUND);
                });
                helper.runAfterDelay(35, () -> {
                    helper.assertFalse(quiet(helper), "it is deaf to everyone");
                    Tests.remove(host);
                    Tests.remove(other);
                    helper.succeed();
                });
            });
        }
    }

    private static boolean quiet(GameTestHelper helper) {
        return SculkSensorBlock.getPhase(helper.getBlockState(SENSOR)) == SculkSensorPhase.INACTIVE;
    }

    private static void pair(GameTestHelper helper, java.util.function.BiConsumer<ServerPlayer, ServerPlayer> body) {
        ServerPlayer host = Tests.player(helper, new BlockPos(2, 0, 4)), other = Tests.player(helper, new BlockPos(6, 0, 4));
        Forms.host(host, FormType.REAVER, Genome.DEFAULT_COLOUR);
        body.accept(host, other);
        Tests.remove(host);
        Tests.remove(other);
        helper.succeed();
    }

    private PeaceTests() {}
}
