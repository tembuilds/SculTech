package dev.scultech.client.hud;

import dev.scultech.registry.ModAttachments;
import net.minecraft.util.Mth;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.hud.FormHud.Reading;
import dev.scultech.form.FormType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.ARGB;

/** For everyone who wants bars and numbers and nothing that moves. Same places, same symbols. */
final class PlainPanel {
    private static final Slots.Style STYLE = new Slots.Style(SculTech.id("hud/slot_iron"), 0xFFE8E8E8, 0xFFFFFFFF, 0xFFC0C0C0, 0);
    private static final int BAR = 10;

    private PlainPanel() {}

    static void draw(GuiGraphicsExtractor graphics, int x, int y, boolean narrow, Reading reading, boolean shown) {
        int width = narrow ? FormHud.NARROW : FormHud.WIDTH;
        boolean tech = reading.form().isTech();
        if (shown) {
            float share = reading.share(), locked = reading.locked();
            String amount = narrow ? TechPanel.number(reading.amount())
                    : tech ? TechPanel.number(reading.amount()) + " FE" : TechPanel.number(reading.amount()) + " / " + TechPanel.number(reading.form().capacity) + " mB";
            FlightHud.Level level = reading.form().flies() ? FlightHud.level(reading.player()) : FlightHud.Level.FINE;
            boolean low = reading.form().flies() ? level.ordinal() >= FlightHud.Level.LAST.ordinal() : share < (tech ? TechPanel.LOW : 0.25F);
            int top = tech ? y : y + BAR + 1;
            boolean free = !tech && ModConfig.SYNCED.wornIchorCost.getAsDouble() == 0; // nothing to watch
            // White numbers lie on it, so painted lights are darkened.
            int light = tech ? TechPanel.light(reading.player(), 0) : 0, full = !tech ? 0xFF1E8E98 : level != FlightHud.Level.FINE ? 0xFFB87418 : light != 0 ? ARGB.scaleRGB(light, 0.6F)
                    : reading.form() == FormType.STARLING ? 0xFF7A55C8 : reading.form() == FormType.SILT ? 0xFF5E8A1C : 0xFFB87418;
            if (!free) bar(graphics, x, top, width, share, low ? 0xFFB83224 : full, amount);
            if (tech) {
                boolean vents = reading.vents(), silt = reading.form() == FormType.SILT;
                String heat = locked > 0F ? I18n.get(vents ? silt ? "hud.scultech.overheated" : "hud.scultech.vents" : "hud.scultech.power_cut")
                        : narrow ? Math.round(reading.heat()) + "%" : I18n.get("hud.scultech.heat") + " " + Math.round(reading.heat()) + "%";
                int hot = reading.heat() >= 80F || locked > 0F ? 0xFFB83224 : 0xFF9A5A2A;
                if (silt && locked <= 0F) {
                    float swarm = FormHud.swarm(reading.partial());
                    String left = Math.round(Math.ceil(swarm * 100F)) + "%";
                    bar(graphics, x, y + BAR + 1, width, swarm, swarm < TechPanel.THIN ? 0xFFB83224 : 0xFF566673, narrow ? left : I18n.get("hud.scultech.nanobots") + " " + left);
                    // Its laser has the place that is left, until the form key is held.
                    if (reading.heat() > 0F && reading.hold() <= 0F) {
                        int from = x + 3 * Slots.STEP + 2;
                        if (narrow) bar(graphics, x, y - 5, width, reading.heat() / 100F, hot, "");
                        else bar(graphics, from, y + 25, x + width - from, reading.heat() / 100F, hot, Math.round(reading.heat()) + "%");
                    }
                } else if (reading.form() == FormType.SCULTECH && locked <= 0F) {
                    String charge = Integer.toString(Mth.floor(ModAttachments.vitals(reading.player()).charge()));
                    bar(graphics, x, y + BAR + 1, width, TechPanel.charge(reading.player()), 0xFF1E8E98, narrow ? charge : I18n.get("hud.scultech.charge") + " " + charge);
                    if (reading.heat() > 0F) bar(graphics, x, y - 5, width, reading.heat() / 100F, hot, "");
                } else bar(graphics, x, y + BAR + 1, width, reading.heat() / 100F, hot, heat);
            }
            if (reading.form().flies()) FlightHud.beside(graphics, reading.player(), x + 1, y, true);
            Slots.row(graphics, x, y + 22, reading.form(), reading.player(), STYLE, false, 3F, reading.time());
            if (reading.form() == FormType.SILT) Slots.passive(graphics, x, y, false, reading.player(), STYLE, 1F);
        }
        if (reading.hold() > 0F) {
            int from = x + 3 * Slots.STEP + 2;
            if (narrow) bar(graphics, x, y - 5, width, reading.hold(), 0xFFFFFFFF, "");
            else bar(graphics, from, y + 25, x + width - from, reading.hold(), 0xFF8A8A8A, Keys.formLetter());
        }
    }

    private static void bar(GuiGraphicsExtractor graphics, int x, int y, int width, float share, int colour, String text) {
        int height = text.isEmpty() ? 4 : BAR;
        graphics.fill(x, y, x + width, y + height, 0xE0101317);
        graphics.fill(x + 1, y + 1, x + 1 + Math.round((width - 2) * Math.clamp(share, 0F, 1F)), y + height - 1, colour);
        Font font = Minecraft.getInstance().font;
        if (!text.isEmpty()) graphics.text(font, text, x + (width - font.width(text)) / 2, y + 1, 0xFFFFFFFF);
    }
}
