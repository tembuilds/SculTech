package dev.scultech.client.ability;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The laser: a thin core that is always there, a torn shell in steps around it, and notches that run along it towards the target. Solid pixel boxes, 16 to a
 * block, like {@link RepulsorDrawing}, but on for seconds, so nothing is created for a single box. Painted by tools/CutterArt.java.
 */
public final class CutterDrawing {
    /** @param tint the painted lamps of the suit, 0 = as built. @param warm 0..1 how far the damage has risen. @param age in ticks */
    record Laser(int id, boolean own, Vec3 hand, Vec3 end, boolean solid, @Nullable Direction face, int tint, float warm, float age) {}

    public static final RenderType TYPE = RenderTypes.entityCutoutCull(SculTech.id("textures/entity/ability/cutter.png"));
    /** Tiles of the texture, 16 pixels each. SHELL has holes. The second row is the same in grey, to be tinted. */
    public static final int HOT = 0, LIGHT = 1, SHELL = 2, DEEP = 3;

    static void draw(SubmitNodeCollector collector, PoseStack pose, Laser laser, Vector3f end) {
        float length = end.length() * 16F;
        if (length < 4F) return;
        boolean calm = ModConfig.CLIENT.lessFlashing.get();
        collector.submitCustomGeometry(pose, TYPE, (last, buffer) -> {
            Pen pen = new Pen(last, buffer, laser.tint);
            pen.at(0, 0, 0, end.x, end.y, end.z);
            shaft(pen, laser, length, calm);
            if (!laser.solid) return;
            if (laser.face == null) pen.at(end.x, end.y, end.z, -end.x, -end.y, -end.z);
            else pen.at(end.x, end.y, end.z, laser.face.getStepX(), laser.face.getStepY(), laser.face.getStepZ());
            spot(pen, laser, calm);
        });
    }

    private static void shaft(Pen pen, Laser laser, float length, boolean calm) {
        int tick = calm ? 0 : (int) laser.age;
        // In your own eyes the first blocks are seen from very near: only the core there.
        float bare = laser.own ? 10 : 3;
        for (int i = 0; i * 16 < length; i++) pen.beam(i * 16, Math.min(length, i * 16 + 16), 2, HOT, i, i == 0, false);
        for (int i = 0; bare + i * 8 < length; i++) {
            float from = bare + i * 8;
            // Wider in steps: two pixels at the hand, then four, and six where every third piece stands out.
            int thick = i < 1 ? 3 : i % 3 == 1 || laser.warm >= 1F ? 5 : 4;
            pen.beam(from, Math.min(length, from + 8), thick, SHELL, i * 5 + tick * 3, false, false);
        }
        // Whole pixels, and always outwards. The hotter, the closer together and the faster.
        int gap = laser.warm >= 1F ? 24 : laser.warm > 0.4F ? 36 : 48, run = (int) (laser.age * (calm ? 3 : 10 + 6 * laser.warm)) % gap;
        for (float at = bare + 4 + run; at + 3 < length; at += gap) {
            pen.beam(at, at + 3, 6, DEEP, (int) at, true, true);
            pen.beam(at + 1, at + 2, 7, LIGHT, (int) at, true, true);
        }
    }

    /** Glowing pixels on the surface, a step up in the middle, and sparks that jump off it. */
    private static void spot(Pen pen, Laser laser, boolean calm) {
        int tick = (int) laser.age, beat = calm ? 0 : tick / 2 % 2, grown = laser.warm >= 1F ? 1 : 0;
        int wide = 4 + grown + beat;
        pen.box(-wide, -wide + 2, 0, wide, wide - 2, 0.5F, DEEP, 1);
        pen.box(-wide + 2, -wide, 0, wide - 2, wide, 0.5F, DEEP, 2);
        pen.box(-3, -2, 0, 3, 2, 1, LIGHT, 3);
        pen.box(-2, -3, 0, 2, 3, 1, LIGHT, 4);
        pen.box(-1.5F, -1.5F, 0, 1.5F, 1.5F, 2, HOT, 5);
        for (int i = 0; i < 6; i++) { // embers round it that come and go
            int seed = i * 977 + (calm ? 0 : tick / 4 * 31);
            int x = Math.round((hash(seed, 1) * 2 - 1) * 8), y = Math.round((hash(seed, 2) * 2 - 1) * 8);
            pen.box(x, y, 0, x + 1, y + 1, 0.4F, i % 2 == 0 ? LIGHT : DEEP, i);
        }
        int sparks = calm ? 3 : 7 + 4 * grown;
        for (int i = 0; i < sparks; i++) {
            // Each flies for eight ticks and starts again somewhere else.
            int clock = tick + i * 5, life = clock % 8, seed = i * 463 + clock / 8 * 71;
            float gone = 2 + life * (1.2F + hash(seed, 1)), side = hash(seed, 2) * Mth.TWO_PI, flat = 0.4F + 0.6F * hash(seed, 3);
            int x = Math.round(Mth.cos(side) * gone * flat), y = Math.round(Mth.sin(side) * gone * flat), z = Math.round(1 + gone * 0.8F);
            float size = life < 3 ? 1.5F : 1;
            pen.box(x, y, z, x + size, y + size, z + size, life < 3 ? HOT : life < 6 ? LIGHT : DEEP, i);
        }
    }

