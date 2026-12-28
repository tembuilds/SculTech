package dev.scultech.client.silt;

import dev.scultech.client.ability.CutterDrawing;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.silt.Grains;
import dev.scultech.form.SceneType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * The nanobots on and around whoever lies on the table. Pixels of the table's model, head to the north: x across, the feet end at z = 16.3, the crown at -13.7.
 * Everything is a function of the frame, so that all clients see the same and nothing has to be remembered. Only their lights have the colour of the implant:
 * in the first colour, which can be red, it would look like blood.
 */
final class Swarm {
    static final int AMBER = 0xFFB23E;
    /** Where they go in, on the breastbone, and where the core hangs meanwhile. */
    static final Vector3f BREAST = new Vector3f(8F, 13.3F, -1.6F), ABOVE = new Vector3f(8F, 29F, -1.6F);
    /** Ends of the body. */
    private static final float SOLES = 16.3F, CROWN = -13.7F, NECK = -6.2F, HIPS = 5.05F, LENGTH = SOLES - CROWN;
    private static final float SIZE = 1.5F, THICK = 0.8F, GAP = 0.45F;

    /** A place in the shell. n: outwards. far: pixels from the breastbone. */
    private record Cell(float x, float y, float z, float nx, float ny, float nz, float far, float chance, boolean awake) {}

    private static final List<Cell> SHELL = new ArrayList<>();

    static {
        slab(4.25F, 11.75F, 8.9F, 12.9F, HIPS, SOLES);
        slab(0.5F, 15.5F, 8.9F, 12.9F, NECK, HIPS);
        slab(4.25F, 11.75F, 8.2F, 14.75F, CROWN, NECK);
        end(4.25F, 11.75F, 8.9F, 12.9F, SOLES + GAP, 1);
        end(4.25F, 11.75F, 8.2F, 14.75F, CROWN - GAP, -1);
        for (float x : new float[] {0.5F, 11.75F}) { // the shoulders beside the neck, and the hands beside the legs
            end(x, x + 3.75F, 8.9F, 12.9F, NECK - GAP, -1);
            end(x, x + 3.75F, 8.9F, 12.9F, HIPS + GAP, 1);
        }
    }

    /** Top and both sides of a part of the body. */
    private static void slab(float x0, float x1, float y0, float y1, float z0, float z1) {
        int along = Math.round((z1 - z0) / SIZE), across = Math.round((x1 - x0 + 2 * GAP) / SIZE), up = Math.max(1, Math.round((y1 + GAP - y0) / SIZE));
        for (int i = 0; i < along; i++) {
            float z = z0 + (i + 0.5F) * (z1 - z0) / along;
            for (int j = 0; j < across; j++) cell(x0 - GAP + (j + 0.5F) * (x1 - x0 + 2 * GAP) / across, y1 + GAP, z, 0, 1, 0);
            for (int j = 0; j < up; j++) {
                float y = y0 + (j + 0.5F) * (y1 + GAP - y0) / up;
                cell(x0 - GAP, y, z, -1, 0, 0);
                cell(x1 + GAP, y, z, 1, 0, 0);
            }
        }
    }

    private static void end(float x0, float x1, float y0, float y1, float z, int side) {
        int across = Math.round((x1 - x0) / SIZE), up = Math.round((y1 - y0) / SIZE);
        for (int i = 0; i < across; i++) for (int j = 0; j < up; j++) cell(x0 + (i + 0.5F) * (x1 - x0) / across, y0 + (j + 0.5F) * (y1 - y0) / up, z, 0, 0, side);
    }

    private static void cell(float x, float y, float z, float nx, float ny, float nz) {
        int seed = SHELL.size();
        SHELL.add(new Cell(x, y, z, nx, ny, nz, (float) Math.sqrt((x - BREAST.x) * (x - BREAST.x) + (y - BREAST.y) * (y - BREAST.y) + (z - BREAST.z) * (z - BREAST.z)),
                CutterDrawing.hash(seed, 7), CutterDrawing.hash(seed, 8) < 0.07F));
    }

    /** How far the shell has come from the soles, in pixels, while it is built. */
    static float front(float frame) {
        return Ease.between(frame, SceneType.SHUT, SceneType.SHELL - 14) * (LENGTH + 1F);
    }

    /** Where a beam that starts at the side of drone i ends: on the edge of what is there already. */
    static Vector3f work(int i, float frame) {
        float z = SOLES - Math.min(front(frame), LENGTH), sway = Mth.sin(frame * 0.13F + i * 2.1F);
        boolean broad = z > NECK && z < HIPS;
        return new Vector3f(8F + sway * (broad ? 7F : 3.4F), z < NECK ? 14.9F : 13.2F, z + 0.6F * Mth.cos(frame * 0.21F + i));
    }

