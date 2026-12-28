package dev.scultech.client.ability;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Lines with a body of flesh, and single glowing faces. Points are relative to the pose. */
final class Strokes {
    interface Width {
        /** @param s 0..1 along the line */
        float at(float s);
    }

    /** For Glow.TYPE. */
    static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f a, int ca, Vector3f b, int cb, Vector3f c, int cc, Vector3f d, int cd) {
        point(pose, buffer, a, ca);
        point(pose, buffer, b, cb);
        point(pose, buffer, c, cc);
        point(pose, buffer, d, cd);
    }

    private static void point(PoseStack.Pose pose, VertexConsumer buffer, Vector3f p, int colour) {
        buffer.addVertex(pose, p.x, p.y, p.z).setColor(colour);
    }

    static int colour(int rgb, float alpha) {
        return Math.clamp(Math.round(alpha * 255), 0, 255) << 24 | rgb & 0xFFFFFF;
    }

    /** Four flat sides, so it belongs in this world. The texture has one side per quarter of its width and one block of length per height. */
    static void flesh(PoseStack.Pose pose, VertexConsumer buffer, Vector3f[] line, Width radius, float flat, int colour, int lightA, int lightB) {
        int n = line.length - 1;
        Vector3f dir = new Vector3f(line[1]).sub(line[0]);
        if (dir.lengthSquared() < 1.0E-10F) return;
        dir.normalize();
        Vector3f u = Math.abs(dir.y) < 0.9F ? new Vector3f(0, 1, 0).cross(dir).normalize() : new Vector3f(1, 0, 0).cross(dir).normalize();
        Vector3f[] before = null;
        float travelled = 0F;
        for (int i = 0; i <= n; i++) {
            Vector3f next = new Vector3f(line[Math.min(i + 1, n)]).sub(line[Math.max(i - 1, 0)]);
            if (next.lengthSquared() > 1.0E-10F) {
                next.normalize();
                new Quaternionf().rotationTo(dir, next).transform(u); // carries the frame along, so it never twists
                dir = next;
            }
            Vector3f v = new Vector3f(dir).cross(u);
            float r = radius.at(i / (float) n);
            Vector3f[] ring = new Vector3f[4];
            for (int k = 0; k < 4; k++) {
                float a = Mth.HALF_PI * k + Mth.PI / 4;
                ring[k] = new Vector3f(u).mul(Mth.cos(a) * r).add(new Vector3f(v).mul(Mth.sin(a) * r * flat)).add(line[i]);
            }
            if (before != null) {
                float length = line[i].distance(line[i - 1]);
                int light = i * 2 < n ? lightA : lightB;
                for (int k = 0; k < 4; k++) {
                    int l = (k + 1) % 4;
                    Vector3f normal = new Vector3f(before[l]).sub(before[k]).cross(new Vector3f(ring[k]).sub(before[k]));
                    if (normal.lengthSquared() < 1.0E-12F) normal.set(0, 1, 0); else normal.normalize();
                    vertex(pose, buffer, before[k], k / 4F, travelled, normal, colour, light);
                    vertex(pose, buffer, before[l], (k + 1) / 4F, travelled, normal, colour, light);
                    vertex(pose, buffer, ring[l], (k + 1) / 4F, travelled + length, normal, colour, light);
                    vertex(pose, buffer, ring[k], k / 4F, travelled + length, normal, colour, light);
                }
                travelled += length;
            }
            before = ring;
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f p, float u, float v, Vector3f normal, int colour, int light) {
        buffer.addVertex(pose, p.x, p.y, p.z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, normal.x, normal.y, normal.z);
    }

    private Strokes() {}
}
