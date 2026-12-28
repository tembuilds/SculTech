package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.SculTechScript.wear;

import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Night vision comes and goes by itself in every tech suit, without a step or a blink, also at the edge of a torch's light and when a potion ends. */
public final class Night {
    private static float last;

    public static Script create() {
        Script script = new Script().hud(true).command("gamemode survival")
                .command("fill -4 -60 -4 4 -54 14 minecraft:stone").command("fill -3 -60 -3 3 -55 13 minecraft:air").command("tp @s 0.5 -60 0.5 0 5").firstPerson(0, 5).ticks(30);
        for (FormType suit : new FormType[] {FormType.RIVET, FormType.STARLING, FormType.SILT}) {
            String name = suit.name().toLowerCase();
            script.server("bare", player -> Forms.wear(player, null)).ticks(45).check("dark without " + name, () -> scale() == 0F).shot("a_" + name + "_none")
                    .server(name, player -> {
                        wear(player, suit);
                        ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(100_000).withNanobots(1_000));
                    }).run("from here", mc -> last = scale());
            smooth(script, 30).check("full in " + name, () -> scale() == 1F).shot("b_" + name + "_full");
        }
        script.command("setblock 0 -60 3 minecraft:sea_lantern").ticks(2);
        smooth(script, 45).check("gone in the light", () -> scale() == 0F).shot("c_light").command("setblock 0 -60 3 minecraft:air");
        smooth(script, 30).check("back", () -> scale() == 1F);
        // Light 7 lies in between: nothing changes. The lamp stands far enough away.
        script.command("setblock 0 -59 9 minecraft:sea_lantern").ticks(2);
        smooth(script, 30).check("stays at the edge", () -> scale() == 1F).command("setblock 0 -59 9 minecraft:air")
                .server("potion", player -> player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 30)));
        smooth(script, 50).check("over the end of a potion", () -> scale() == 1F)
                .server("no power", player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(0)));
        return smooth(script, 45).check("none without power", () -> scale() == 0F);
    }

    private static Script smooth(Script script, int ticks) {
        script.run("from here", mc -> last = scale());
        for (int i = 0; i < ticks; i++) script.ticks(1).check("smooth", () -> {
            float now = scale(), step = Math.abs(now - last);
            last = now;
            return step < 0.06F;
        });
        return script;
    }

    private static float scale() {
        var player = Minecraft.getInstance().player;
        return player.hasEffect(MobEffects.NIGHT_VISION) ? GameRenderer.nightVisionScale(player, 1F) : 0F;
    }

    private Night() {}
}
