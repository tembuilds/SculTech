package dev.scultech.mixin;

import dev.scultech.ability.DustForm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dust Form: through walls like a spectator. The game sets this anew in every tick, after the event, and would make them crawl inside a block. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Player;noPhysics:Z", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void scultech$dust(CallbackInfo info) {
        Player self = (Player) (Object) this;
        if (!DustForm.is(self)) return;
        self.noPhysics = true;
        self.setOnGround(false);
    }

    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void scultech$stand(CallbackInfo info) {
        Player self = (Player) (Object) this;
        if (!DustForm.is(self)) return;
        self.setPose(Pose.STANDING);
        info.cancel();
    }
}
