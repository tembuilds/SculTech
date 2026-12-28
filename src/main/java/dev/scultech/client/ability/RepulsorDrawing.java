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
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The arc lance: whole cubes on a grid of model pixels (16 to a block), a handful of flat colours, a new picture every tick and nothing in between.
 * Solid like an entity, so it needs no blending and covers the sky as well as the dark. All sizes in pixels.
 */
final class RepulsorDrawing {
    /** @param own seen through the shooter's eyes. @param face what it struck, null for a creature. @param frame ticks since the shot */
    record Beam(int id, boolean own, Vec3 hand, Vec3 end, boolean charged, boolean met, @Nullable Direction face, int frame, int seed) {}
    record Orb(int id, boolean own, Vec3 hand, Vec3 look, float charge, int frame) {}

    /** Pixels to a block for what happens in your own hand, right in front of your eyes: as fine as the suit itself. */
    private static final float OWN = 32F;
    /** Ticks a shot is seen. */
    static final int TAP_LIFE = 6, CHARGED_LIFE = 11;

    private static final RenderType TYPE = RenderTypes.entityCutoutCull(SculTech.id("textures/entity/ability/repulsor.png"));
    /** Tiles of the texture, 16 pixels each. SHELL has holes. */
    private static final int HOT = 0, AMBER = 1, SHELL = 2, EMBER = 3;

    // One entry per frame: thickness of the core, and how much of the beam is left.
    private static final int[] TAP_CORE = {2, 2, 2, 1, 1, 1}, CHARGED_CORE = {4, 4, 4, 3, 3, 2, 2, 2, 1, 1, 1};
    private static final float[] TAP_LEFT = {1F, 1F, 1F, 0.7F, 0.4F, 0.15F}, CHARGED_LEFT = {1F, 1F, 1F, 1F, 1F, 0.85F, 0.65F, 0.5F, 0.3F, 0.15F, 0.07F};
    private static final int[] TAP_RING = {3, 5, 7, 8}, CHARGED_RING = {5, 9, 12, 15, 17, 18};
    /** Once round a square. */
    private static final int[][] AROUND = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

    private static boolean calm() {
        return ModConfig.CLIENT.lessFlashing.get();
    }

    static void beam(SubmitNodeCollector collector, PoseStack pose, Beam beam, Vector3f end) {
        boolean calm = calm();
        collector.submitCustomGeometry(pose, TYPE, (last, buffer) -> {
            if (end.lengthSquared() > 1.0E-4F) {
                Grid grid = new Grid(last, buffer, new Vector3f(), end, 16F);
                float length = end.length() * 16F;
                shaft(grid, beam, length, calm);
                int bolts = beam.frame >= (beam.charged ? 7 : 4) ? 0 : beam.charged ? 2 : 1;
                for (int i = 0; i < bolts; i++) bolt(grid, length, beam.charged ? 3 : 2, beam.seed + 7919 * (i + 1) + (calm ? 0 : beam.frame * 31), i == 0 ? HOT : AMBER);
                muzzle(new Grid(last, buffer, new Vector3f(), end, beam.own ? OWN : 16F), beam.charged ? 5 : 3, beam.frame, calm);
            }
            if (beam.met) {
                Vector3f normal = beam.face == null ? new Vector3f(end).negate() : new Vector3f(beam.face.getUnitVec3f());
                impact(new Grid(last, buffer, end, normal, 16F), beam, calm);
            }
        });
    }

    /** White core in a torn amber shell. It breaks into pieces instead of fading. */
    private static void shaft(Grid grid, Beam beam, float length, boolean calm) {
        int core = (beam.charged ? CHARGED_CORE : TAP_CORE)[beam.frame], half = beam.charged ? 5 : 3;
        float left = (beam.charged ? CHARGED_LEFT : TAP_LEFT)[beam.frame];
        for (int i = 0; i * 8 < length; i++) {
            if (hash(beam.seed, i) > left) continue;
            float from = i * 8, to = Math.min(length, from + 8);
            float thick = i == 0 ? Math.max(1, core - 1) : core; // slim at the palm: in first person that end is right in front of the eyes
            grid.beam(0, 0, from, to, thick, beam.frame < half ? HOT : beam.frame < half * 2 - 1 ? AMBER : EMBER, i);
            if (beam.frame < half) grid.beam(0, 0, from, to, thick + 2, SHELL, i + (calm ? 0 : beam.frame * 31));
        }
        if (!beam.charged || beam.frame > 7) return;
        // Sparks winding round it, one step further every tick.
        for (int i = 2; i * 12 < length; i++) {
            int[] way = AROUND[i - beam.frame & 7];
            int radius = 4 + beam.frame / 2;
            grid.cube(way[0] * radius, way[1] * radius, i * 12, beam.frame < 4 ? 2 : 1, beam.frame < 5 ? AMBER : EMBER, i);
        }
    }

