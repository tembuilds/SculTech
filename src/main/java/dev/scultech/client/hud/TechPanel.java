package dev.scultech.client.hud;

import dev.scultech.SculTech;
import dev.scultech.client.hud.FormHud.Reading;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** An instrument: a dial with two scales, exact numbers, three lamps for the abilities. In the middle of a SILT's is its swarm. Painted by tools/HudArt.java. */
final class TechPanel {
    static final int DIAL = 38, ENERGY = 20, HEAT = 10;
    static final int AMBER = 0xFFFFB23E, PALE = 0xFFFFE08A, RED = 0xFFF0452C, OFF = 0xFF5C6671;
    static final float LOW = 0.2F, VENTS = 60F;
    static final int VIOLET = 0xFFC4A2FF, LIME = 0xFFB8FF3C;
    /** The picture of the swarm, and how many steps it has. */
    private static final int SWARM = 15, SWARMS = 20;
    /** Share of the nanobots below which the number warns. */
    static final float THIN = 0.25F;

    /** The colours of one suit. light: energy and lamps, pale: the ring of the form key, end: of the names of its sprites, trim: laid over the painted trim, 0 = nothing. */
    private record Look(int light, int pale, String end, Slots.Style style, int trim) {}

    private static final Look RIVET = new Look(AMBER, PALE, "", new Slots.Style(SculTech.id("hud/slot_iron"), AMBER, 0xFFFFF3CF, 0xFF9AA6AF, 0), 0),
            STARLING = new Look(VIOLET, 0xFFE6D8FF, "_starling", new Slots.Style(SculTech.id("hud/slot_starling"), VIOLET, 0xFFFFFFFF, 0xFFB9AFD0, 0), 0),
            SILT = new Look(LIME, 0xFFE4FFB0, "_silt", new Slots.Style(SculTech.id("hud/slot_silt"), LIME, 0xFFFFFFFF, 0xFFA9B8C2, 0), 0);

    private TechPanel() {}

    /** As built, or in the colour the lights of the suit were painted in, like the hint beside it. Warnings keep their own. */
    private static Look look(FormType form, LocalPlayer player) {
        Look built = form == FormType.STARLING ? STARLING : form == FormType.SILT ? SILT : RIVET;
        int light = light(player, 0);
        return light == 0 ? built : new Look(light, pale(light), built.end, new Slots.Style(built.style.frame(), light, ARGB.srgbLerp(0.8F, light, 0xFFFFFFFF), built.style.letter(), light), light);
    }

    /** The painted lights of the suit, light enough to be read. built: if they are not painted. */
    static int light(LocalPlayer player, int built) {
        int glow = ModAttachments.form(player).colours().glow();
        return glow == 0 ? built : FormHud.readable(0xFF000000 | glow);
    }

    static int pale(int light) {
        return ARGB.srgbLerp(0.6F, light, 0xFFFFFFFF);
    }

    /** One frame of a scale: the first so many segments. */
    static void frame(GuiGraphicsExtractor graphics, String name, int frames, int frame, int x, int y, int colour) {
        if (frame < 0) return;
        Identifier sprite = SculTech.id("hud/" + name);
        graphics.blitSprite(GuiPipeline.TEXTURED, sprite, DIAL * (frames + 1), DIAL, frame * DIAL, 0, x, y, DIAL, DIAL, colour);
    }

    /** All full segments, and the next one as bright as it is full. */
    private static void scale(GuiGraphicsExtractor graphics, String name, int segments, float share, int x, int y, int colour, float alpha) {
        float lit = Math.clamp(share, 0F, 1F) * segments;
        int full = Mth.floor(lit);
        if (full < segments && lit > full) frame(graphics, name, segments, full + 1, x, y, ARGB.color(alpha * (0.25F + 0.6F * (lit - full)), colour));
        if (full > 0) frame(graphics, name, segments, full, x, y, ARGB.color(alpha, colour));
    }

    /** As many pixels as there are nanobots, and never quite still. share: 0..1 */
    static void swarm(GuiGraphicsExtractor graphics, int middleX, int middleY, float share, float time, int colour) {
        int step = share <= 0F ? 0 : Math.clamp(Math.round(share * SWARMS), 1, SWARMS), row = FormHud.calm() ? 0 : (int) (time / 7F) % 4;
        graphics.blitSprite(GuiPipeline.TEXTURED, SculTech.id("hud/swarm"), SWARM * (SWARMS + 1), SWARM * 4, step * SWARM, row * SWARM, middleX - 7, middleY - 7, SWARM, SWARM, colour);
    }

