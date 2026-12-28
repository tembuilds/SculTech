package dev.scultech.visualtest.scripts;

import dev.scultech.ModConfig;
import dev.scultech.form.Forms;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitPaint;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.silt.Silt;
import dev.scultech.visualtest.Script;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** The display of the SILT: with power and nanobots in all amounts, painted, as plain bars, in a small window, inside its wearer; its first and last ticks; the tooltip. */
public final class SiltHud {
    public static Script create() {
        Script s = new Script().hud(true).firstPerson(0, 60).server("wear", player -> {
            player.setGameMode(GameType.SURVIVAL);
            Forms.clear(player);
            if (!Forms.wear(player, FormType.SILT)) throw new IllegalStateException("refused");
        });
        for (boolean plain : new boolean[] {false, true}) for (int scale : new int[] {4, 2}) {
            String name = (plain ? "plain_" : "panel_") + scale + "_";
            s.run("scale", mc -> {
                ModConfig.CLIENT.plainBars.set(plain);
                mc.options.guiScale().set(scale);
                mc.resizeGui();
            });
            state(s, 1F, 1000, 0);
            s.shot(name + "full");
            state(s, 0.6F, 520, 45);
            s.shot(name + "half");
            state(s, 0.12F, 130, 85);
            s.shot(name + "low");
            state(s, 0F, 0, 0);
            s.shot(name + "empty");
        }
        s.run("as before", mc -> {
            ModConfig.CLIENT.plainBars.set(false);
            mc.options.guiScale().set(4);
            mc.resizeGui();
        });
        state(s, 0.8F, 760, 20);
        s.server("painted", player -> glow(player, 0xFF59C8FF)).ticks(8).shot("painted").server("as built", player -> glow(player, 0));
        s.server("cut", player -> Forms.lock(player, 40)).ticks(10).shot("cut").ticks(40);
        // Put away and called with the key, as a player does.
        s.firstPerson(0, 0).hold("key.scultech.form").ticks(14).release("key.scultech.form").ticks(4).shot("in_1").ticks(30).shot("asleep").server("fewer", player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withNanobots(300))).ticks(12).shot("asleep_low")
                .hold("key.scultech.form").ticks(8).shot("asleep_hold").ticks(6).release("key.scultech.form").check("comes", () -> ModAttachments.form(net.minecraft.client.Minecraft.getInstance().player).scene().isPresent())
                .film("out", 12, 3).ticks(10).shot("out_done");
        s.server("tooltip", player -> {
            ItemStack implant = new ItemStack(Silt.IMPLANT.get());
            implant.set(ModComponents.NANOBOTS, 640);
            player.getInventory().setItem(9, implant);
        }).ticks(3).screen("inventory", () -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player)).ticks(6).run("mouse", mc -> {
            InventoryScreen screen = (InventoryScreen) mc.gui.screen();
            double scale = mc.getWindow().getGuiScale();
            for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), (screen.getLeftPos() + 16) * scale + i, (screen.getTopPos() + 92) * scale, 1, 0);
        }).ticks(4).shot("inventory");
        return s;
    }

    private static void state(Script s, float share, int nanobots, float heat) {
        s.server("state", player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy((int) (4_000_000 * share)).withNanobots(nanobots).withHeat(heat))).ticks(14);
    }

    private static void glow(net.minecraft.server.level.ServerPlayer player, int glow) {
        FormState form = ModAttachments.form(player);
        ModAttachments.setForm(player, new FormState(form.host(), form.genome(), form.worn(), form.scene(), form.vigor(), new SuitPaint(0, 0, glow), form.stowed(), form.modules(), form.suit(), form.flight(), form.cutting(), form.swarm(), form.shield(), form.dust()));
    }

    private SiltHud() {}
}
