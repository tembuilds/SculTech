package dev.scultech.visualtest.scripts;

import dev.scultech.form.Host;
import dev.scultech.fusion.HeartMenu;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;

/** The other half of {@link LanFusion}. */
public final class LanFusionGuest {
    public static Script create() {
        Script script = new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false)
                .until("it fuses", 900, () -> Minecraft.getInstance().player.containerMenu instanceof HeartMenu menu && menu.fuses());
        for (int i = 0; i < 60; i++) {
            script.run("the sculk valve", mc -> {
                if (mc.player.containerMenu instanceof HeartMenu) FusionChamber.balance(true);
            }).ticks(2);
            if (i == 40) script.check("the other valve is moved by the host", () -> FusionChamber.menu().valve(false) > 10).shot("lan_valves");
        }
        for (int i = 0; i < 50; i++) script.run("the sculk valve", mc -> {
            if (mc.player.containerMenu instanceof HeartMenu) FusionChamber.balance(true);
        }).ticks(2);
        return script.until("in the chamber", 400, () -> ModAttachments.form(Minecraft.getInstance().player).scene().isPresent()).ticks(30).shot("lan_inside")
                .until("it is theirs", 120, () -> ModAttachments.form(Minecraft.getInstance().player).host() == Host.FUSED).ticks(10);
    }

    private LanFusionGuest() {}
}
