package dev.scultech.client.hud;

import dev.scultech.SculTech;
import dev.scultech.client.hud.FormHud.Reading;
import dev.scultech.client.render.ThreatSense;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** No numbers, a body: a heart with an eye, and a vein that is as full and as thick as the thing is fed. Hidden, only a knot under the skin is left. */
final class VeinPanel {
    private static final Identifier CORNERS = SculTech.id("textures/gui/symbiote_veins.png"), EYE = SculTech.id("hud/eye"), HEART = SculTech.id("hud/heart"),
            SEED = SculTech.id("hud/seed"), RING = SculTech.id("hud/hold_vein");
    private static final int DARK = 0xFF05090C, SKIN = 0xFF1B3A40, DRY = 0xFF16282C, BONE = 0xFFC9BFA3;
    private static final int HEART_SIZE = 30, RING_SIZE = 34;

    private VeinPanel() {}

    /** Two knocks per beat, 0..1. */
    static float beat(float phase) {
        float at = Mth.frac(phase);
        return Math.max(knock(at, 0.08F), 0.6F * knock(at, 0.34F));
    }

    private static float knock(float at, float middle) {
        float off = Math.abs(at - middle) / (at < middle ? 0.08F : 0.2F);
        return off >= 1F ? 0F : (1F - off) * (1F - off) * (1F + 2F * off);
    }

    static void draw(GuiGraphicsExtractor graphics, int x, int y, boolean narrow, Reading reading, int colour, float grown, float phase) {
        boolean calm = FormHud.calm();
        float share = reading.share(), time = reading.time(), beat = beat(phase) * (calm ? 0.5F : 1F);
        int middleX = x + (narrow ? FormHud.NARROW : FormHud.WIDTH) - 19, middleY = y + FormHud.KNOT_Y;
        // Starving it goes pale.
        int glow = ARGB.srgbLerp(Math.clamp((0.2F - share) * 4F, 0F, 0.7F), colour, 0xFF9FA79A);
        float hurt = reading.player().hurtTime / 10F;

        if (grown < 0.35F) seed(graphics, middleX, middleY, glow, (0.25F + 0.75F * share) * (0.45F + 0.55F * beat), 1F - grown / 0.35F);
        if (grown > 0.1F) {
            if (!narrow) vein(graphics, x, y + 10, middleX - 5 - x, share, Math.clamp((grown - 0.4F) / 0.6F, 0F, 1F), phase, time, hurt, glow, calm);
            else gauge(graphics, middleX, middleY, share, glow, grown * (0.6F + 0.4F * beat));
            heart(graphics, middleX, middleY, reading, share, Math.clamp((grown - 0.1F) / 0.4F, 0F, 1F), beat, time, hurt, glow);
            Slots.Style style = new Slots.Style(SculTech.id("hud/slot_flesh"), ARGB.srgbLerp(0.12F, colour, 0xFFFFFFFF), 0xFFFFFFFF, BONE, 0);
            Slots.row(graphics, x, y + (narrow ? 2 : 22), reading.form(), reading.player(), style, narrow, Math.max(0F, grown * 4F - 1F), time);
        }
        if (reading.hold() > 0F) {
            float alpha = reading.glow() > 0F ? reading.glow() : 1F;
            int at = Math.clamp(Math.round(reading.hold() * 20F), 0, 20);
            for (int frame : new int[] {0, at}) {
                graphics.blitSprite(GuiPipeline.TEXTURED, RING, RING_SIZE * 21, RING_SIZE, frame * RING_SIZE, 0, middleX - 17, middleY - 17, RING_SIZE, RING_SIZE,
                        frame == 0 ? ARGB.white(alpha) : ARGB.color(alpha, reading.glow() > 0F ? 0xFFFFFF : colour));
            }
        }
    }

