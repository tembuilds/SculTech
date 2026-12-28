package dev.scultech.visualtest.scripts;

import dev.scultech.gantry.Gantry;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonInfo;

/** The real mouse on the pad's screen: every button hears of a click anywhere on it, the colour follows a drag to outside and is sent once. */
public final class Clicks {
    private static Script s;
    private static int before, heard;

    public static Script create() {
        s = dev.scultech.visualtest.scripts.Gantry.begin(4).hud(true).server("beside", player -> dev.scultech.visualtest.scripts.Gantry.away(player, 3))
                .server("open", player -> player.openMenu(dev.scultech.visualtest.scripts.Gantry.pad(player)))
                .until("screen", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>).ticks(4);
        reachable("parts");
        at(259, 27).ticks(2).shot("click_hover");
        button(1).shot("click_pressed");
        button(0).ticks(3);
        reachable("paint");
        at(250, 90); // was swallowed by the slots behind it
        button(1).ticks(2);
        at(270, 95).ticks(2);
        at(400, -40).ticks(2).shot("click_dragged"); // far outside, still held: full colour, full brightness
        s.server("not sent yet", player -> before = paint(player)).check("nothing was sent while dragging", () -> before == 0);
        button(0).ticks(6);
        s.server("sent", player -> heard = paint(player)).check("sent on release, the corner of the palette", () -> heard >> 16 == 0 && (heard & 0xFF) == 0xFF);
        at(294, 90);
        button(1).ticks(1);
        at(294, 100).ticks(1);
        button(0).ticks(6);
        s.server("hue", player -> {
            before = heard;
            heard = paint(player);
        }).check("the hue bar", () -> heard != before);
        at(287, 27);
        button(1);
        button(0).ticks(3);
        reachable("modules");
        s.run("close", mc -> mc.player.closeContainer()).ticks(3);
        Cradle.at(s);
        reachable("cradle");
        s.run("guide", mc -> dev.scultech.client.guide.GuideClient.open(dev.scultech.guide.Guide.PAGES.get(1))).ticks(4);
        reachable("guide");
        s.run("close", mc -> mc.gui.setScreen(null)).ticks(2);
        return s;
    }

    private static int paint(net.minecraft.server.level.ServerPlayer player) {
        return Gantry.paint(dev.scultech.visualtest.scripts.Gantry.pad(player).suit()) & 0xFFFFFF;
    }

    /** What the screen gives a click to, at the corners and in the middle of each widget. */
    static void reachable(String name) {
        s.check("all widgets can be clicked: " + name, () -> {
            Screen screen = Minecraft.getInstance().gui.screen();
            for (var child : screen.children()) {
                if (!(child instanceof AbstractWidget w) || child instanceof net.minecraft.client.gui.components.inventory.SlotGroup || !w.isActive()) continue;
                for (double[] p : new double[][] {{0.5, 0.5}, {w.getWidth() - 0.5, 0.5}, {0.5, w.getHeight() - 0.5}, {w.getWidth() - 0.5, w.getHeight() - 0.5}, {w.getWidth() / 2.0, w.getHeight() / 2.0}}) {
                    if (screen.getChildAt(w.getX() + p[0], w.getY() + p[1]).orElse(null) != child) {
                        System.out.println("CLICKS " + w.getClass() + " " + w.getRectangle() + " at " + p[0] + " " + p[1] + " goes to " + screen.getChildAt(w.getX() + p[0], w.getY() + p[1]));
                        return false;
                    }
                }
            }
            return true;
        });
    }

    private static Script at(int x, int y) {
        return s.run("mouse " + x + " " + y, mc -> {
            var screen = (AbstractContainerScreen<?>) mc.gui.screen();
            double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
            for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), (screen.getLeftPos() + x) * scale + i, (screen.getTopPos() + y) * scale, 1, 0);
        }).ticks(1);
    }

    private static Script button(int down) {
        return s.run(down == 1 ? "press" : "let go", mc -> mc.mouseHandler.onButton(mc.getWindow().handle(), new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0), down)).ticks(1);
    }

    private Clicks() {}
}
