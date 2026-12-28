package dev.scultech.client.ability;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * The blast of the Howler, in the solid pixels of {@link RepulsorDrawing} and {@link CutterDrawing}, but it is a voice and not a beam: a core that swells and
 * thins like a sound wave, and rings that open one after the other where its front has passed. A new picture every tick. All sizes in pixels, 16 to a block.
 */
final class HowlDrawing {
    /** @param own seen through the eyes it came from. @param tick since the blast. @param wide 1 = the blast itself, less for what jumps on. @param met it struck something there */
    record Howl(boolean own, int tick, float wide, int colour, boolean met, boolean calm, int seed) {}

    /** How far the front gets in a tick, how long a piece of the core and a ring last. */
    private static final int SPEED = 80, CORE_LIFE = 6, RING_LIFE = 9;
    /** Thickness along the core, one piece after the other. */
    private static final int[] WAVE = {2, 3, 5, 7, 5, 3};
    private static final int PIECE = 4, GAP = 26;
    private static final int HOT = 0, LIGHT = 1, SHELL = 2, DEEP = 3;

    static void draw(SubmitNodeCollector collector, PoseStack pose, Howl howl, Vector3f to) {
        float length = to.length() * 16F;
        if (length < 8F) return;
        collector.submitCustomGeometry(pose, CutterDrawing.TYPE, (last, buffer) -> {
            CutterDrawing.Pen pen = new CutterDrawing.Pen(last, buffer, howl.colour);
            pen.at(0, 0, 0, to.x, to.y, to.z);
            core(pen, howl, length);
            for (int i = 0; 20 + i * GAP < length; i++) {
                int at = 20 + i * GAP, age = howl.tick - at / SPEED;
                if (age >= 0 && age < RING_LIFE) ring(pen, howl, at + age * 2, age, i);
            }
            int struck = howl.tick - (int) (length / SPEED);
            if (!howl.met || struck < 0) return;
            pen.at(to.x, to.y, to.z, -to.x, -to.y, -to.z);
            strike(pen, howl, struck);
        });
    }

    private static int tile(Howl howl, int age, int life) {
        return age * 3 < life ? howl.calm ? LIGHT : HOT : age * 3 < life * 2 ? LIGHT : DEEP;
    }

    /** White at first, then the glow of the symbiote. */
    private static void paint(CutterDrawing.Pen pen, Howl howl, int tile) {
        pen.tint(tile == HOT ? ARGB.srgbLerp(0.8F, 0xFF000000 | howl.colour, -1) : howl.colour);
    }

    private static void core(CutterDrawing.Pen pen, Howl howl, float length) {
        for (int i = howl.own ? 9 : 1; i * PIECE < length; i++) {
            int from = i * PIECE, age = howl.tick - from / SPEED;
            if (age < 0 || age >= CORE_LIFE || CutterDrawing.hash(howl.seed, i) < (age - 2) * 0.24F) continue; // breaks into pieces instead of fading
            int swell = WAVE[Math.floorMod(i - (howl.calm ? 0 : howl.tick * 2), WAVE.length)];
            // Slim at the chest: seen through your own eyes that end is very near.
            float thick = Math.max(1, Math.round((from < (howl.own ? 80 : 24) ? Math.min(swell, 2) : swell) * howl.wide) - age / 2);
            int tile = tile(howl, age, CORE_LIFE);
            paint(pen, howl, tile);
            pen.beam(from, Math.min(length, from + PIECE), thick, tile, i, true, true);
            if (thick < 4 || age > 2) continue;
            paint(pen, howl, SHELL);
            pen.beam(from, Math.min(length, from + PIECE), thick + 2, SHELL, i + (howl.calm ? 0 : howl.tick * 31), false, false);
        }
    }

    /** Round as far as pixels can be: four straight sides and stairs between them. */
    private static void ring(CutterDrawing.Pen pen, Howl howl, int z, int age, int number) {
        int radius = Math.round(howl.wide * (6 + 13 * Mth.sqrt((age + 1F) / RING_LIFE))), thick = age < 3 ? 3 : age < 6 ? 2 : 1;
        int side = Math.max(1, Math.round(radius * 0.42F)), tile = tile(howl, age, RING_LIFE), seed = howl.seed + number * 977;
        float lost = (age - 3) * 0.13F;
        paint(pen, howl, tile);
        for (int way = 0; way < 4; way++) {
            // Two halves of a side, so that it can fall apart in the middle.
            for (int half = 0; half < 2; half++) {
                if (CutterDrawing.hash(seed, way * 2 + half) < lost) continue;
                turned(pen, way, half == 0 ? -side : 0, radius - thick, z, half == 0 ? 0 : side, radius, z + thick, tile, seed + way);
            }
            for (int step = 0, x = side, y = radius - thick; y > side; step++, x += thick, y -= thick) {
                if (CutterDrawing.hash(seed, 16 + way * 16 + step) >= lost) turned(pen, way, x, y - thick, z, x + thick, y, z + thick, tile, seed + step);
            }
        }
    }

    /** The same box a quarter turn further each time. */
    private static void turned(CutterDrawing.Pen pen, int way, float x0, float y0, float z0, float x1, float y1, float z1, int tile, int seed) {
        switch (way) {
            case 0 -> pen.box(x0, y0, z0, x1, y1, z1, tile, seed);
            case 1 -> pen.box(y0, -x1, z0, y1, -x0, z1, tile, seed);
            case 2 -> pen.box(-x1, -y1, z0, -x0, -y0, z1, tile, seed);
            default -> pen.box(-y1, x0, z0, -y0, x1, z1, tile, seed);
        }
    }

    /** Where it ends: rings that run into each other, and crumbs. */
    private static void strike(CutterDrawing.Pen pen, Howl howl, int age) {
        for (int i = 0; i < 2; i++) if (age - i * 2 >= 0 && age - i * 2 < RING_LIFE - 2) ring(pen, howl, 1 + i * 2, age - i * 2, 100 + i);
        if (age > 8) return;
        int tile = tile(howl, age, 9);
        paint(pen, howl, tile);
        for (int i = 0; i < 14; i++) {
            int seed = howl.seed + 463 * i;
            if (CutterDrawing.hash(seed, 0) * 9 < age - 2) continue;
            float gone = (3 + 4 * CutterDrawing.hash(seed, 1)) * howl.wide * (float) Math.pow(age + 1, 0.7);
            int x = Math.round((CutterDrawing.hash(seed, 2) * 2 - 1) * gone), y = Math.round((CutterDrawing.hash(seed, 3) * 2 - 1) * gone), z = 1 + Math.round(CutterDrawing.hash(seed, 4) * gone);
            int size = age < 3 ? 2 : 1;
            pen.box(x, y, z, x + size, y + size, z + size, tile, i);
        }
    }

    private HowlDrawing() {}
}
