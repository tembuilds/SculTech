package dev.scultech.visualtest.scripts;

import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/** The pad and its monitor: from all sides, at night, half built, and its screen at every GUI scale. */
public final class Pad {
    public static Script create() {
        Script script = Gantry.begin(2).server("away", player -> Gantry.stand(player, 0, 2.4)).firstPerson(180, 28).ticks(8).shot("pad_front")
                .server("side", player -> Gantry.stand(player, 1.6, 1.6)).firstPerson(135, 32).ticks(4).shot("pad_corner")
                .server("back", player -> Gantry.stand(player, 0, -2.2)).firstPerson(0, 32).ticks(4).shot("pad_back")
                .server("top", player -> Gantry.stand(player, 0, 1.1)).firstPerson(180, 60).ticks(4).shot("pad_top").hud(true)
                .server("open", player -> player.openMenu(Gantry.pad(player))).until("screen", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>).ticks(4).shot("pad_half")
                .server("painted", player -> {
                    Gantry.pad(player).release(player);
                    player.getInventory().clearContent();
                    Gantry.pad(player).dock(painted());
                }).ticks(10);
        for (int scale = 1; scale <= 4; scale++) {
            int now = scale;
            script.run("scale " + scale, mc -> {
                mc.options.guiScale().set(now);
                mc.resizeGui();
            }).ticks(4).shot("pad_scale_" + scale);
        }
        return script.run("scale back", mc -> {
            mc.options.guiScale().set(0);
            mc.resizeGui();
        }).run("close", mc -> mc.player.closeContainer()).hud(false).command("time set midnight").server("away", player -> Gantry.stand(player, 0, 2.6)).firstPerson(180, 14).ticks(25).shot("pad_night");
    }

    private static ItemStack painted() {
        ItemStack suit = Gantry.item(4);
        suit.set(DataComponents.DYED_COLOR, new DyedItemColor(0x2A4FA8));
        suit.set(ModComponents.SUIT_COLOURS, new SuitPaint.Accents(0xFFD8D8E0, 0xFF44FF88));
        suit.set(ModComponents.SUIT, dev.scultech.gantry.Gantry.data(suit).withModules(List.of(SuitModule.SHOCK_PLATING, SuitModule.LEAP_JETS)));
        return suit;
    }

    private Pad() {}
}