    /** Without room for the vein its blood runs around the heart. */
    private static void gauge(GuiGraphicsExtractor graphics, int x, int y, float share, int glow, float light) {
        for (int frame : new int[] {0, Mth.ceil(share * 20F)}) {
            graphics.blitSprite(GuiPipeline.TEXTURED, RING, RING_SIZE * 21, RING_SIZE, frame * RING_SIZE, 0, x - 17, y - 17, RING_SIZE, RING_SIZE,
                    frame == 0 ? ARGB.white(0.8F * light) : ARGB.color(light, glow));
        }
    }

    private static void seed(GuiGraphicsExtractor graphics, int x, int y, int glow, float light, float alpha) {
        graphics.blitSprite(GuiPipeline.TEXTURED, SEED, 13, 26, 0, 0, x - 6, y - 6, 13, 13, ARGB.white(0.75F * alpha));
        graphics.blitSprite(GuiPipeline.TEXTURED, SEED, 13, 26, 0, 13, x - 6, y - 6, 13, 13, ARGB.color(light * alpha, glow));
    }

    private static void heart(GuiGraphicsExtractor graphics, int x, int y, Reading reading, float share, float size, float beat, float time, float hurt, int glow) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size, size);
        int frame = hurt > 0.5F ? 0 : beat > 0.62F ? 2 : beat > 0.2F ? 1 : 0, half = HEART_SIZE / 2;
        graphics.blitSprite(GuiPipeline.TEXTURED, HEART, HEART_SIZE * 3, HEART_SIZE * 2, frame * HEART_SIZE, 0, -half, -half, HEART_SIZE, HEART_SIZE, -1);
        graphics.blitSprite(GuiPipeline.TEXTURED, HEART, HEART_SIZE * 3, HEART_SIZE * 2, frame * HEART_SIZE, HEART_SIZE, -half, -half, HEART_SIZE, HEART_SIZE,
                ARGB.color((0.2F + 0.8F * Math.min(1F, share * 2F)) * (0.3F + 0.7F * beat), glow));
        // It looks where the danger is, blinks now and then, and squints when it is hungry or hurt.
        float blink = time % 97F;
        int open = blink < 2F || reading.amount() <= 0F ? 0 : hurt > 0F || blink < 4F || share < 0.1F ? 1 : share < 0.25F ? 2 : 3;
        int look = Math.round(-2F * ThreatSense.toLeft(reading.player()));
        graphics.blitSprite(GuiPipeline.TEXTURED, EYE, 60, 18, open * 15, 0, look - 8, -5, 15, 9, -1);
        graphics.blitSprite(GuiPipeline.TEXTURED, EYE, 60, 18, open * 15, 9, look - 8, -5, 15, 9,
                ARGB.color(0.75F + 0.25F * beat, ARGB.srgbLerp(0.35F + 0.3F * beat, glow, 0xFFFFFFFF)));
        graphics.pose().popMatrix();
    }

    /** From the heart to the left, column by column. Blood reaches as far as it is fed; beyond that it is dried up. */
    private static void vein(GuiGraphicsExtractor graphics, int x, int y, int length, float share, float grown, float phase, float time, float hurt, int glow, boolean calm) {
        float front = Mth.frac(phase) * 1.7F - 0.25F, trembling = share < 0.25F && !calm ? 0.5F : 0F;
        int reach = Math.round(length * Math.min(1F, grown * 1.15F));
        for (int pass = 0; pass < 2; pass++) { // the outline first, so that no column covers its neighbour
            for (int i = 0; i < reach; i++) {
                float along = (float) i / length, taper = 1F - 0.62F * along * along;
                float bulge = (float) Math.exp(-Math.pow((along - front) * 7F, 2)) * (calm ? 0.5F : 1F);
                boolean fed = along <= share;
                float thick = Math.max(1F, (fed ? 1.2F + 3.6F * share : 1F) * taper + (fed ? bulge * (1F + 1.6F * share) : 0F));
                if (reach - i < 6) thick = Math.min(thick, (reach - i) / 3F + 0.7F);
                float middle = y + 2.3F * Mth.sin(i * 0.15F + time * 0.045F) * (0.35F + along) + Mth.sin(i * 0.41F - time * 0.07F) * 0.8F
                        + hurt * 3F * Mth.sin(i * 0.55F + time * 2.1F) * along + trembling * Mth.sin(i * 0.9F + time * 1.9F)
                        + Math.max(0F, 11F - i) * 0.45F; // dives into the heart
                int top = Math.round(middle - thick / 2F), bottom = Math.max(top + 1, Math.round(middle + thick / 2F)), at = x + length - 1 - i;
                if (pass == 0) {
                    graphics.fill(at, top - 1, at + 1, bottom + 1, DARK);
                    if (i % 11 == 6 && i > 4) twig(graphics, at, i % 2 == 0 ? top - 1 : bottom, i % 2 == 0 ? -1 : 1, i, fed ? 0.4F + share : 0.3F, fed ? SKIN : DARK, time);
                } else if (!fed) {
                    graphics.fill(at, top, at + 1, bottom, i % 7 == 3 ? DARK : DRY);
                } else {
                    float edge = Math.min(1F, (share - along) * length / 4F); // the end of the blood fades
                    int blood = ARGB.srgbLerp(Math.min(1F, 0.42F + 0.58F * bulge + 0.1F * Mth.sin(i * 0.6F)) * edge, SKIN, glow);
                    graphics.fill(at, top, at + 1, bottom, blood);
                    if (bottom - top > 1) graphics.fill(at, top, at + 1, top + 1, ARGB.srgbLerp(0.2F + 0.5F * bulge, blood, 0xFFFFFFFF));
                    if (bottom - top > 3) graphics.fill(at, bottom - 1, at + 1, bottom, ARGB.srgbLerp(0.45F, blood, DARK));
                }
            }
        }
    }

    /** A fine side shoot. */
    private static void twig(GuiGraphicsExtractor graphics, int x, int y, int way, int seed, float size, int colour, float time) {
        int length = Math.round((3 + seed % 4) * size);
        for (int i = 0; i < length; i++) {
            int bend = -Math.round(i * 0.6F + 0.7F * Mth.sin(i + seed + time * 0.06F));
            graphics.fill(x + bend, y + i * way, x + bend + 1, y + i * way + 1, ARGB.color(1F - 0.5F * i / Math.max(1, length), colour));
        }
    }

    /** Same picture as in the scenes of the symbiote: eight stages of growth, below them their light. */
    static void corners(GuiGraphicsExtractor graphics, float reach, int colour, float beat) {
        int width = graphics.guiWidth(), height = graphics.guiHeight(), texels = 128, stages = 8;
        boolean calm = FormHud.calm();
        for (int i = 0; i < 4; i++) {
            boolean right = (i & 1) == 1, low = i > 1;
            float mine = Math.min(0.99F, reach * new float[] {1F, 0.84F, 0.9F, 1.05F}[i]) * stages;
            int size = Math.round(height * new float[] {0.7F, 0.62F, 0.66F, 0.74F}[i]), x = right ? width - size : 0, y = low ? height - size : 0;
            for (int stage = Mth.floor(mine) - 1; stage <= Mth.floor(mine); stage++) {
                if (stage < 0) continue;
                float alpha = stage < mine - 1F ? 1F : mine - stage;
                float u = stage * texels + (right ? texels : 0), v = low ? texels : 0;
                int across = right ? -texels : texels, down = low ? -texels : texels;
                graphics.blit(GuiPipeline.TEXTURED, CORNERS, x, y, u, v, size, size, across, down, stages * texels, 2 * texels, ARGB.white(0.9F * alpha));
                float light = calm ? 0.45F : 0.3F + 0.7F * beat;
                graphics.blit(GuiPipeline.TEXTURED, CORNERS, x, y, u, v + texels, size, size, across, down, stages * texels, 2 * texels, ARGB.color(alpha * light, colour));
            }
        }
    }
}
