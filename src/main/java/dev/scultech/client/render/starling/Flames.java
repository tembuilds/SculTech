package dev.scultech.client.render.starling;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Thrust as solid pixel boxes in the colour of the suit's lights. Gathered as plain numbers and drawn as one piece, so a flying player costs one draw. Blocks. */
public final class Flames {
    private static final RenderType TYPE = RenderTypes.entityCutoutCull(SculTech.id("textures/entity/starling/flame.png"));
    /** Tiles of the texture, 16 pixels each, grey. TORN has holes. */
    static final int CORE = 0, BRIGHT = 1, TORN = 2, DIM = 3;
    private static final int PLAIN = 0xA47CFF, FIELDS = 9;
    public static final float PIXEL = 1 / 16F;

    private float[] boxes = new float[FIELDS * 48];
    private int used;

    /** A box from a to b; half: half its thickness. */
    void beam(float ax, float ay, float az, float bx, float by, float bz, float half, int tile, int seed) {
        if (half <= 0F || Mth.square(bx - ax) + Mth.square(by - ay) + Mth.square(bz - az) < 1.0E-7F) return;
        if (used + FIELDS > boxes.length) boxes = Arrays.copyOf(boxes, boxes.length * 2);
        float[] b = boxes;
        int i = used;
        b[i] = ax;
        b[i + 1] = ay;
        b[i + 2] = az;
        b[i + 3] = bx;
        b[i + 4] = by;
        b[i + 5] = bz;
        b[i + 6] = half;
        b[i + 7] = tile;
        b[i + 8] = seed;
        used += FIELDS;
    }

    private void along(Vector3f at, Vector3f way, float from, float to, float half, int tile, int seed) {
        beam(at.x + way.x * from, at.y + way.y * from, at.z + way.z * from, at.x + way.x * to, at.y + way.y * to, at.z + way.z * to, half, tile, seed);
    }

    /**
     * One flame: a torn mantle round a white core, a brighter middle, a thin tip and a pixel that came loose.
     *
     * @param way where it blows, length 1; @param length and radius in pixels of size {@code unit}; @param age ticks
     */
    public void jet(Vector3f at, Vector3f way, float length, float radius, float unit, int seed, float age) {
        if (length < 0.6F) return;
        boolean calm = ModConfig.CLIENT.lessFlashing.get();
        int beat = (int) (age * (calm ? 0.25F : 1F));
        // In steps of a tick, as everything with pixels.
        float long_ = Math.max(1.5F, Math.round(2F * length * (1F + (calm ? 0.12F : 0.4F) * (hash(seed, beat) - 0.5F))) / 2F) * unit, r = radius * unit;
        along(at, way, -0.3F * unit, long_ * 0.45F, r + 0.45F * unit, TORN, seed + beat);
        along(at, way, 0F, long_ * 0.6F, r * 0.62F, CORE, seed + beat);
        along(at, way, long_ * 0.3F, long_ * 0.78F, r * 0.85F, BRIGHT, seed + beat * 3);
        along(at, way, long_ * 0.78F, long_, r * 0.45F, DIM, seed);
        if (length < 4F) return;
        float loose = long_ + (0.6F + (age * 0.9F + seed * 1.7F) % 3F) * unit;
        along(at, way, loose, loose + unit * 0.8F, 0.4F * unit, DIM, seed);
    }

    /**
     * The same flame along a curve: torn mantle, white core, brighter middle, thin tip, loose pixels. It flickers and changes its length with every tick.
     *
     * @param points from the nozzle on, blocks; @param from how many points are missing at the front, burnt out already
     */
    void trail(List<Vector3f> points, int seed, float age, int from) {
        if (points.size() < 2) return;
        boolean calm = ModConfig.CLIENT.lessFlashing.get();
        int beat = (int) (age * (calm ? 0.25F : 1F)), last = points.size() - 1;
        float whole = Math.max(from, 0) + last, end = whole * (0.92F + (calm ? 0.08F : 0.3F) * (hash(seed, beat) - 0.5F));
        for (int i = 0; i < last; i++) {
            float t = (Math.max(from, 0) + i) / end;
            if (t >= 1F) return;
            Vector3f a = points.get(i), b = points.get(i + 1);
            float r = PIXEL * (1.25F - 0.6F * t) * (1F + (calm ? 0.08F : 0.3F) * (hash(seed + i, beat) - 0.5F));
            int s = seed + beat + i * 7;
            if (t < 0.45F) beam(a.x, a.y, a.z, b.x, b.y, b.z, r + 0.45F * PIXEL, TORN, s);
            if (t < 0.6F) beam(a.x, a.y, a.z, b.x, b.y, b.z, r * 0.62F, CORE, s);
            if (t > 0.3F && t < 0.78F) beam(a.x, a.y, a.z, b.x, b.y, b.z, r * 0.85F, t < 0.6F ? TORN : BRIGHT, s + beat * 2);
            if (t < 0.78F) continue;
            // It tears into pixels that fall behind.
            float cut = 0.25F + 0.35F * hash(seed + i, beat + 3), at = (age * 0.35F + hash(seed, i)) % 1F * (1F - cut);
            beam(Mth.lerp(at, a.x, b.x), Mth.lerp(at, a.y, b.y), Mth.lerp(at, a.z, b.z), Mth.lerp(at + cut, a.x, b.x), Mth.lerp(at + cut, a.y, b.y), Mth.lerp(at + cut, a.z, b.z), r * 0.6F, DIM, s);
        }
    }

