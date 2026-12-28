package dev.scultech.mixin;

import dev.scultech.ability.Howl;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hush: sensors, wardens and allays hear nothing from around the Howler. Sculk catalysts do not listen this way and go on working. */
@Mixin(VibrationSystem.Listener.class)
abstract class VibrationMixin {
    @Inject(method = "handleGameEvent", at = @At("HEAD"), cancellable = true)
    private void scultech$hush(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context, Vec3 source, CallbackInfoReturnable<Boolean> result) {
        if (Howl.hushed(level, source)) result.setReturnValue(false);
    }

    /** Somebody walks on the sensor. */
    @Inject(method = "forceScheduleVibration", at = @At("HEAD"), cancellable = true)
    private void scultech$hushStep(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context, Vec3 origin, CallbackInfo info) {
        if (Howl.hushed(level, origin)) info.cancel();
    }
}
