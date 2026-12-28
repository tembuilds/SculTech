package dev.scultech.mixin;

import dev.scultech.form.ArmourSwap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Locks the armour slots while a form is worn: slot clicks, right click and dispensers all ask here. Player does not override it. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Inject(method = "canUseSlot", at = @At("HEAD"), cancellable = true)
    private void scultech$lockArmour(EquipmentSlot slot, CallbackInfoReturnable<Boolean> result) {
        if ((Object) this instanceof Player player && ArmourSwap.locked(player, slot)) result.setReturnValue(false);
    }
}
