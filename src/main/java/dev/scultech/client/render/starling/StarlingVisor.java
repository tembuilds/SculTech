package dev.scultech.client.render.starling;

import dev.scultech.ModConfig;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.form.SceneType;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The helmet from inside. Not a slit and no darkness as in the Rivet: two pale wings close in from the sides, light runs along their edge, and they are gone. */
public final class StarlingVisor {
    private static final int SHELL = 0xD3CFDD, SHADE = 0x9D97AD, FRAME = 0x20202A, LIGHT = 0xB79CFF;
    private static final int STEPS = 9;

    public static void draw(GuiGraphicsExtractor graphics, SceneType scene, float frame, int tint) {
        int light = tint == 0 ? LIGHT : tint & 0xFFFFFF;
        float lock = scene.lock(dev.scultech.form.BodyPart.HEAD);
        if (scene.kind == SceneType.Kind.ON && frame > lock - 3F) {
            wings(graphics, Ease.in(Ease.between(frame, lock - 3F, lock)) * (1F - Ease.smooth(Ease.between(frame, lock + 1F, lock + 4.5F))), light, Ease.between(frame, lock - 1F, lock));
            glint(graphics, Ease.between(frame, lock, lock + 5F), light);
        } else if (scene == SceneType.STARLING_LEAVE && frame < 5F) {
            wings(graphics, Ease.out(Ease.between(frame, 0F, 1.5F)) * (1F - Ease.in(Ease.between(frame, 2F, 5F))), light, 0.3F);
        }
    }

    /** From both sides, in steps like feathers, widest at the height of the eyes. */
    private static void wings(GuiGraphicsExtractor graphics, float in, int light, float glow) {
        if (in <= 0F) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight(), edge = Math.max(2, h / 90);
        for (int i = 0; i < STEPS; i++) {
            int top = h * i / STEPS, bottom = h * (i + 1) / STEPS;
            float reach = 0.25F - 0.045F * Math.abs(i - 3.5F);
            int wide = (int) (w * reach * in);
            if (wide <= edge * 3) continue;
            for (int side = 0; side < 2; side++) {
                fill(graphics, side, w, 0, wide, top, bottom, 1F, FRAME);
                fill(graphics, side, w, 0, wide - edge * 3, top, bottom - edge, 1F, i % 2 == 0 ? SHELL : 0xBCB7C9);
                fill(graphics, side, w, 0, wide - edge * 3, bottom - edge * 2, bottom - edge, 1F, SHADE);
                fill(graphics, side, w, wide - edge, wide, top, bottom, glow, light);
            }
        }
    }

    private static void fill(GuiGraphicsExtractor graphics, int side, int w, int from, int to, int top, int bottom, float alpha, int colour) {
        if (to > from) graphics.fill(side == 0 ? from : w - to, top, side == 0 ? to : w - from, bottom, argb(alpha, colour));
    }

    /** Short lines that run outwards from the middle and stay at the rim for a moment. */
    private static void glint(GuiGraphicsExtractor graphics, float t, int light) {
        if (t <= 0F || t >= 1F) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight(), thick = Math.max(1, h / 180);
        float out = Ease.out(t), alpha = (ModConfig.CLIENT.lessFlashing.getAsBoolean() ? 0.35F : 0.9F) * (1F - Ease.in(t));
        int from = (int) (w * 0.5F * out * 0.8F), to = from + (int) (w * 0.13F), middle = (int) (h * 0.42F);
        for (int i = 0; i < 6; i++) { // each piece a step lower towards the middle, like the slit of the visor from outside
            int a = from + (to - from) * i / 6, b = from + (to - from) * (i + 1) / 6, y = middle + (5 - i) * thick * 2;
            graphics.fill(w / 2 + a, y, w / 2 + b, y + thick * 2, argb(alpha, light));
            graphics.fill(w / 2 - b, y, w / 2 - a, y + thick * 2, argb(alpha, light));
        }
    }

    private static int argb(float alpha, int rgb) {
        return Math.clamp((int) (alpha * 255F), 0, 255) << 24 | rgb;
    }

    private StarlingVisor() {}
}
