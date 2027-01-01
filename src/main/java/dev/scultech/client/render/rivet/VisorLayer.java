package dev.scultech.client.render.rivet;

import dev.scultech.ModConfig;
import dev.scultech.client.render.scultech.ScultechVisor;
import dev.scultech.client.render.silt.SiltVisor;
import dev.scultech.client.render.starling.StarlingVisor;
import dev.scultech.form.FormType;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;

/** The helmet from inside: closes to a slit, goes black, then wakes up. First person only. */
public final class VisorLayer {
    private static final int BLACK = 0x07080A, METAL = 0x23272D, AMBER = 0xFFB23E;

    public static void draw(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !minecraft.options.getCameraType().isFirstPerson()) return;
        Scene scene = ModAttachments.form(player).scene().orElse(null);
        if (scene == null) return;
        float frame = scene.frame(player.level().getGameTime(), graphics.partialTicks());
        FormType suit = scene.type().suit();
        if (suit == null) return; // a symbiote closes over the eyes in a way of its own, see SymbioteScreen
        switch (suit) {
            case RIVET -> rivet(graphics, scene.type(), frame);
            case STARLING -> StarlingVisor.draw(graphics, scene.type(), frame, ModAttachments.form(player).colours().glow());
            case SILT -> SiltVisor.draw(graphics, scene.type(), frame, ModAttachments.form(player).colours().glow());
            case SCULTECH -> ScultechVisor.draw(graphics, scene.type(), frame, ModAttachments.form(player).colours().glow());
            default -> {}
        }
    }

    private static void rivet(GuiGraphicsExtractor graphics, SceneType scene, float frame) {
        if (scene == SceneType.RIVET_DRESS && frame > 96F) dress(graphics, frame);
        else if (scene == SceneType.RIVET_UNDRESS && frame < 16F) undress(graphics, frame);
        else if (scene == SceneType.RIVET_UNFOLD && frame > 17F) unfold(graphics, frame);
    }

    /** Out of the pack: only the rim of the helmet, down and gone again. */
    private static void unfold(GuiGraphicsExtractor graphics, float frame) {
        slit(graphics, Ease.in(Ease.between(frame, 17F, 20F)) * (1F - Ease.smooth(Ease.between(frame, 20.5F, 24F))), 0F);
    }

    private static void dress(GuiGraphicsExtractor graphics, float frame) {
        // The rim of the helmet comes down over the eyes, then the visor shuts, bounces and stays.
        float rim = Ease.smooth(Ease.between(frame, 98F, 102F));
        float shut = Ease.in(Ease.between(frame, 105F, 108F)) * (1F - Ease.smooth(Ease.between(frame, 113F, 117F)));
        slit(graphics, rim * (1F - Ease.smooth(Ease.between(frame, 114F, 118F))), shut);
        if (frame < 108F) return;
        float dark = frame < 112F ? 1F : 1F - Ease.out(Ease.between(frame, 112F, 116F));
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), argb(dark, 0x000000));
        if (frame < 112F) return;
        // The lamps wake: a warm line from the middle outwards, then a sweep down the glass.
        boolean soft = ModConfig.CLIENT.lessFlashing.getAsBoolean();
        float fade = 1F - Ease.between(frame, 115F, 118.5F), wide = Ease.out(Ease.between(frame, 112F, 114.5F));
        int middle = graphics.guiHeight() / 2, half = (int) (graphics.guiWidth() * 0.5F * wide), centre = graphics.guiWidth() / 2;
        float strength = (soft ? 0.25F : 0.85F) * fade;
        graphics.fill(centre - half, middle - 1, centre + half, middle + 1, argb(strength, 0xFFE08A));
        graphics.fillGradient(centre - half, middle - 14, centre + half, middle - 1, argb(0F, AMBER), argb(strength * 0.5F, AMBER));
        graphics.fillGradient(centre - half, middle + 1, centre + half, middle + 14, argb(strength * 0.5F, AMBER), argb(0F, AMBER));
        int sweep = (int) (graphics.guiHeight() * Ease.between(frame, 114F, 119F));
        graphics.fillGradient(0, sweep - 30, graphics.guiWidth(), sweep, argb(0F, AMBER), argb((soft ? 0.05F : 0.16F) * (1F - Ease.between(frame, 117F, 119F)), AMBER));
    }

    /** The other way round: glow gone, visor up, helmet lifted off. */
    private static void undress(GuiGraphicsExtractor graphics, float frame) {
        slit(graphics, Ease.out(Ease.between(frame, 0F, 2F)) * (1F - Ease.smooth(Ease.between(frame, 10F, 15F))), 0F);
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), argb(0.35F * Ease.between(frame, 0F, 3F) * (1F - Ease.between(frame, 3F, 6F)), 0x000000));
    }

    /** @param rim 0 nothing .. 1 a slit as wide as the visor; @param shut 1 = the slit is closed too */
    private static void slit(GuiGraphicsExtractor graphics, float rim, float shut) {
        if (rim <= 0F && shut <= 0F) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        float open = 1F - Math.max(shut, 0F);
        int top = (int) (h * 0.27F * rim + h * 0.23F * rim * (1F - open)), bottom = h - (int) (h * 0.33F * rim + h * 0.17F * rim * (1F - open));
        int side = (int) (w * 0.10F * rim);
        int black = argb(1F, BLACK), metal = argb(1F, METAL), light = argb(1F, 0x343A42);
        graphics.fill(0, 0, w, top, black);
        graphics.fill(0, bottom, w, h, black);
        graphics.fill(0, top, side, bottom, black);
        graphics.fill(w - side, top, w, bottom, black);
        if (bottom <= top) return;
        // The thickness of the plate around the opening, with cut corners.
        int edge = Math.max(2, h / 60);
        graphics.fill(side, top, w - side, top + edge, metal);
        graphics.fill(side, bottom - edge, w - side, bottom, light);
        graphics.fill(side, top, side + edge, bottom, metal);
        graphics.fill(w - side - edge, top, w - side, bottom, metal);
        for (int i = 0; i < 6 && rim > 0.5F; i++) {
            int c = (6 - i) * edge;
            graphics.fill(side + edge, top + edge + i * edge, side + edge + c, top + edge + (i + 1) * edge, black);
            graphics.fill(w - side - edge - c, top + edge + i * edge, w - side - edge, top + edge + (i + 1) * edge, black);
        }
        graphics.fillGradient(side + edge, top + edge, w - side - edge, top + edge * 5, argb(0.6F, 0), argb(0F, 0));
    }

    private static int argb(float alpha, int rgb) {
        return Math.clamp((int) (alpha * 255F), 0, 255) << 24 | rgb;
    }

    private VisorLayer() {}
}
