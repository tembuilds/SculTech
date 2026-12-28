package dev.scultech.client.render.silt;

import dev.scultech.client.ability.CutterDrawing;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.silt.Grains.Pen;
import dev.scultech.client.render.silt.SiltShape.Piece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** The single nanobots on and around a worn SILT, each limb in its own space of pixels. What lies flat is {@link SiltBody}. All of it a function of time, nothing is remembered. */
final class SiltGrains {
    /** Somewhere on the shell. n: outwards; b: the way it came. */
    private record Cell(float x, float y, float z, float nx, float ny, float nz, float bx, float by, float bz, float reach, float chance) {}

    private static final float STEP = 1.34F;
    /** Ticks and pixels that a grain runs ahead of the skin. */
    private static final float AHEAD = 6F, HOP = 5F;
    /** [slim][piece] */
    @SuppressWarnings("unchecked")
    private static final List<Cell>[][] CELLS = new List[2][Piece.ALL.size()];


    static {
        for (int slim = 0; slim < 2; slim++) {
            for (Piece piece : Piece.ALL) CELLS[slim][piece.ordinal()] = new ArrayList<>();
            for (SiltShape.Box box : SiltShape.worn(slim == 1, false, 1F)) if (box.layer() == SiltShape.Layer.SHELL) cover(CELLS[slim][box.piece().ordinal()], box);
        }
    }

    private static void cover(List<Cell> cells, SiltShape.Box box) {
        float g = box.grow(), x0 = box.x() - g, y0 = box.y() - g, z0 = box.z() - g, x1 = box.x() + box.w() + g, y1 = box.y() + box.h() + g, z1 = box.z() + box.d() + g;
        int nx = Math.round((x1 - x0) / STEP), ny = Math.round((y1 - y0) / STEP), nz = Math.round((z1 - z0) / STEP);
        for (int j = 0; j < ny; j++) {
            float y = y0 + (j + 0.5F) * (y1 - y0) / ny;
            for (int i = 0; i < nx; i++) {
                float x = x0 + (i + 0.5F) * (x1 - x0) / nx;
                cell(cells, box.piece(), x, y, z0, 0, 0, -1);
                cell(cells, box.piece(), x, y, z1, 0, 0, 1);
            }
            for (int i = 0; i < nz; i++) {
                float z = z0 + (i + 0.5F) * (z1 - z0) / nz;
                cell(cells, box.piece(), x0, y, z, -1, 0, 0);
                cell(cells, box.piece(), x1, y, z, 1, 0, 0);
            }
        }
        for (int i = 0; i < nx; i++) for (int j = 0; j < nz; j++) {
            float x = x0 + (i + 0.5F) * (x1 - x0) / nx, z = z0 + (j + 0.5F) * (z1 - z0) / nz;
            cell(cells, box.piece(), x, y0, z, 0, -1, 0);
            cell(cells, box.piece(), x, y1, z, 0, 1, 0);
        }
    }

    private static void cell(List<Cell> cells, Piece piece, float x, float y, float z, float nx, float ny, float nz) {
        float reach = SiltShape.reach(piece, x, y, z), d = 0.3F;
        // Down the slope of the ticks, but along the skin.
        Vector3f back = new Vector3f(reach - SiltShape.reach(piece, x + d, y, z), reach - SiltShape.reach(piece, x, y + d, z), z < -3.9F && piece == Piece.HEAD ? 0F : reach - SiltShape.reach(piece, x, y, z + d));
        back.sub(new Vector3f(nx, ny, nz).mul(back.dot(nx, ny, nz)));
        if (back.lengthSquared() > 1.0E-6F) back.normalize();
        int seed = cells.size() + 977 * piece.ordinal();
        cells.add(new Cell(x, y, z, nx, ny, nz, back.x, back.y, back.z, reach, CutterDrawing.hash(seed, 7)));
    }