    /** Lightning that only knows right angles. */
    private static void bolt(Grid grid, float length, int reach, int seed, int tile) {
        int x = 0, y = 0;
        for (int i = 0; i * 12 < length; i++) {
            float from = i * 12, to = Math.min(length, from + 12);
            int loose = Math.min(reach, Math.min(i, (int) (length - to) / 12)); // still at both ends
            int nextX = Math.round((hash(seed, i * 2) * 2 - 1) * loose) * 2, nextY = Math.round((hash(seed, i * 2 + 1) * 2 - 1) * loose) * 2;
            grid.beam(x, y, from, to, 1, tile, i);
            grid.box(Math.min(x, nextX) - 0.5F, y - 0.5F, to - 0.5F, Math.max(x, nextX) + 0.5F, y + 0.5F, to + 0.5F, tile, i);
            grid.box(nextX - 0.5F, Math.min(y, nextY) - 0.5F, to - 0.5F, nextX + 0.5F, Math.max(y, nextY) + 0.5F, to + 0.5F, tile, i);
            x = nextX;
            y = nextY;
        }
    }

    /** Three pictures: a cross, a cross on its corners, flying crumbs. */
    private static void muzzle(Grid grid, int size, int frame, boolean calm) {
        if (frame > 3) return;
        if (frame < 2) grid.cube(0, 0, 2, size - frame, calm ? AMBER : HOT, frame);
        if (calm) return;
        for (int i = frame == 1 ? 1 : 0; i < 8; i += frame < 2 ? 2 : 1) {
            int[] way = AROUND[i];
            if (frame < 2) {
                int near = size - 1;
                grid.cube(way[0] * near, way[1] * near, 2, size - 1, AMBER, i);
                grid.cube(way[0] * (near + size - 2), way[1] * (near + size - 2), 2, Math.max(1, size - 2), frame == 0 ? HOT : AMBER, i);
            } else {
                int far = size + frame + (i & 1);
                grid.cube(way[0] * far, way[1] * far, 1, 1, frame == 2 ? AMBER : EMBER, i);
            }
        }
    }

    /** A square of cubes that runs outwards over the surface, crumbs that fly off, a few embers that stay. */
    private static void impact(Grid grid, Beam beam, boolean calm) {
        int frame = beam.frame, big = beam.charged ? 2 : 1;
        int[] rings = beam.charged ? CHARGED_RING : TAP_RING;
        if (frame < 2) {
            float half = 3 * big - frame;
            grid.box(-half, -half, 0, half, half, 1, frame == 0 && !calm ? HOT : AMBER, 1);
            if (!calm) grid.cube(0, 0, 1 + big, 2 + 2 * big - frame, HOT, 2);
        }
        if (frame < rings.length) {
            int radius = rings[frame], size = Math.max(1, big + 1 - frame / 2), step = size + 1;
            int tile = frame < rings.length / 2 ? AMBER : EMBER;
            for (int at = -radius; at < radius; at += step) {
                for (int side = 0; side < 4; side++) {
                    if (hash(beam.seed + side, at) < 0.12F * frame) continue;
                    float along = side < 2 ? at : -at, off = side % 2 == 0 ? radius : -radius;
                    grid.cube(side < 2 ? along : off, side < 2 ? off : along, size / 2F, size, tile, at);
                }
            }
        }
        for (int i = 0; i < 8 * big; i++) {
            int seed = beam.seed + 977 * i;
            if (hash(seed, 0) * CHARGED_LIFE * big / 2 < frame - 3) continue;
            float gone = (3 + 3 * hash(seed, 1)) * big * (float) Math.pow(frame + 1, 0.7);
            grid.cube(Math.round((hash(seed, 2) * 2 - 1) * gone), Math.round((hash(seed, 3) * 2 - 1) * gone), 1 + Math.round((0.2F + hash(seed, 4)) * gone),
                    Math.max(1, 1 + big - frame / 2), frame < 2 && !calm ? HOT : frame < 2 + big ? AMBER : EMBER, i);
        }
        if (frame < 2 || beam.face == null) return;
        for (int i = 0; i < 5 * big; i++) {
            int seed = beam.seed + 463 * i;
            if (hash(seed, 0) * (beam.charged ? CHARGED_LIFE : TAP_LIFE) < frame - 2) continue;
            int x = Math.round((hash(seed, 1) * 2 - 1) * 4 * big), y = Math.round((hash(seed, 2) * 2 - 1) * 4 * big);
            grid.box(x, y, 0, x + 1 + (i & 1), y + 1, 0.5F, EMBER, i);
        }
    }

