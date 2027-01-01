package dev.scultech.client.ability;

import dev.scultech.ability.Sculk;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** Every tech suit with power sees in the dark, by itself. The effect exists only here, so no milk, no potion and no saved game can get in its way. */
public final class NightVision {
    /** On at this light or less, off at that light or more. In between it stays as it is, so the edge of a torch's light does not switch it to and fro. */
    private static final int DARK = 5, BRIGHT = 9;
    /** Per tick: a second to come, two to go. */
    private static final float IN = 1 / 20F, OUT = 1 / 40F;

    private static @Nullable MobEffectInstance effect;
    private static boolean on;
    private static float before, now;

    static void tick(LocalPlayer player) {
        int light = player.level().getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition()));
        on = ModAttachments.form(player).worn().filter(FormType::isTech).isPresent() && (Forms.ready(player) || Sculk.ready(player)) && light < (on ? BRIGHT : DARK + 1);
        before = now;
        now = on ? Math.min(1F, now + IN) : Math.max(0F, now - OUT);
        if (now > 0F && !player.hasEffect(MobEffects.NIGHT_VISION)) {
            effect = new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, true, false, false);
            player.forceAddEffect(effect, null);
        } else if (now == 0F && effect != null) {
            if (player.getEffect(MobEffects.NIGHT_VISION) == effect) player.removeEffectNoUpdate(MobEffects.NIGHT_VISION);
            effect = null;
        }
    }

    static void reset() {
        effect = null;
        on = false;
        before = now = 0F;
    }

    /** How much of it there is, 0..1. A real potion counts too, and its last seconds do not blink while the suit sees. vanilla: what the game makes of the effect. */
    public static float scale(LivingEntity camera, float vanilla, float partialTick) {
        if (camera != Minecraft.getInstance().player) return vanilla;
        return Math.max(camera.getEffect(MobEffects.NIGHT_VISION) == effect ? 0F : vanilla, Mth.lerp(partialTick, before, now));
    }

    private NightVision() {}
}
