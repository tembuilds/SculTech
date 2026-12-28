package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.form.SuitModule;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.Nullable;

/** Quarry Lens: the laser mines with the held pickaxe. Gyro Frame: neither air nor water slow mining down. */
@EventBusSubscriber(modid = SculTech.MODID)
final class Mining {
    /** Ticks between two blocks that did not break at once, as by hand. */
    private static final int PAUSE = 5;

    /** Whose laser is asking right now how fast it mines. Server thread only. */
    private static @Nullable ServerPlayer lasing;

    /** One tick of the laser on this block. False: it does not mine here. */
    static boolean laser(ServerPlayer player, Motion motion, Vec3 from, @Nullable BlockHitResult hit) {
        if (hit == null || !mayMine(player, from, hit)) {
            stop(player, motion);
            return false;
        }
        ServerLevel level = player.level();
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        ItemStack tool = player.getMainHandItem();
        long now = level.getGameTime();
        if (!pos.equals(motion.minePos) || state != motion.mineState || tool != motion.mineTool) {
            stop(player, motion);
            motion.minePos = pos.immutable();
            motion.mineState = state;
            motion.mineTool = tool;
        }
        if (now < motion.mineNext) return true;
        boolean first = motion.mined == 0F;
        lasing = player;
        try {
            motion.mined += player.getAbilities().instabuild ? 1F : state.getDestroyProgress(player, level, pos);
        } finally {
            lasing = null;
        }
        if (motion.mined < 1F) {
            level.destroyBlockProgress(cracks(player), pos, (int) (motion.mined * 10F));
            return true;
        }
        if (!first || player.getAbilities().instabuild) motion.mineNext = now + PAUSE;
        stop(player, motion);
        if (BoringGauntlet.from(hit.getDirection(), () -> player.gameMode.destroyBlock(pos))) {
            // Everybody else is told by the block itself.
            player.connection.send(new ClientboundLevelEventPacket(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state), false));
        }
        return true;
    }

    private static boolean mayMine(ServerPlayer player, Vec3 from, BlockHitResult hit) {
        double range = ModConfig.SYNCED.quarryRange.get();
        if (!SuitModule.QUARRY_LENS.in(player) || !player.getMainHandItem().is(ItemTags.PICKAXES) || hit.getLocation().distanceToSqr(from) > range * range) return false;
        ServerLevel level = player.level();
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && state.getDestroySpeed(level, pos) >= 0F && state.canHarvestBlock(level, pos, player) && player.mayInteract(level, pos)
                && !player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer());
    }

    static void stop(ServerPlayer player, Motion motion) {
        if (motion.minePos == null) return;
        player.level().destroyBlockProgress(cracks(player), motion.minePos, -1);
        motion.minePos = null;
        motion.mineState = null;
        motion.mineTool = null;
        motion.mined = 0F;
    }

    /** Not the player's own number: that one belongs to mining by hand, and they would not be told about it. */
    private static int cracks(ServerPlayer player) {
        return -1 - player.getId();
    }

    /** Both sides. */
    @SubscribeEvent
    static void steady(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (player != lasing && !SuitModule.GYRO_FRAME.works(player)) return;
        float speed = event.getNewSpeed();
        if (!player.onGround()) speed *= 5F;
        double water = player.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED);
        if (player.isEyeInFluid(FluidTags.WATER) && water > 0 && water < 1) speed /= (float) water;
        event.setNewSpeed(speed);
    }

    private Mining() {}
}
