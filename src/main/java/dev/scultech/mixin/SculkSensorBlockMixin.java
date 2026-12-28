package dev.scultech.mixin;

import dev.scultech.form.FormEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Being walked on goes around the sensor's hearing. */
@Mixin(SculkSensorBlock.class)
abstract class SculkSensorBlockMixin {
    @Inject(method = "stepOn", at = @At("HEAD"), cancellable = true)
    private void scultech$ignoreKin(Level level, BlockPos pos, BlockState state, Entity entity, CallbackInfo info) {
        if (FormEvents.kin(entity)) info.cancel();
    }
}
