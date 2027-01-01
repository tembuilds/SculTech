package dev.scultech.client.render.scultech;

import dev.scultech.ModConfig;
import dev.scultech.client.ability.CutterDrawing;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.form.Genome;
import dev.scultech.form.SceneType;
import dev.scultech.silt.SculTechItem;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;

/** The helmet closing, from inside: sculk grows in from the left while plates come from the right, they meet in the middle, and the line between them lights up and opens. */
public final class ScultechVisor {
    private static final int ROWS = 22;
    private static final int[] FLESH = {0x05090C, 0x0A1418, 0x0F2025}, IRON = {0x23272D, 0x343A42, 0x474F59};

    public static void draw(GuiGraphicsExtractor graphics, SceneType scene, float frame, int painted) {
        if (scene == SceneType.SCULTECH_DEPLOY && frame > 34F) {
            halves(graphics, Ease.smooth(Ease.between(frame, 34F, SceneType.FUSED - 1F)) * (1F - Ease.smooth(Ease.between(frame, SceneType.FUSED, scene.length))),
                    Ease.between(frame, SceneType.FUSED - 2F, SceneType.FUSED) * (1F - Ease.between(frame, SceneType.FUSED, scene.length)), painted);
        } else if (scene == SceneType.SCULTECH_RETRACT && frame < 8F) {
            halves(graphics, 0.8F * Ease.out(Ease.between(frame, 0F, 2F)) * (1F - Ease.smooth(Ease.between(frame, 2F, 8F))), 0F, painted);
        }
    }

    /** @param shut 0 nothing .. 1 they touch; @param flash 0..1, of the line between them */
    private static void halves(GuiGraphicsExtractor graphics, float shut, float flash, int painted) {
        if (shut <= 0F) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight(), middle = w / 2, unit = Math.max(2, h / ROWS / 2), amber = painted == 0 ? SculTechItem.AMBER : painted;
        for (int row = 0; row < ROWS; row++) {
            int y0 = row * h / ROWS, y1 = (row + 1) * h / ROWS, torn = Math.round(ScultechShape.seam(row / 2F, false) * 2F) * unit;
            // Tongues of it run ahead, plates come in threes. Both end at the torn line.
            float tongue = Math.clamp(shut * 1.25F - 0.25F * CutterDrawing.hash(row, 41), 0F, 1F), plate = Math.clamp(shut * 1.2F - 0.1F * (row / 3 % 3), 0F, 1F);
            int left = Math.round((middle + torn) * tongue), right = w - Math.round((w - middle - torn) * plate);
            graphics.fill(0, y0, left, y1, 0xFF000000 | FLESH[(int) (2.99F * CutterDrawing.hash(row, 42))]);
            graphics.fill(left - unit, y0, left, y1, 0xFF000000 | Genome.DEFAULT_COLOUR);
            if (row % 4 == 1) graphics.fill(left - unit * 7, y0 + unit / 2, left - unit, y0 + unit / 2 + Math.max(1, unit / 2), 0xFF14808A);
            graphics.fill(right, y0, w, y1, 0xFF000000 | IRON[row % 3 == 0 ? 2 : row % 3 == 1 ? 1 : 0]);
            graphics.fill(right, y0, right + unit, y1, 0xFF101216);
            if (row % 5 == 2) graphics.fill(right + unit, y0 + unit / 2, right + unit * 9, y0 + unit / 2 + Math.max(1, unit / 2), 0xFF000000 | amber);
            float bright = flash * (ModConfig.CLIENT.lessFlashing.getAsBoolean() ? 0.3F : 0.9F);
            if (bright > 0.02F) graphics.fill(left - unit, y0, left + unit, y1, ARGB.color(bright, 0xFFFFFF));
        }
    }

    private ScultechVisor() {}
}
