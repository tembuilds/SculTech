package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

/** The guide pages about the SILT, every sheet, in a large and a small window. */
public final class SiltGuide {
    public static Script create() {
        Script script = new Script().hud(true).firstPerson(0, 4).ticks(20).run("no toasts", mc -> mc.gui.toastManager().clear());
        for (int scale : new int[] {2, 4}) {
            script.run("size", mc -> {
                mc.getWindow().setWindowed(1280, scale == 4 ? 960 : 720);
                mc.options.guiScale().set(scale);
            }).ticks(8);
            for (String id : new String[] {"silt_parts", "nanobot_fabricator", "silt_implant", "silt_suit", "silt_stats", "modules_silt", "ability_cards", "gantry", "flying", "keys"}) NewPages.page(script, id, scale);
        }
        return script.run("size", mc -> mc.getWindow().setWindowed(1280, 720)).run("close", mc -> mc.gui.setScreen(null)).ticks(3);
    }

    private SiltGuide() {}
}
