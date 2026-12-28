package dev.scultech.client.render.silt;

import dev.scultech.client.ability.CutterDrawing;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** What a boost leaves in the air: no flames but nanobots that stay behind, drift apart and burn out. */
public final class SiltTrail {
    private static final int EACH = 3;

    /**
     * @param points where they were, a quarter of a tick apart, x y z in blocks from the camera, newest first; a NaN: no thrust then
     * @param side   from the middle to a foot; @param age ticks with their fraction
     */
    public static void draw(Grains.Pen pen, float[] points, Vector3f side, float age, int glow, int seed) {
        int count = points.length / 3, now = Mth.floor(age * 4F);
        float ahead = age * 4F - now;
        for (int i = 0; i + 1 < count; i++) {
            if (Float.isNaN(points[i * 3]) || Float.isNaN(points[i * 3 + 3])) continue;
            float gone = (i + ahead) / count;
            for (int foot = -1; foot <= 1; foot += 2) for (int k = 0; k < EACH; k++) {
                int one = seed + (now - i) * 16 + (foot + 1) * 4 + k; // the same one in every frame
                float chance = CutterDrawing.hash(one, 51), at = Math.min(1F, ahead + chance * 0.999F - (ahead + chance >= 1F ? 1F : 0F));
                float x = Mth.lerp(at, points[i * 3], points[i * 3 + 3]), y = Mth.lerp(at, points[i * 3 + 1], points[i * 3 + 4]), z = Mth.lerp(at, points[i * 3 + 2], points[i * 3 + 5]);
                float drift = 0.06F + 0.5F * gone, apart = foot * (1F + gone);
                x += side.x * apart + drift * (CutterDrawing.hash(one, 52) - 0.5F);
                y += drift * (CutterDrawing.hash(one, 53) - 0.5F) - 0.35F * gone * gone;
                z += side.z * apart + drift * (CutterDrawing.hash(one, 54) - 0.5F);
                // Far away a pixel would not be seen.
                float size = (1.9F - 1.6F * gone) * (0.6F + 0.7F * CutterDrawing.hash(one, 55)) * (1F + Mth.sqrt(x * x + y * y + z * z) / 14F);
                boolean awake = CutterDrawing.hash(one, 56) < 0.75F - 0.5F * gone;
                pen.grain(x * 16F, y * 16F, z * 16F, size, awake ? glow : Grains.slate(chance), awake, one);
            }
        }
    }

    private SiltTrail() {}
}
