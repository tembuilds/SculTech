package dev.scultech.client.render.silt;

import dev.scultech.ModConfig;
import dev.scultech.client.ability.CutterDrawing;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.form.SceneType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/** The face closing, from inside: the swarm comes over the rim of the view in single squares, leaves a slit, and then they see through it. */
public final class SiltVisor {
    private static final int ROWS = 26;

    public static void draw(GuiGraphicsExtractor graphics, SceneType scene, float frame, int painted) {
        if (scene == SceneType.SILT_DEPLOY && frame > 26F) {
            // Out of the middle again, faster than it came.
            swarm(graphics, Ease.smooth(Ease.between(frame, 26F, 34.5F)), Ease.between(frame, 35F, 40F), painted, frame);
        } else if (scene == SceneType.SILT_RETRACT && frame < 7F) {
            swarm(graphics, 0.75F * Ease.out(Ease.between(frame, 0F, 2F)), Ease.between(frame, 2F, 7F), painted, frame);
        }
    }

    /** @param shut 0 nothing .. 1 only the slit is left; @param open 0..1, from the middle outwards */
    private static void swarm(GuiGraphicsExtractor graphics, float shut, float open, int painted, float frame) {
        if (shut <= 0F || open >= 1F) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight(), columns = Mth.ceil((float) ROWS * w / h), glow = Grains.glow(painted);
        boolean calm = ModConfig.CLIENT.lessFlashing.getAsBoolean();
        for (int row = 0; row < ROWS; row++) for (int column = 0; column < columns; column++) {
            int seed = row * 131 + column;
            float chance = CutterDrawing.hash(seed, 31);
            // 1 at the rim, 0 in the slit between the lids.
            float x = Math.abs((column + 0.5F) / columns * 2F - 1F), y = Math.abs((row + 0.5F) / ROWS * 2F - 0.94F);
            float far = Math.max(y * 0.9F, (float) Math.sqrt(x * x * 0.62F + y * y * 0.5F));
            float in = Math.clamp((shut * 0.94F - (1F - far) - 0.12F * chance) / 0.14F, 0F, 1F), out = Math.clamp((open * 1.35F - far * 0.95F - 0.3F * chance) / 0.1F, 0F, 1F), size = in * (1F - out);
            if (size <= 0F) continue;
            float x0 = (float) column * w / columns, x1 = (float) (column + 1) * w / columns, y0 = (float) row * h / ROWS, y1 = (float) (row + 1) * h / ROWS, cut = (1F - size) / 2F;
            boolean edge = size < 1F, awake = chance > (edge ? 0.8F : 0.985F) && !(calm && edge);
            int colour = awake ? glow : shade(edge ? 0.75F + 0.4F * chance : 0.24F + 0.16F * CutterDrawing.hash(seed, 32 + (calm ? 0 : (int) (frame / 3F))));
            graphics.fill(Math.round(Mth.lerp(cut, x0, x1)), Math.round(Mth.lerp(cut, y0, y1)), Math.round(Mth.lerp(cut, x1, x0)), Math.round(Mth.lerp(cut, y1, y0)), 0xFF000000 | colour);
        }
    }

    private static int shade(float value) {
        return (int) ((Grains.SLATE >> 16 & 255) * value) << 16 | (int) ((Grains.SLATE >> 8 & 255) * value) << 8 | (int) ((Grains.SLATE & 255) * value);
    }

    private SiltVisor() {}
}