    /** 0..1 */
    public static float hash(int seed, int i) {
        int h = seed * 374761393 + i * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536F;
    }

    /** Once, and nothing may be added afterwards: it is drawn later. @param tint the painted lights of the suit, 0 = as built */
    public void submit(PoseStack pose, SubmitNodeCollector collector, int tint) {
        if (used == 0) return;
        int base = tint == 0 ? PLAIN : tint & 0xFFFFFF;
        int core = mix(base, 0xFFFFFF, 0.88F), bright = mix(base, 0xFFFFFF, 0.42F), dim = mix(base, 0, 0.22F);
        collector.submitCustomGeometry(pose, TYPE, (last, buffer) -> {
            // The world's up as this space sees it: every face is lit like a floor, however the body lies.
            Vector3f up = new Vector3f(0F, 1F, 0F).mulTranspose(last.normal());
            for (int i = 0; i < used; i += FIELDS) {
                int tile = (int) boxes[i + 7];
                box(last, buffer, up, i, tile, tile == CORE ? core : tile == BRIGHT ? bright : tile == DIM ? dim : base);
            }
        });
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(Mth.lerp(t, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(t, a >> 8 & 255, b >> 8 & 255)), l = Math.round(Mth.lerp(t, a & 255, b & 255));
        return r << 16 | g << 8 | l;
    }

    private void box(PoseStack.Pose pose, VertexConsumer buffer, Vector3f up, int i, int tile, int colour) {
        float ax = boxes[i], ay = boxes[i + 1], az = boxes[i + 2], wx = boxes[i + 3] - ax, wy = boxes[i + 4] - ay, wz = boxes[i + 5] - az, half = boxes[i + 6];
        float length = Mth.sqrt(wx * wx + wy * wy + wz * wz), nx = wx / length, ny = wy / length, nz = wz / length;
        // u = way x up, or way x front if it goes up or down: then the box stands square to the limb it comes out of.
        boolean steep = Math.abs(ny) > 0.9F;
        float ux = steep ? ny : -nz, uy = steep ? -nx : 0, uz = steep ? 0 : nx, u = half / Mth.sqrt(ux * ux + uy * uy + uz * uz);
        ux *= u;
        uy *= u;
        uz *= u;
        float vx = uz * ny - uy * nz, vy = ux * nz - uz * nx, vz = uy * nx - ux * ny;
        int seed = (int) boxes[i + 8];
        float wide = Math.clamp(half * 32F, 1F, 8F), high = Math.clamp(length * 16F, 1F, 12F);
        float s = tile * 16 + (int) (hash(seed, 1) * (17 - wide)), t = (int) (hash(seed, 2) * (17 - high));
        for (int side = 0; side < 4; side++) {
            float p = side == 0 || side == 3 ? 1 : -1, q = side < 2 ? 1 : -1, p2 = side < 2 ? -1 : 1, q2 = side == 0 || side == 3 ? 1 : -1;
            float x1 = ax + ux * p + vx * q, y1 = ay + uy * p + vy * q, z1 = az + uz * p + vz * q, x2 = ax + ux * p2 + vx * q2, y2 = ay + uy * p2 + vy * q2, z2 = az + uz * p2 + vz * q2;
            int shade = side % 2 == 0 ? colour : mix(colour, 0, 0.1F);
            point(pose, buffer, up, x1, y1, z1, s, t, shade);
            point(pose, buffer, up, x2, y2, z2, s + wide, t, shade);
            point(pose, buffer, up, x2 + wx, y2 + wy, z2 + wz, s + wide, t + high, shade);
            point(pose, buffer, up, x1 + wx, y1 + wy, z1 + wz, s, t + high, shade);
        }
        for (int end = 0; end < 2; end++) {
            float x = ax + wx * end, y = ay + wy * end, z = az + wz * end, turn = end == 0 ? 1 : -1;
            point(pose, buffer, up, x + ux * turn + vx, y + uy * turn + vy, z + uz * turn + vz, s, 0, colour);
            point(pose, buffer, up, x + ux * turn - vx, y + uy * turn - vy, z + uz * turn - vz, s, wide, colour);
            point(pose, buffer, up, x - ux * turn - vx, y - uy * turn - vy, z - uz * turn - vz, s + wide, wide, colour);
            point(pose, buffer, up, x - ux * turn + vx, y - uy * turn + vy, z - uz * turn + vz, s + wide, 0, colour);
        }
    }

    private static void point(PoseStack.Pose pose, VertexConsumer buffer, Vector3f up, float x, float y, float z, float u, float v, int colour) {
        buffer.addVertex(pose, x, y, z).setColor(0xFF000000 | colour).setUv(u / 64F, v / 16F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, up.x, up.y, up.z);
    }
}
