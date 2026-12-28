package dev.scultech.mixin;

import dev.scultech.form.FormEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Everything a warden does about someone (hearing, sniffing, anger, attacking) asks this first. */
@Mixin(Warden.class)
abstract class WardenMixin {
    @Inject(method = "canTargetEntity", at = @At("HEAD"), cancellable = true)
    private void scultech$leaveKinAlone(@Nullable Entity entity, CallbackInfoReturnable<Boolean> result) {
        if (FormEvents.kin(entity)) result.setReturnValue(false);
    }
}