    /** The edge of the skin while it spreads or flows back: raised, and always on the move. upTo: tick, as in {@link SiltShape#reach}. */
    static void front(Pen pen, Piece piece, boolean slim, float upTo, int glow) {
        List<Cell> cells = CELLS[slim ? 1 : 0][piece.ordinal()];
        for (int i = 0; i < cells.size(); i++) {
            Cell cell = cells.get(i);
            float from = Math.max(0F, cell.reach - AHEAD + 2F * cell.chance), t = (upTo - from) / (cell.reach + 1.5F - from);
            if (t <= 0F || t >= 1F || cell.chance > 0.75F) continue;
            float far = HOP * (1F - Ease.smooth(t)), up = 0.2F + 1.7F * Mth.sin(t * Mth.PI) * (0.4F + 0.8F * cell.chance), size = (0.6F + 0.8F * t) * (1F - 0.5F * Ease.between(t, 0.85F, 1F));
            boolean awake = CutterDrawing.hash(i, 8) < 0.16F;
            pen.grain(cell.x + cell.bx * far + cell.nx * up, cell.y + cell.by * far + cell.ny * up, cell.z + cell.bz * far + cell.nz * up, size, awake ? glow : Grains.slate(cell.chance), awake, i);
        }
    }

    /** Knocked off by a blow: out, down, and gone. since: ticks */
    static void burst(Pen pen, Piece piece, boolean slim, float since, float thick, int glow, int seed) {
        List<Cell> cells = CELLS[slim ? 1 : 0][piece.ordinal()];
        int count = Math.round((piece == Piece.CHEST ? 9 : 4) * (0.4F + 0.6F * thick));
        for (int i = 0; i < count; i++) {
            int one = seed * 31 + piece.ordinal() * 17 + i;
            Cell cell = cells.get((int) (CutterDrawing.hash(one, 3) * (cells.size() - 1)));
            float life = 8F + 7F * CutterDrawing.hash(one, 4);
            if (since >= life) continue;
            float out = 7F * Ease.out(since / life) * (0.4F + CutterDrawing.hash(one, 5)), fall = 0.05F * since * since, size = 1.1F * (1F - 0.7F * since / life);
            boolean awake = i % 4 == 0;
            pen.grain(cell.x + cell.nx * out, cell.y + cell.ny * out + fall, cell.z + cell.nz * out, size, awake ? glow : Grains.slate(cell.chance), awake, one);
        }
    }

    /** A band of light across the limb, where the swarm gets at that tick of {@link SiltShape#reach}, with a dark edge of grains that it stirs up. */
    static void ring(Pen pen, Piece piece, boolean slim, float at, int glow) {
        List<Cell> cells = CELLS[slim ? 1 : 0][piece.ordinal()];
        for (int i = 0; i < cells.size(); i++) {
            Cell cell = cells.get(i);
            float off = Math.abs(cell.reach - at);
            if (off > 3.2F || off > 1.6F && cell.chance > 0.4F) continue;
            boolean awake = off < 1.9F;
            float up = 0.25F + 0.9F * (1F - off / 3.2F) * (0.5F + cell.chance), size = awake ? 1.45F - 0.3F * off : 0.8F;
            pen.grain(cell.x + cell.nx * up, cell.y + cell.ny * up, cell.z + cell.nz * up, size, awake ? glow : Grains.slate(cell.chance), awake, i);
        }
    }


    /**
     * What carries them: a stream of grains out of the palms, the soles and the back, without any nozzle.
     *
     * @param length pixels
     */
    static void stream(Pen pen, Vector3f at, Vector3f way, float wide, float length, int count, float age, int glow, int seed) {
        Vector3f side = Math.abs(way.x) > 0.8F ? new Vector3f(0F, 0F, 1F) : new Vector3f(1F, 0F, 0F), other = new Vector3f(way).cross(side).normalize();
        side = new Vector3f(other).cross(way);
        for (int i = 0; i < count; i++) {
            float a = CutterDrawing.hash(seed + i, 21), b = CutterDrawing.hash(seed + i, 22), pace = 0.085F + 0.06F * a, clock = age * pace + b, t = clock - (float) Math.floor(clock);
            int one = seed + i * 7 + (int) Math.floor(clock) * 131;
            float turn = CutterDrawing.hash(one, 23) * Mth.TWO_PI + t * 2.5F, off = wide * (0.35F + 0.65F * CutterDrawing.hash(one, 24)) * (1F - 0.35F * t + 0.9F * t * t), far = t * length * (0.6F + 0.4F * a) + 0.2F;
            float x = Mth.cos(turn) * off, y = Mth.sin(turn) * off, size = (1.25F - 0.85F * t) * (0.7F + 0.5F * b);
            boolean awake = CutterDrawing.hash(one, 25) < 0.42F - 0.2F * t;
            pen.grain(at.x + way.x * far + side.x * x + other.x * y, at.y + way.y * far + side.y * x + other.y * y, at.z + way.z * far + side.z * x + other.z * y, size, awake ? glow : Grains.slate(a), awake, one);
        }
    }

    private SiltGrains() {}
}
