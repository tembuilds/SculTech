package dev.scultech.client.render.silt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.scultech.SculTech;
import dev.scultech.client.ability.CutterDrawing;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;

/**
 * Single nanobots, as small boxes. Only their lights have the colour of the implant: in the first colour, which can be red, they would look like blood
 * when they flow into somebody.
 */
public final class Grains {
    public static final RenderType TYPE = RenderTypes.entityCutoutCull(SculTech.id("textures/entity/silt/grains.png"));
    public static final int SLATE = 0x59646E, LIME = 0xB8FF3C;

    /** 0xRRGGBB of the lights. */
    public static int glow(int painted) {
        return painted == 0 ? LIME : painted & 0xFFFFFF;
    }

    /** No two of them the same. */
    public static int slate(float chance) {
        return shade(SLATE, chance);
    }

    public static int shade(int colour, float chance) {
        float value = 0.72F + 0.5F * chance;
        return Math.min(255, (int) ((colour >> 16 & 255) * value)) << 16 | Math.min(255, (int) ((colour >> 8 & 255) * value)) << 8 | Math.min(255, (int) ((colour & 255) * value));
    }

    /** Draws upright boxes in pixels. Its own shade on every side, since the light of the world would make them flat. */
    public static final class Pen {
        private final PoseStack.Pose pose;
        private final VertexConsumer buffer;
        private final int light;
        /** Of the side at small y, and at great y. */
        private final int low, high;
        private final float up;
        private int colour, at;
        private float u, v;

        /** @param down y points down, as on a player */
        public Pen(PoseStack.Pose pose, VertexConsumer buffer, int light, boolean down) {
            this.pose = pose;
            this.buffer = buffer;
            this.light = light;
            low = down ? 255 : 130;
            high = down ? 130 : 255;
            up = down ? -1F : 1F;
        }

        /** Around a middle. awake: gives light. */
        public void grain(float x, float y, float z, float size, int colour, boolean awake, int seed) {
            grain(x, y, z, size, size, size, colour, awake, seed);
        }

        public void grain(float x, float y, float z, float wide, float high, float deep, int colour, boolean awake, int seed) {
            box(x - wide / 2, y - high / 2, z - deep / 2, x + wide / 2, y + high / 2, z + deep / 2, colour, awake, seed);
        }

        public void box(float x0, float y0, float z0, float x1, float y1, float z1, int colour, boolean awake, int seed) {
            this.colour = colour;
            at = awake ? LightCoordsUtil.FULL_BRIGHT : light;
            u = (awake ? 16 : 0) + (int) (CutterDrawing.hash(seed, 1) * 12);
            v = (int) (CutterDrawing.hash(seed, 2) * 12);
            quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, high);
            quad(x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, low);
            quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 180);
            quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 180);
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 215);
            quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 215);
        }

        private void quad(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, int shade) {
            point(ax, ay, az, 0, 2, shade);
            point(bx, by, bz, 2, 2, shade);
            point(cx, cy, cz, 2, 0, shade);
            point(dx, dy, dz, 0, 0, shade);
        }

        private void point(float x, float y, float z, int du, int dv, int shade) {
            int tone = 0xFF000000 | (colour >> 16 & 255) * shade / 255 << 16 | (colour >> 8 & 255) * shade / 255 << 8 | (colour & 255) * shade / 255;
            buffer.addVertex(pose, x / 16F, y / 16F, z / 16F).setColor(tone).setUv((u + du) / 32F, (v + dv) / 16F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(at).setNormal(pose, 0F, up, 0F);
        }
    }

    private Grains() {}
}
