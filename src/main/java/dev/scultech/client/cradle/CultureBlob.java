package dev.scultech.client.cradle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.scultech.SculTech;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * Not CultureModel, which is what flies through the room: its feelers reach half a block out, straight through the glass.
 * The culture itself: a wet lump that wells up and down, threads that hold on to the glass, and an uneven cluster of eyes,
 * three on its left and one on its right. Drawn around the origin, looking towards +z, sizes in pixels.
 */
final class CultureBlob {
    private static final Identifier SKIN = SculTech.id("textures/entity/culture_skin.png");
    private static final Identifier GLOW = SculTech.id("textures/entity/culture_glow.png");
    private static final Identifier EYE = SculTech.id("textures/entity/culture_eye.png");

    /** Lumps around the middle: place and half size, for a body of radius 1. */
    private static final float[][] LUMPS = {
            {0, 0, 0, 0.60F}, {-0.50F, 0.30F, 0.10F, 0.36F}, {0.52F, 0.10F, 0.02F, 0.38F}, {0.08F, 0.62F, -0.06F, 0.36F}, {-0.16F, -0.62F, 0.05F, 0.38F},
            {0.32F, -0.44F, 0.30F, 0.32F}, {-0.30F, 0.05F, -0.52F, 0.38F}, {0.32F, 0.36F, -0.42F, 0.36F}, {-0.46F, -0.28F, 0.34F, 0.32F},
            {0.42F, 0.48F, 0.26F, 0.27F}, {-0.30F, 0.62F, 0.22F, 0.24F}, {0.66F, -0.30F, -0.20F, 0.25F}, {-0.74F, -0.02F, -0.16F, 0.24F},
            {0.10F, -0.86F, -0.10F, 0.22F}, {0.04F, 0.10F, 0.52F, 0.42F}};
    /** x, y, size, stage at which it opens. */
    private static final float[][] EYES = {{0.36F, 0.22F, 0.36F, 1}, {-0.34F, 0.12F, 0.32F, 2}, {0.52F, -0.16F, 0.24F, 3}, {0.16F, 0.50F, 0.20F, 4}};

    /**
     * @param size  0..1 grown
     * @param press 0..1 flattened against the glass at z = 5
     * @param lookX where it looks relative to its body, -1..1
     */
    record Look(float size, float press, float flinch, float lookX, float lookY, float pulse, float time, int seed, int colour) {}

    static void submit(Look look, PoseStack stack, SubmitNodeCollector collector, int light) {
        if (look.size <= 0F) return;
        collector.submitCustomGeometry(stack, RenderTypes.entityCutout(SKIN), (pose, out) -> {
            body(look, pose, out, 0F, -1, light);
            threads(look, pose, out, light);
        });
        float beat = beat(look);
        int glow = ARGB.color(Math.min(1F, 0.16F + 0.55F * beat + 0.5F * look.pulse), look.colour);
        collector.submitCustomGeometry(stack, RenderTypes.entityTranslucentEmissive(GLOW), (pose, out) -> body(look, pose, out, 0.03F, glow, LightCoordsUtil.FULL_BRIGHT));
        collector.submitCustomGeometry(stack, RenderTypes.entityTranslucentEmissive(EYE), (pose, out) -> eyes(look, pose, out));
    }

    private static float radius(Look look) {
        return 1.1F + 3.1F * (float) Math.sqrt(look.size) * look.size + 0.5F * look.size + look.pulse * 0.35F;
    }

    /** Breathing, plus a slow heartbeat: two quick swells, then a rest. */
    private static float swell(Look look) {
        return 1F + Mth.sin(look.time * 0.07F) * 0.03F + beat(look) * 0.05F - look.flinch * 0.22F;
    }

    static float beat(Look look) {
        float beat = look.time % 44F;
        return beat < 5F ? Mth.sin(beat / 5F * Mth.PI) : beat > 8F && beat < 13F ? Mth.sin((beat - 8F) / 5F * Mth.PI) * 0.6F : 0F;
    }