    private static void place(Grains.Pen pen, Cell cell, float x, float y, float z, float size, int glow, int seed) {
        float wide = (cell.nx != 0 ? THICK : SIZE + 0.1F) * size, high = (cell.ny != 0 ? THICK : SIZE + 0.1F) * size, deep = (cell.nz != 0 ? THICK : SIZE + 0.1F) * size;
        pen.grain(x, y, z, wide, high, deep, cell.awake ? glow : Grains.slate(cell.chance), cell.awake, seed);
    }

    /** On the player, as far as it is there. */
    static void shell(Grains.Pen pen, SceneType scene, float frame, int glow) {
        boolean in = scene == SceneType.IMPLANT;
        if (frame < (in ? SceneType.SHUT : SceneType.OPENS) || frame > (in ? SceneType.SUNK : SceneType.PACKED)) return;
        for (int i = 0; i < SHELL.size(); i++) {
            Cell cell = SHELL.get(i);
            float comes = in ? SceneType.SHUT + (SOLES - cell.z) / LENGTH * (SceneType.SHELL - 14 - SceneType.SHUT) + cell.chance * 8 : SceneType.OPENS + cell.far * 2.1F + cell.chance * 6;
            float there = Ease.between(frame, comes, comes + (in ? 7 : 14));
            if (there <= 0F) continue;
            float goes = in ? SceneType.SHELL + cell.far * 1.7F + cell.chance * 5 : SceneType.OUT + cell.chance * 42, gone = Ease.between(frame, goes, goes + (in ? 14 : 26));
            if (gone >= 1F) continue;
            float x = cell.x, y = cell.y, z = cell.z, size = 1F;
            // It breathes a little: every grain by itself.
            float stir = 0.18F * Mth.sin(frame * 0.35F + cell.chance * 40F);
            x += cell.nx * stir;
            y += cell.ny * stir;
            z += cell.nz * stir;
            if (there < 1F && in) { // down onto the skin
                float off = (1F - Ease.smooth(there)) * 7F;
                x += cell.nx * off;
                y += cell.ny == 0 ? off * 0.9F : off;
                z += cell.nz * off * 0.3F;
                size = 0.4F + 0.6F * there;
            } else if (there < 1F) { // out of the breastbone, and over the body to its place
                float t = Ease.smooth(there);
                x = Mth.lerp(t, BREAST.x, x);
                y = Mth.lerp(t, BREAST.y, y) + Mth.sin(t * Mth.PI) * 1.6F;
                z = Mth.lerp(t, BREAST.z, z);
                size = 0.35F + 0.65F * t;
            }
            if (gone > 0F) {
                float t = Ease.smooth(gone);
                Vector3f to = in ? BREAST : ABOVE;
                float turn = in ? 0F : Mth.sin(t * Mth.PI) * 5F * (cell.chance - 0.5F) * 2F;
                x = Mth.lerp(t, x, to.x) + turn;
                y = Mth.lerp(t, y, to.y) + (in ? Mth.sin(t * Mth.PI) * 1.6F : 0F);
                z = Mth.lerp(t, z, to.z) + turn * 0.6F;
                size *= 1F - 0.65F * t;
            }
            place(pen, cell, x, y, z, size, glow, i);
        }
    }

    /** Grains in the air, from where they are kept to the edge of the shell. from: one or more places. */
    static void stream(Grains.Pen pen, float frame, Vector3f[] from, int glow) {
        float start = SceneType.SHUT - 14, stop = SceneType.SHELL - 16;
        if (frame < start || frame > stop + 30) return;
        for (int i = 0; i < 96; i++) {
            float trip = 24 + 10 * CutterDrawing.hash(i, 3), clock = frame + trip * CutterDrawing.hash(i, 4);
            int round = (int) (clock / trip);
            float t = clock / trip - round, left = frame - t * trip; // the frame in which it set out
            if (left < start || left > stop) continue;
            int seed = i * 131 + round * 17;
            Vector3f a = from[i % from.length], b = work(seed, left + trip);
            float arc = Mth.sin(t * Mth.PI), swing = (CutterDrawing.hash(seed, 5) - 0.5F) * 9F, s = Ease.smooth(t);
            float side = a.x < 8 ? -1 : 1;
            float x = Mth.lerp(s, a.x, b.x) + side * arc * 2.5F + swing * arc * 0.3F, y = Mth.lerp(s, a.y, b.y) + arc * (5F + 6F * CutterDrawing.hash(seed, 6)), z = Mth.lerp(s, a.z, b.z) + swing * arc;
            boolean awake = CutterDrawing.hash(seed, 9) < 0.22F;
            float size = 0.7F + 0.5F * CutterDrawing.hash(seed, 10);
            pen.grain(x, y, z, size, size, size, awake ? glow : Grains.SLATE, awake, seed);
        }
    }

