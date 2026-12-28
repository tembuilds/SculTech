package dev.scultech.mixin;

import dev.scultech.logistics.NodeThings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Players, explosions, pistons, commands and other mods all end up here. No event covers them all. */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void scultech$hostChanged(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> info) {
        BlockState before = info.getReturnValue();
        if (before != null && before.getBlock() != state.getBlock()) NodeThings.hostChanged((LevelChunk) (Object) this, pos);
    }
}