    /** Grows a pixel at a time and draws crumbs in. Loaded it beats, and lightning jumps off it. */
    static void orb(SubmitNodeCollector collector, PoseStack pose, Orb orb) {
        boolean full = orb.charge >= 1F, calm = calm();
        int size = 1 + (int) (orb.charge * 3) + (full && !calm ? orb.frame / 3 & 1 : 0);
        collector.submitCustomGeometry(pose, TYPE, (last, buffer) -> {
            Grid grid = new Grid(last, buffer, new Vector3f(), orb.look.toVector3f(), orb.own ? OWN : 16F);
            grid.cube(0, 0, 0, size, full ? HOT : AMBER, 0);
            grid.cube(0, 0, 0, size + 2, SHELL, calm ? 0 : orb.frame / 2);
            for (int i = 0; i < 4; i++) {
                int[] way = AROUND[(i * 2 + (full ? orb.frame / 2 : orb.frame / 4)) & 7];
                float out = size / 2F + (full ? 3 : 2 + 2 * (3 - orb.frame % 4));
                grid.cube(way[0] * out, way[1] * out, 0, 1, full ? HOT : AMBER, i);
            }
            if (!full) return;
            for (int i = 0; i < 2; i++) {
                int seed = orb.id + i * 71 + (calm ? 0 : orb.frame / 2 * 31);
                int x = Math.round((hash(seed, 1) * 2 - 1) * 7), y = Math.round((hash(seed, 2) * 2 - 1) * 7);
                grid.box(Math.min(0, x) - 0.5F, -0.5F, -0.5F, Math.max(0, x) + 0.5F, 0.5F, 0.5F, AMBER, i);
                grid.box(x - 0.5F, Math.min(0, y) - 0.5F, -0.5F, x + 0.5F, Math.max(0, y) + 0.5F, 0.5F, AMBER, i);
            }
        });
    }

    /** 0..1 */
    private static float hash(int seed, int i) {
        int h = seed * 374761393 + i * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536F;
    }

    /** A place for boxes: w points ahead, v as far up as it can. */
    private static final class Grid {
        private final PoseStack.Pose pose;
        private final VertexConsumer buffer;
        private final Vector3f origin, u, v, w;
        private final float pixels;

        /** @param pixels to a block */
        Grid(PoseStack.Pose pose, VertexConsumer buffer, Vector3f origin, Vector3f ahead, float pixels) {
            this.pixels = pixels;
            this.pose = pose;
            this.buffer = buffer;
            this.origin = origin;
            w = new Vector3f(ahead).normalize();
            u = (Math.abs(w.y) < 0.95F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0)).cross(w).normalize();
            v = new Vector3f(w).cross(u);
        }

        void cube(float x, float y, float z, float size, int tile, int seed) {
            float half = size / 2F;
            box(x - half, y - half, z - half, x + half, y + half, z + half, tile, seed);
        }

        void beam(float x, float y, float from, float to, float thick, int tile, int seed) {
            float half = thick / 2F;
            box(x - half, y - half, from, x + half, y + half, to, tile, seed);
        }

        /** Up to 16 pixels long: one pixel of the texture is one pixel in the world. */
        void box(float x0, float y0, float z0, float x1, float y1, float z1, int tile, int seed) {
            float x = x1 - x0, y = y1 - y0, z = z1 - z0;
            Vector3f a = at(x0, y0, z0), b = at(x1, y0, z0), c = at(x1, y1, z0), d = at(x0, y1, z0);
            Vector3f e = at(x0, y0, z1), f = at(x1, y0, z1), g = at(x1, y1, z1), h = at(x0, y1, z1);
            face(e, f, g, h, x, y, tile, seed, 0xFFFFFFFF);
            face(b, a, d, c, x, y, tile, seed + 1, 0xFFFFFFFF);
            face(d, h, g, c, z, x, tile, seed + 2, 0xFFFFFFFF);
            face(e, a, b, f, z, x, tile, seed + 3, 0xFFD0D0D0);
            face(f, b, c, g, z, y, tile, seed + 4, 0xFFE8E8E8);
            face(a, e, h, d, z, y, tile, seed + 5, 0xFFE8E8E8);
        }

        private Vector3f at(float x, float y, float z) {
            return new Vector3f(origin).add(new Vector3f(u).mul(x / pixels)).add(new Vector3f(v).mul(y / pixels)).add(new Vector3f(w).mul(z / pixels));
        }

        /** Counterclockwise from outside, wide from a to b. */
        private void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float wide, float high, int tile, int seed, int shade) {
            float left = tile * 16 + (int) (hash(seed, 1) * (17 - wide)), top = (int) (hash(seed, 2) * (17 - high));
            point(a, left, top + high, shade);
            point(b, left + wide, top + high, shade);
            point(c, left + wide, top, shade);
            point(d, left, top, shade);
        }

        private void point(Vector3f p, float x, float y, int shade) {
            // All normals up: it is its own light, only a little darker below so that the cubes can be told apart.
            buffer.addVertex(pose, p.x, p.y, p.z).setColor(shade).setUv(x / 64F, y / 16F).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0F, 1F, 0F);
        }
    }

    private RepulsorDrawing() {}
}
