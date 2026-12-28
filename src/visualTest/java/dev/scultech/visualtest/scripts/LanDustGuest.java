package dev.scultech.visualtest.scripts;

import dev.scultech.client.ability.AbilityEffects;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

public final class LanDustGuest {
    private static long from;

    public static Script create() {
        return new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).look(90, 5)
                .until("a SILT", 900, () -> host() != null && ModAttachments.form(host()).wears(FormType.SILT)).ticks(5).shot("before")
                .until("dust", 200, () -> dust() > 0F).run("from", mc -> from = mc.level.getGameTime()).film("dust", 8, 9).until("reformed", 260, () -> dust() <= 0F)
                .check("ten seconds", () -> {
                    System.out.println("DUST " + (Minecraft.getInstance().level.getGameTime() - from));
                    return Math.abs(Minecraft.getInstance().level.getGameTime() - from - 200) < 15;
                }).ticks(5).shot("reformed").until("mines", 200, () -> host().isSwinging()).ticks(8).film("tool", 6, 1);
    }

    private static float dust() {
        return AbilityEffects.dustLeft(host().getId(), 0F);
    }

    private static AbstractClientPlayer host() {
        var mc = Minecraft.getInstance();
        return mc.level.players().stream().filter(player -> player != mc.player).findFirst().orElse(null);
    }

    private LanDustGuest() {}
}