    /** Three bands of light over shins, hips and shoulders. shut: 0..1 */
    static void bands(Grains.Pen pen, float shut) {
        if (shut <= 0F) return;
        float up = Math.min(1F, shut * 2F), over = Math.max(0F, shut * 2F - 1F);
        for (float z : new float[] {11.5F, 3.2F, -5.4F}) {
            float top = 8.6F + 7F * Ease.smooth(up);
            pen.box(0.35F, 8.6F, z - 0.35F, 1.05F, top, z + 0.35F, AMBER, true, 1);
            pen.box(14.95F, 8.6F, z - 0.35F, 15.65F, top, z + 0.35F, AMBER, true, 2);
            float reach = 7F * Ease.smooth(over);
            if (reach < 0.1F) continue;
            pen.box(1.05F, top - 0.7F, z - 0.35F, 1.05F + reach, top, z + 0.35F, AMBER, true, 3);
            pen.box(14.95F - reach, top - 0.7F, z - 0.35F, 14.95F, top, z + 0.35F, AMBER, true, 4);
        }
    }

    /** What shows for a moment where they went in: the forked seam, one pixel wide. */
    private static final float[][] SEAM = {{0, 2}, {0, 1}, {0, 0}, {-1, -1}, {1, -1}, {-2, -2}, {2, -2}, {-3, -2}, {3, -2}, {-3, -3}, {3, -3}};

    /** strength: 0..1 */
    static void seam(Grains.Pen pen, float strength, int glow) {
        if (strength <= 0.02F) return;
        float size = 0.95F * (0.4F + 0.6F * strength);
        int count = Math.round(SEAM.length * Math.min(1F, strength * 1.4F));
        for (int i = 0; i < count; i++) pen.grain(8F + SEAM[i][0] * 0.94F, 13.25F, BREAST.z + SEAM[i][1] * 0.94F, size, 0.5F, size, glow, true, i);
    }

    /** Two beats, with a breath between them. */
    static float beat(float frame) {
        float first = Ease.between(frame, SceneType.SUNK + 6, SceneType.SUNK + 10) * (1F - Ease.between(frame, SceneType.SUNK + 10, SceneType.SUNK + 20));
        float second = Ease.between(frame, SceneType.SUNK + 20, SceneType.SUNK + 24) * (1F - Ease.between(frame, SceneType.SUNK + 24, SceneType.SUNK + 38));
        return Math.max(first, second);
    }

    /** A module in the air: they come, climb over it from below, take it apart and go home with it. t: ticks since it was put in. */
    static void devour(Grains.Pen pen, float t, Vector3f home, Vector3f module, int glow, boolean calm) {
        for (int i = 0; i < 150; i++) {
            float chance = CutterDrawing.hash(i, 21), high = CutterDrawing.hash(i, 22), turn = CutterDrawing.hash(i, 23) * Mth.TWO_PI;
            float comes = 4 + 14 * high + 4 * chance, goes = 34 + 8 * chance;
            float in = Ease.smooth(Ease.between(t, comes - 9, comes)), out = Ease.smooth(Ease.between(t, goes, goes + 12));
            if (in <= 0F || out >= 1F) continue;
            // On a ball that closes and then sinks into itself.
            float shrink = 1F - 0.75F * Ease.smooth(Ease.between(t, 24, 33)), level = high * 2 - 1, around = Mth.sqrt(Math.max(0F, 1 - level * level)), spin = turn + t * 0.06F;
            float bx = module.x + Mth.cos(spin) * around * 5F * shrink, by = module.y + level * 5F * shrink, bz = module.z + Mth.sin(spin) * around * 5F * shrink;
            float far = in < 1F ? 1F - in : out, arc = Mth.sin(far * Mth.PI) * 4F;
            float x = Mth.lerp(far, bx, home.x) + arc * (chance - 0.5F), y = Mth.lerp(far, by, home.y) + arc * 0.7F, z = Mth.lerp(far, bz, home.z) + arc * (0.5F - chance);
            boolean awake = chance < 0.15F || !calm && t > 30 && t < 38;
            float size = (1.5F - 0.5F * far) * (0.6F + 0.4F * shrink);
            pen.grain(x, y, z, size, size, size, awake ? glow : Grains.SLATE, awake, i);
        }
    }

    private Swarm() {}
}
