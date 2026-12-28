package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;

/** The module that takes the eight blocks around the mined one with it. */
@EventBusSubscriber(modid = SculTech.MODID)
final class BoringGauntlet {
    /** Mining sand must not be a way to get at obsidian. */
    private static final float HARDER = 3F;

    /** Server thread only: breaking the others asks us again. */
    private static boolean busy;
    /** The side that the laser burns, too far away for the look of {@link #face}. */
    private static @Nullable Direction side;

    /** The block that is breaking is one of the others. */
    static boolean busy() {
        return busy;
    }

    /** Breaks something from this side. */
    static boolean from(Direction hit, BooleanSupplier breaks) {
        side = hit;
        try {
            return breaks.getAsBoolean();
        } finally {
            side = null;
        }
    }

    /** Last of all, because anyone may still forbid it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void mined(BreakBlockEvent event) {
        if (busy || !(event.getPlayer() instanceof ServerPlayer player) || !SuitModule.BORING_GAUNTLET.in(player) || !Forms.ready(player) || player.isShiftKeyDown()) return;
        ServerLevel level = player.level();
        BlockPos middle = event.getPos();
        float hardness = event.getState().getDestroySpeed(level, middle);
        if (hardness <= 0F || !event.getState().canHarvestBlock(level, middle, player)) return; // grass and torches do not count
        Direction.Axis through = face(player, middle).getAxis();
        ItemStack tool = player.getMainHandItem();
        boolean tooled = !tool.isEmpty();
        busy = true;
        try {
            for (BlockPos near : BlockPos.betweenClosed(middle.offset(-1, -1, -1), middle.offset(1, 1, 1))) {
                if (near.equals(middle) || near.get(through) != middle.get(through)) continue;
                BlockState state = level.getBlockState(near);
                float hard = state.getDestroySpeed(level, near);
                if (state.isAir() || state.hasBlockEntity() || hard < 0F || hard > hardness * HARDER || !state.getFluidState().isEmpty()) continue;
                if (!state.canHarvestBlock(level, near, player) || !player.mayInteract(level, near)) continue;
                if (tooled && tool.isEmpty() || !Abilities.affordable(player, ModConfig.SYNCED.boringGauntlet.get())) return;
                BlockPos pos = near.immutable();
                if (!player.gameMode.destroyBlock(pos)) continue;
                Forms.spend(player, ModConfig.SYNCED.boringGauntlet.get());
                // Everybody else is told by the block itself.
                player.connection.send(new ClientboundLevelEventPacket(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state), false));
            }
        } finally {
            busy = false;
        }
    }

    /** The side of the block that the player looks at. */
    static Direction face(ServerPlayer player, BlockPos pos) {
        if (side != null) return side;
        return player.pick(player.blockInteractionRange() + 1, 1F, false) instanceof BlockHitResult hit && hit.getBlockPos().equals(pos) ? hit.getDirection()
                : Direction.getApproximateNearest(player.getLookAngle());
    }

    private BoringGauntlet() {}
}