    static void draw(GuiGraphicsExtractor graphics, int x, int y, boolean narrow, Reading reading, float boot) {
        boolean flies = reading.form().flies(), silt = reading.form() == FormType.SILT;
        Look look = look(reading.form(), reading.player());
        if (boot <= 0F) {
            FormHud.ring(graphics, x + (narrow ? FormHud.NARROW : FormHud.WIDTH) - 19, y + FormHud.KNOT_Y, reading.hold(), reading.glow(), look.pale);
            return;
        }
        boolean calm = FormHud.calm();
        float time = reading.time(), share = reading.share(), locked = reading.locked();
        boolean vents = reading.vents(), cut = locked > 0F && !vents;
        // The Starling warns twice: amber first, then red.
        FlightHud.Level level = flies ? FlightHud.level(reading.player()) : share < LOW ? FlightHud.Level.LAST : FlightHud.Level.FINE;
        boolean empty = reading.amount() <= 0F, low = level != FlightHud.Level.FINE;
        int alarm = level == FlightHud.Level.LOW ? AMBER : RED;
        boolean blink = calm || Mth.sin(time * (share < LOW / 2 || locked > 0F ? 0.75F : 0.4F)) > -0.2F;

        // Struck: the picture jumps and loses lines.
        int hurt = reading.player().hurtTime;
        float hit = hurt <= 0 ? 0F : hurt / 10F;
        int jolt = hit > 0F ? Math.round(noise((int) (time * 2F)) * 2.4F * hit * FormHud.shake()) : 0;
        float light = hit > 0F && !calm && noise((int) (time * 3F) + 7) > 0.15F ? 0.3F : cut && !calm ? 0.35F + 0.25F * Math.abs(noise((int) time)) : 1F;
        // Starting, every line flickers once before it stays.
        float body = calm ? Math.min(1F, boot) : boot < 1F ? (boot > 0.4F && boot < 0.7F ? 0.2F : 0.8F) : 1F;

        int dialX = x + (narrow ? FormHud.NARROW : FormHud.WIDTH) - DIAL + jolt;
        FormHud.sprite(graphics, "dial" + look.end, dialX, y, DIAL, DIAL, ARGB.white(body));
        if (look.trim != 0) FormHud.sprite(graphics, silt ? "dial_trim_silt" : "dial_trim", dialX, y, DIAL, DIAL, ARGB.multiplyAlpha(look.trim, body));

        float run = Math.clamp((boot - 1F) / 5F, 0F, 1F);
        int energy = empty || low ? alarm : look.light;
        if (run > 0F) scale(graphics, "dial_energy", ENERGY, share * Mth.sin(run * Mth.HALF_PI), dialX, y, energy, light * (low && !blink ? 0.45F : 1F));
        // The heat needle goes to the end and back once, like any instrument that is switched on.
        float test = Math.clamp((boot - 4F) / 7F, 0F, 1F), heat = Math.max(reading.heat() / 100F, test < 1F ? Mth.sin(test * Mth.PI) : 0F);
        if (boot > 4F) {
            int colour = vents ? (blink ? 0xFFFFF0D0 : RED) : heat > 0.5F ? ARGB.srgbLerp((heat - 0.5F) * 2F, 0xFFE8742A, 0xFFFF3A22) : ARGB.srgbLerp(heat * 2F, 0xFF9A5A3A, 0xFFE8742A);
            scale(graphics, "dial_heat", HEAT, heat, dialX, y, colour, light);
        }

        // The lamp in the middle: steady when all is well.
        float breath = calm ? 0.9F : 0.86F + 0.14F * Mth.sin(time * 0.09F);
        int core = empty ? (blink ? 0xFF7A1C14 : 0xFF2A1210) : locked > 0F ? (blink ? 0xFFFF7A2E : 0xFF4A2417) : low ? (blink ? alarm : ARGB.scaleRGB(alarm, 0.35F))
                : ARGB.scaleRGB(look.light, breath);
        float swarm = FormHud.swarm(reading.partial());
        if (boot >= 1F && silt) swarm(graphics, dialX + 18, y + 18, swarm * Math.clamp((boot - 1F) / 6F, 0F, 1F), time, ARGB.multiplyAlpha(core, light));
        else if (boot >= 1F) FormHud.sprite(graphics, "core", dialX + 12, y + 12, 13, 13, ARGB.multiplyAlpha(core, light));
        FormHud.ring(graphics, dialX + 19, y + FormHud.KNOT_Y, reading.hold(), reading.glow(), look.pale);

        if (flies && boot > 6F) FlightHud.beside(graphics, reading.player(), x, y, false);
        float slots = Math.clamp((boot - 5F) / 1F, 0F, 3F);
        if (silt) Slots.passive(graphics, x, y, narrow, reading.player(), look.style, Math.clamp(boot - 8F, 0F, 1F));
        if (narrow) {
            Slots.row(graphics, x + jolt / 2, y + 2, reading.form(), reading.player(), look.style, true, slots, time);
            if (boot > 3F) {
                String percent = Math.round(share * 100F) + "%";
                graphics.fill(dialX + 18 - Tiny.width(percent) / 2, y + 31, dialX + 21 + Tiny.width(percent) / 2, y + 38, 0xD0101317);
                Tiny.draw(graphics, percent, dialX + 19 - Tiny.width(percent) / 2, y + 32, ARGB.color(light, energy));
            }
            return;
        }
        Slots.row(graphics, x, y + 22, reading.form(), reading.player(), look.style, false, slots, time);

        int plate = x - 1 + jolt / 2;
        FormHud.sprite(graphics, "readout" + look.end, plate, y, 50, 20, ARGB.white(body));
        if (boot > 2F) {
            String count = shortly(reading.amount() * Math.clamp((boot - 2F) / 5F, 0F, 1F), silt ? 100_000F : 1_000_000F);
            String warning = empty ? I18n.get("hud.scultech.no_power") : low && !blink ? I18n.get("hud.scultech.low_power") : null;
            if (warning != null) Tiny.draw(graphics, warning, plate + 25 - Tiny.width(warning) / 2, y + 3, ARGB.color(light, alarm));
            else line(graphics, count, I18n.get("hud.scultech.fe"), plate, y + 2, ARGB.color(light, energy), y + 4);
        }
        if (boot > 4F) {
            if (locked > 0F) {
                String what = I18n.get(vents ? silt ? "hud.scultech.overheated" : "hud.scultech.vents" : "hud.scultech.power_cut");
                Tiny.draw(graphics, what, plate + 25 - Tiny.width(what) / 2, y + 12, ARGB.color(light, blink ? 0xFFB23E : 0x8A4A20));
                int width = Math.round(44F * Math.min(1F, locked / VENTS));
                graphics.fill(plate + 3, y + 18, plate + 3 + width, y + 19, ARGB.color(light, 0xE8742A));
            } else if (silt) { // its heat is on the dial, and a line below the number while there is any
                int shown = Mth.ceil(swarm * 100F);
                Tiny.draw(graphics, I18n.get("hud.scultech.nanobots"), plate + 4, y + 13, ARGB.color(light, OFF));
                line(graphics, Integer.toString(shown), "%", plate, y + 11, ARGB.color(light, swarm <= 0F ? RED : swarm < THIN ? AMBER : look.pale), y + 13);
                if (test >= 1F && heat > 0F) graphics.fill(plate + 3, y + 18, plate + 3 + Math.max(1, Math.round(44F * heat)), y + 19, ARGB.color(light, heat >= 0.8F ? RED : 0xE8742A));
            } else {
                int shown = Math.round(heat * 100F);
                int colour = shown >= 80 ? RED : shown >= 50 ? 0xFFFF9A3C : 0xFFC9BFA3;
                Tiny.draw(graphics, I18n.get("hud.scultech.heat"), plate + 4, y + 13, ARGB.color(light, OFF));
                line(graphics, Integer.toString(shown), "%", plate, y + 11, ARGB.color(light, colour), y + 13);
            }
        }
    }

    /** A number, right-aligned, with its unit in small letters. */
    static void line(GuiGraphicsExtractor graphics, String number, String unit, int plate, int y, int colour, int unitY) {
        Font font = Minecraft.getInstance().font;
        int right = plate + 47 - Tiny.width(unit);
        Tiny.draw(graphics, unit, right, unitY, OFF);
        graphics.text(font, number, right - 1 - font.width(number), y, colour, false);
    }

    /** For the narrow window: from some number on in thousands. */
    private static String shortly(float value, float from) {
        return value < from ? number(value) : number((float) Math.floor(value / 1_000F)) + "K";
    }

    static String number(float value) {
        return String.format(Locale.ROOT, "%,d", Math.round(value));
    }

    /** -1..1, jumps with every step. */
    private static float noise(int step) {
        int h = step * 374761393 + 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 32767.5F - 1F;
    }
}