    private static void body(Look look, PoseStack.Pose pose, VertexConsumer out, float bigger, int argb, int light) {
        float r = radius(look) * swell(look);
        float wide = 1F + 0.16F * look.press, deep = 1F - 0.42F * look.press;
        float z = middle(look, r * deep);
        for (int i = 0; i < LUMPS.length; i++) {
            float[] l = LUMPS[i];
            if (i > 4 + look.size * 11F) break;
            float t = look.time * 0.05F + i * 1.7F + look.seed;
            float h = l[3] * r * (1F + 0.10F * Mth.sin(t * 1.3F));
            float x = (l[0] + 0.05F * Mth.sin(t)) * r * wide, y = (l[1] + 0.05F * Mth.cos(t * 0.8F)) * r * wide;
            float cz = Math.min(z + l[2] * r * deep, 4.9F - h * deep);
            float hw = h * wide + bigger, hd = h * deep + bigger;
            Boxes.box(pose, out, x - hw, y - hw, cz - hd, x + hw, y + hw, cz + hd, i * 3, i * 5, argb, light);
        }
    }

    private static float middle(Look look, float depth) {
        return look.press * Math.max(0F, 4.9F - depth * 1.05F);
    }

    /** Threads from the body to the glass and down into the ichor. */
    private static void threads(Look look, PoseStack.Pose pose, VertexConsumer out, int light) {
        float r = radius(look) * swell(look), bodyZ = middle(look, r * (1F - 0.42F * look.press));
        int count = Math.round(look.size * 9F);
        for (int i = 0; i < count; i++) {
            float angle = i * 2.4F + look.seed;
            boolean down = i % 3 == 2;
            float endX = down ? Mth.cos(angle) * 2.5F : Mth.cos(angle) * 4.7F, endZ = down ? Mth.sin(angle) * 2.5F : Mth.sin(angle) * 4.7F;
            float endY = down ? -8.5F : -1F + 5F * Mth.sin(i * 1.9F);
            int joints = 6;
            for (int j = 1; j <= joints; j++) {
                float t = (j + 0.0F) / joints;
                float sway = Mth.sin(look.time * 0.09F + i + t * 4F) * 0.5F * Mth.sin(t * Mth.PI) * (1F + look.flinch * 2F);
                float x = endX * t + sway, y = endY * t - Mth.sin(t * Mth.PI) * 1.2F + sway * 0.5F, z = Mth.lerp(t, bodyZ, endZ);
                if (x * x + y * y + (z - bodyZ) * (z - bodyZ) < r * r * 0.4F) continue;
                float h = Mth.lerp(t, 0.62F, 0.28F) * (0.6F + 0.4F * look.size) + (j == joints && !down ? 0.25F : 0F);
                Boxes.box(pose, out, x - h, y - h * 1.4F, z - h, x + h, y + h * 1.4F, z + h, i * 2 + j, j * 3, -1, light);
            }
        }
    }

    private static void eyes(Look look, PoseStack.Pose pose, VertexConsumer out) {
        float r = radius(look) * swell(look);
        float deep = 1F - 0.42F * look.press;
        float z = Math.min(middle(look, r * deep) + r * deep * 0.98F, 4.93F) + 0.03F;
        for (int i = 0; i < EYES.length; i++) {
            float[] e = EYES[i];
            float open = Math.clamp(look.size * 4F - e[3] + 0.6F, 0F, 1F);
            // Each eye blinks when it wants to.
            float blink = (look.time + i * 37 + look.seed * 11) % (90 + i * 23);
            if (blink < 5F) open *= Math.abs(blink - 2.5F) / 2.5F;
            open *= 1F - look.flinch * 0.75F;
            if (open < 0.05F) continue;
            float half = e[2] * r * 0.62F;
            float x = e[0] * r + look.lookX * r * 0.22F, y = e[1] * r + look.lookY * r * 0.25F;
            float tall = half * open;
            int colour = ARGB.color(255, ARGB.srgbLerp(0.15F + 0.6F * look.pulse, 0xFF000000 | look.colour, -1));
            // The texture is one eye of 8 x 8 pixels, squeezed as it closes.
            Boxes.quad(pose, out, x - half, y - tall, z, x + half, y - tall, z, x + half, y + tall, z, x - half, y + tall, z, 0, 0, 16, 16, 0, 0, 1, colour,
                    LightCoordsUtil.FULL_BRIGHT);
        }
    }

    private CultureBlob() {}
}
