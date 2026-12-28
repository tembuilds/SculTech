package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.Strain;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The hint beside the dial in the colour of what is worn, against the bright sky and the ground. */
public final class Hints {
    public static Script create() {
        Script script = new Script().hud(true).firstPerson(0, 60);
        suit(script, "a_rivet", FormType.RIVET, 0);
        suit(script, "b_starling", FormType.STARLING, 0);
        suit(script, "c_green", FormType.STARLING, 0xFF35E06A);
        suit(script, "d_dark_blue", FormType.RIVET, 0xFF10105A);
        suit(script, "e_black", FormType.STARLING, 0xFF000000);
        // The whole panel follows the lights, warnings do not.
        panel(script, "g_green", FormType.STARLING, 0xFF35E06A);
        panel(script, "g_pink", FormType.RIVET, 0xFFE05AD8);
        panel(script, "g_built", FormType.STARLING, 0);
        Strain[] strains = Strain.values();
        int[] colours = {Genome.DEFAULT_COLOUR, 0xE05AD8, 0x3A0808, 0xFFE070};
        for (int i = 0; i < 4; i++) {
            Strain strain = strains[i];
            int colour = colours[i];
            for (boolean out : new boolean[] {true, false}) {
                script.server("symbiote", player -> {
                    Forms.wear(player, null);
                    ModAttachments.setForm(player, new FormState(Host.SYMBIOTE, Optional.of(new Genome(strain, 1, colour)), out ? Optional.of(strain.form()) : Optional.empty(), Optional.empty(), 4));
                });
                both(script, "f_" + strain.getSerializedName() + (out ? "_out" : "_hidden"));
            }
        }
        return script;
    }

    private static void suit(Script script, String name, FormType suit, int glow) {
        script.server(name, player -> dress(player, suit, glow));
        both(script, name);
    }

    private static void panel(Script script, String name, FormType suit, int glow) {
        script.server(name, player -> {
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            dress(player, suit, glow);
        }).firstPerson(0, 60);
        for (boolean plain : new boolean[] {false, true}) {
            script.run("plain", mc -> dev.scultech.ModConfig.CLIENT.plainBars.set(plain));
            for (float share : new float[] {0.8F, 0.15F, 0.05F}) {
                for (int scale : new int[] {2, 4}) {
                    script.run("scale", mc -> {
                        mc.options.guiScale().set(scale);
                        mc.resizeGui();
                    }).server("energy", player -> {
                        int most = ModAttachments.form(player).capacity(suit);
                        ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy((int) (most * share)).withHeat(share > 0.5F ? 30 : 0));
                    }).ticks(16).shot(name + (plain ? "_plain_" : "_") + (int) (share * 100) + "_" + scale);
                }
            }
        }
        script.run("as before", mc -> {
            dev.scultech.ModConfig.CLIENT.plainBars.set(false);
            mc.options.guiScale().set(2);
            mc.resizeGui();
        }).server("creative", player -> player.setGameMode(net.minecraft.world.level.GameType.CREATIVE));
    }

    private static void both(Script script, String name) {
        script.firstPerson(0, 60).ticks(16).shot(name + "_ground").firstPerson(0, -30).ticks(2).shot(name + "_sky");
    }

    private static void dress(ServerPlayer player, FormType suit, int glow) {
        Forms.wear(player, null);
        ModAttachments.setForm(player, FormState.NONE);
        Forms.wear(player, suit);
        ItemStack stack = Gantry.sample(suit);
        stack.set(ModComponents.SUIT_COLOURS, new SuitPaint.Accents(0, glow));
        ModAttachments.setForm(player, ModAttachments.form(player).withSuit(stack, false));
    }
}
