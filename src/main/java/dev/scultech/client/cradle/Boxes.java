package dev.scultech.client.cradle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Plain textured boxes and faces for custom geometry. Sizes in pixels (1/16 block), one texture pixel per pixel. */
public final class Boxes {
    private static final float P = 1F / 16F;

    /** @param u,v texture offset in pixels, for scrolling and variety */
    public static void box(PoseStack.Pose pose, VertexConsumer out, float x0, float y0, float z0, float x1, float y1, float z1, float u, float v, int argb, int light) {
        sides(pose, out, x0, y0, z0, x1, y1, z1, u, v, argb, light);
        float w = x1 - x0, d = z1 - z0;
        quad(pose, out, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, u, v, w, d, 0, 1, 0, argb, light);
        quad(pose, out, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u, v, w, d, 0, -1, 0, argb, light);
    }

    /** Only the four upright faces. */
    public static void sides(PoseStack.Pose pose, VertexConsumer out, float x0, float y0, float z0, float x1, float y1, float z1, float u, float v, int argb, int light) {
        float w = x1 - x0, h = y1 - y0, d = z1 - z0;
        quad(pose, out, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u, v, w, h, 0, 0, 1, argb, light);
        quad(pose, out, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u + 5, v, w, h, 0, 0, -1, argb, light);
        quad(pose, out, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u + 9, v, d, h, 1, 0, 0, argb, light);
        quad(pose, out, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u + 13, v, d, h, -1, 0, 0, argb, light);
    }

    /** Corners counterclockwise seen from outside, starting at the lower left. */
    public static void quad(PoseStack.Pose pose, VertexConsumer out, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
            float dx, float dy, float dz, float u, float v, float w, float h, float nx, float ny, float nz, int argb, int light) {
        float u0 = u * P, v0 = v * P, u1 = (u + w) * P, v1 = (v + h) * P;
        vertex(pose, out, ax, ay, az, u0, v1, nx, ny, nz, argb, light);
        vertex(pose, out, bx, by, bz, u1, v1, nx, ny, nz, argb, light);
        vertex(pose, out, cx, cy, cz, u1, v0, nx, ny, nz, argb, light);
        vertex(pose, out, dx, dy, dz, u0, v0, nx, ny, nz, argb, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v, float nx, float ny, float nz, int argb, int light) {
        out.addVertex(pose, x * P, y * P, z * P).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private Boxes() {}
}
