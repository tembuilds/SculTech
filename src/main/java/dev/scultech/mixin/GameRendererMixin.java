package dev.scultech.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.scultech.client.ability.NightVision;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The night vision of a suit fades. The game knows only all of it or the blinking of the last seconds. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @ModifyReturnValue(method = "nightVisionScale", at = @At("RETURN"))
    private static float scultech$fade(float scale, LivingEntity camera, float partialTick) {
        return NightVision.scale(camera, scale, partialTick);
    }
}
