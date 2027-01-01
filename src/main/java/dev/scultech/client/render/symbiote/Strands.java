package dev.scultech.client.render.symbiote;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.scultech.client.render.symbiote.SymbioteParts.Canvas;
import java.util.List;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Tendrils and everything else that is long and bends: a chain of square segments, thinner towards the tip. */
final class Strands {
    /**
     * Never changed after it is made: it is drawn later in the frame.
     *
     * @param points root to tip, in the pixels of the pose stack
     * @param root   half the thickness at the root, tip: at the tip
     * @param shine  0..1 brightness of its veins
     * @param bone   it ends in a point of bone
     */
    record Strand(Vector3f[] points, float root, float tip, float shine, boolean bone) {
        Strand(Vector3f[] points, float root, float tip, float shine) {
            this(points, root, tip, shine, true);
        }
    }

    static void submit(Canvas canvas, List<Strand> strands) {
        if (strands.isEmpty()) return;
        PoseStack pose = canvas.pose();
        int light = canvas.light(), colour = canvas.colour(), overlay = canvas.overlay();
        canvas.collector().submitCustomGeometry(pose, SymbioteTypes.STRAND, (last, buffer) -> {
            for (Strand strand : strands) chain(last, buffer, strand, light, overlay, -1);
        });
        canvas.collector().order(1).submitCustomGeometry(pose, SymbioteTypes.STRAND_SHINE, (last, buffer) -> {
            for (Strand strand : strands) {
                if (strand.shine > 0.02F) chain(last, buffer, strand, 0xF000F0, OverlayTexture.NO_OVERLAY, ARGB.color(Math.min(1F, strand.shine), colour));
            }
        });
    }

    /** Bones: they do not shine. */
    static void claws(Canvas canvas, List<Strand> claws) {
        if (claws.isEmpty()) return;
        int light = canvas.light(), overlay = canvas.overlay();
        canvas.collector().submitCustomGeometry(canvas.pose(), SymbioteTypes.CLAW, (last, buffer) -> {
            for (Strand claw : claws) chain(last, buffer, claw, light, overlay, -1);
        });
    }

    /** Three fingers at the end of a line. open: 0 closed to a point .. 1 flat on a wall. thick: of the tentacle */
    static void claw(List<Strand> claws, Vector3f[] line, float open, float thick) {
        for (Vector3f[] finger : fingers(line, open, thick)) claws.add(new Strand(finger, thick * 0.42F, thick * 0.12F, 0F));
    }