    /** 0..1 */
    public static float hash(int seed, int i) {
        int h = seed * 374761393 + i * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536F;
    }

    /** Draws boxes from a point in a direction: w ahead, v as far up as it can. Only numbers, no objects. */
    public static final class Pen {
        private final PoseStack.Pose pose;
        private final VertexConsumer buffer;
        private int tint;
        private final int row;
        private float ox, oy, oz, ux, uy, uz, vx, vy, vz, wx, wy, wz;

        public Pen(PoseStack.Pose pose, VertexConsumer buffer, int tint) {
            this.pose = pose;
            this.buffer = buffer;
            this.tint = tint == 0 ? 0xFFFFFF : tint & 0xFFFFFF;
            this.row = tint == 0 ? 0 : 16;
        }

        /** Another colour for what follows. Only for a pen that began with one. */
        void tint(int colour) {
            tint = colour & 0xFFFFFF;
        }

        public void at(float x, float y, float z, float toX, float toY, float toZ) {
            float length = Mth.sqrt(toX * toX + toY * toY + toZ * toZ);
            ox = x;
            oy = y;
            oz = z;
            wx = toX / length;
            wy = toY / length;
            wz = toZ / length;
            // u = up x w, or along x if it points straight up or down
            boolean steep = Math.abs(wy) > 0.95F;
            float ax = steep ? 0 : wz, ay = steep ? -wz : 0, az = steep ? wy : -wx, a = Mth.sqrt(ax * ax + ay * ay + az * az);
            ux = ax / a;
            uy = ay / a;
            uz = az / a;
            vx = wy * uz - wz * uy;
            vy = wz * ux - wx * uz;
            vz = wx * uy - wy * ux;
        }

        /** A piece of the shaft. The ends are left out where they cannot be seen. */
        public void beam(float from, float to, float thick, int tile, int seed, boolean near, boolean far) {
            float half = thick / 2F;
            sides(-half, -half, from, half, half, to, tile, seed);
            if (near) back(-half, -half, from, half, half, tile, seed);
            if (far) front(-half, -half, half, half, to, tile, seed);
        }

        public void box(float x0, float y0, float z0, float x1, float y1, float z1, int tile, int seed) {
            sides(x0, y0, z0, x1, y1, z1, tile, seed);
            back(x0, y0, z0, x1, y1, tile, seed);
            front(x0, y0, x1, y1, z1, tile, seed);
        }

        private void sides(float x0, float y0, float z0, float x1, float y1, float z1, int tile, int seed) {
            float x = x1 - x0, y = y1 - y0, z = z1 - z0;
            uv(tile, seed + 2, z, x);
            point(x0, y1, z0, 0, x, 255); point(x0, y1, z1, z, x, 255); point(x1, y1, z1, z, 0, 255); point(x1, y1, z0, 0, 0, 255);
            uv(tile, seed + 3, z, x);
            point(x0, y0, z1, 0, x, 208); point(x0, y0, z0, z, x, 208); point(x1, y0, z0, z, 0, 208); point(x1, y0, z1, 0, 0, 208);
            uv(tile, seed + 4, z, y);
            point(x1, y0, z1, 0, y, 232); point(x1, y0, z0, z, y, 232); point(x1, y1, z0, z, 0, 232); point(x1, y1, z1, 0, 0, 232);
            uv(tile, seed + 5, z, y);
            point(x0, y0, z0, 0, y, 232); point(x0, y0, z1, z, y, 232); point(x0, y1, z1, z, 0, 232); point(x0, y1, z0, 0, 0, 232);
        }

        private void front(float x0, float y0, float x1, float y1, float z, int tile, int seed) {
            uv(tile, seed, x1 - x0, y1 - y0);
            point(x0, y0, z, 0, y1 - y0, 255); point(x1, y0, z, x1 - x0, y1 - y0, 255); point(x1, y1, z, x1 - x0, 0, 255); point(x0, y1, z, 0, 0, 255);
        }

        private void back(float x0, float y0, float z, float x1, float y1, int tile, int seed) {
            uv(tile, seed + 1, x1 - x0, y1 - y0);
            point(x1, y0, z, 0, y1 - y0, 255); point(x0, y0, z, x1 - x0, y1 - y0, 255); point(x0, y1, z, x1 - x0, 0, 255); point(x1, y1, z, 0, 0, 255);
        }

        private float left, top;

        /** Some place in the tile where a face of this size fits. */
        private void uv(int tile, int seed, float wide, float high) {
            left = tile * 16 + (int) (hash(seed, 1) * (17 - wide));
            top = row + (int) (hash(seed, 2) * (17 - high));
        }

        private void point(float x, float y, float z, float u, float v, int shade) {
            x /= 16F;
            y /= 16F;
            z /= 16F;
            int colour = 0xFF000000 | (tint >> 16 & 255) * shade / 255 << 16 | (tint >> 8 & 255) * shade / 255 << 8 | (tint & 255) * shade / 255;
            // All normals up: it is its own light.
            buffer.addVertex(pose, ox + ux * x + vx * y + wx * z, oy + uy * x + vy * y + wy * z, oz + uz * x + vz * y + wz * z).setColor(colour)
                    .setUv((left + u) / 64F, (top + v) / 32F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0F, 1F, 0F);
        }
    }

    private CutterDrawing() {}
}
