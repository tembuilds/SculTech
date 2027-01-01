package dev.scultech.mixin;

import dev.scultech.ability.Deflector;
import dev.scultech.ability.Sculk;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Deflector. Not the impact event: that one only names the first creature a piercing arrow meets. */
@Mixin(Entity.class)
abstract class EntityMixin {
    @Inject(method = "deflection", at = @At("HEAD"), cancellable = true)
    private void scultech$deflector(Projectile projectile, CallbackInfoReturnable<ProjectileDeflection> result) {
        if ((Object) this instanceof Player player && Deflector.deflects(player, projectile)) result.setReturnValue(ProjectileDeflection.REVERSE);
    }

    /** What a SculTech suit raised is gone with the world, or it would be an ordinary monster afterwards. */
    @Inject(method = "shouldBeSaved", at = @At("HEAD"), cancellable = true)
    private void scultech$risen(CallbackInfoReturnable<Boolean> result) {
        if (Sculk.risen((Entity) (Object) this)) result.setReturnValue(false);
    }
}