    static List<Vector3f[]> fingers(Vector3f[] line, float open, float thick) {
        List<Vector3f[]> fingers = new java.util.ArrayList<>();
        int n = line.length - 1;
        Vector3f tip = line[n], way = new Vector3f(tip).sub(line[n - 1]);
        if (way.lengthSquared() < 1.0E-8F) return fingers;
        way.normalize();
        Vector3f u = (Math.abs(way.y) < 0.9F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0)).cross(way).normalize(), v = new Vector3f(way).cross(u);
        for (int k = 0; k < 3; k++) {
            float angle = 2.0944F * k + 0.5F, wide = 0.35F + 1.15F * open;
            Vector3f side = new Vector3f(u).mul((float) Math.cos(angle)).add(new Vector3f(v).mul((float) Math.sin(angle)));
            Vector3f[] finger = new Vector3f[5];
            for (int i = 0; i < 5; i++) {
                // Out first, then the points turn inwards.
                float s = i / 4F, out = (float) Math.sin(Math.min(1F, s * 1.25F) * 1.5708F) * wide * (1F - 0.35F * Math.max(0F, s - 0.6F) / 0.4F);
                finger[i] = new Vector3f(tip).add(new Vector3f(side).mul(out * thick * 1.7F)).add(new Vector3f(way).mul(thick * (3.4F - 2.2F * open) * s - 0.3F * thick));
            }
            fingers.add(finger);
        }
        return fingers;
    }

    private static void chain(PoseStack.Pose pose, VertexConsumer buffer, Strand strand, int light, int overlay, int colour) {
        Vector3f[] c = strand.points;
        int n = c.length - 1;
        if (n < 1) return;
        Vector3f dir = direction(c, 0, new Vector3f(0, -1, 0));
        Vector3f u = (Math.abs(dir.y) < 0.9F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0)).cross(dir).normalize();
        for (int i = 0; i < n; i++) {
            Vector3f next = direction(c, i, dir);
            new Quaternionf().rotationTo(dir, next).transform(u); // carried along, so the chain never twists
            dir = next;
            Vector3f v = new Vector3f(dir).cross(u);
            float along = (float) i / n, r = strand.root + (strand.tip - strand.root) * along, taper = strand.root + (strand.tip - strand.root) * (i + 0.8F) / n;
            int row = n == 1 ? 3 : Math.min(7, i * 8 / n);
            if (i == n - 1 || row == 7) row = strand.bone ? 7 : 6;
            Vector3f a = c[i], b = new Vector3f(c[i + 1]).add(new Vector3f(dir).mul(i == n - 1 ? 0F : r * 0.5F)); // overlap hides gaps in the bends
            Vector3f[] low = ring(a, u, v, r), high = ring(b, u, v, taper);
            for (int k = 0; k < 4; k++) {
                int m = (k + 1) % 4;
                Vector3f normal = side(u, v, k);
                float u0 = k / 4F, u1 = (k + 1) / 4F, v0 = row / 8F, v1 = (row + 1) / 8F;
                vertex(pose, buffer, low[k], u0, v0, normal, light, overlay, colour);
                vertex(pose, buffer, low[m], u1, v0, normal, light, overlay, colour);
                vertex(pose, buffer, high[m], u1, v1, normal, light, overlay, colour);
                vertex(pose, buffer, high[k], u0, v1, normal, light, overlay, colour);
            }
            cap(pose, buffer, high, dir, row, light, overlay, colour, false);
            cap(pose, buffer, low, new Vector3f(dir).negate(), row, light, overlay, colour, true);
        }
    }

    private static Vector3f direction(Vector3f[] c, int i, Vector3f fallback) {
        Vector3f way = new Vector3f(c[i + 1]).sub(c[i]);
        return way.lengthSquared() < 1.0E-6F ? new Vector3f(fallback) : way.normalize();
    }

    /** Corners at 45, 135, 225 and 315 degrees, so side k faces k * 90 + 90 degrees. */
    private static Vector3f[] ring(Vector3f at, Vector3f u, Vector3f v, float r) {
        Vector3f[] ring = new Vector3f[4];
        for (int k = 0; k < 4; k++) {
            float x = k == 0 || k == 3 ? r : -r, y = k < 2 ? r : -r;
            ring[k] = new Vector3f(at).add(u.x * x + v.x * y, u.y * x + v.y * y, u.z * x + v.z * y);
        }
        return ring;
    }

    private static Vector3f side(Vector3f u, Vector3f v, int k) {
        return switch (k) {
            case 0 -> new Vector3f(v);
            case 1 -> new Vector3f(u).negate();
            case 2 -> new Vector3f(v).negate();
            default -> new Vector3f(u);
        };
    }

    private static void cap(PoseStack.Pose pose, VertexConsumer buffer, Vector3f[] ring, Vector3f normal, int row, int light, int overlay, int colour, boolean back) {
        for (int i = 0; i < 4; i++) {
            int k = back ? 3 - i : i;
            // Only the first pixels of the segment: plain skin.
            vertex(pose, buffer, ring[k], (k == 0 || k == 3 ? 4F : 0F) / 64F, (row * 16 + (k < 2 ? 4F : 0F)) / 128F, normal, light, overlay, colour);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, Vector3f normal, int light, int overlay, int colour) {
        buffer.addVertex(pose, at.x / 16F, at.y / 16F, at.z / 16F).setColor(colour).setUv(u, v).setOverlay(overlay).setLight(light)
                .setNormal(pose, normal.x, normal.y, normal.z);
    }

    /** Cubic curve through space, cut into n segments, drawn only up to reach 0..1. */
    static Vector3f[] curve(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int n, float reach) {
        Vector3f[] points = new Vector3f[n + 1];
        for (int i = 0; i <= n; i++) {
            float s = reach * i / n, r = 1F - s;
            points[i] = new Vector3f(a).mul(r * r * r).add(new Vector3f(b).mul(3F * r * r * s)).add(new Vector3f(c).mul(3F * r * s * s)).add(new Vector3f(d).mul(s * s * s));
        }
        return points;
    }

    private Strands() {}
}
