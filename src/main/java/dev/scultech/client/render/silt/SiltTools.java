package dev.scultech.client.render.silt;

import dev.scultech.client.ability.CutterDrawing;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.silt.Grains.Pen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;

/** What the Nano Combat Kit and the Nano Multitool make of the hand: grain by grain out of the arm, and back into it. In pixels: a tool points down its y, with its edge to -z; the shield faces -z. */
final class SiltTools {
    enum Tool { BLADE, PICK, AXE, SHOVEL, HOE, SHEARS }

    /** order: 0..1, when it gets there. rim: gives light. */
    private record Cell(float x, float y, float z, float w, float h, float d, float order, boolean rim, float chance) {}

    private static final List<Cell> BLADE = new ArrayList<>(), PICK = new ArrayList<>(), AXE = new ArrayList<>(), SHOVEL = new ArrayList<>(), HOE = new ArrayList<>(), SHEARS = new ArrayList<>(), SHIELD = new ArrayList<>();
    /** Half of the shield, pixels. */
    private static final float WIDE = 7.6F, HIGH = 9.4F;

    static {
        // One edge, a little curved, and broken at the back as if it were still arriving.
        for (int y = -1; y < 14; y++) {
            float bow = 0.012F * y * y, tip = y < 10 ? 0F : (y - 9) * 0.55F, front = -1.9F + bow * 0.4F + tip * 0.35F, back = 1.3F - bow - tip * 0.75F;
            for (float z = front; z < back; z += 1F) {
                float deep = Math.min(1F, back - z);
                boolean edge = z == front;
                if (deep < 0.3F || !edge && z + 1F >= back && CutterDrawing.hash(y, 61) < 0.3F) continue;
                add(BLADE, 0F, y + 0.5F, z + deep / 2, edge ? 0.5F : 1F, 1F, deep, (y + 1) / 15F, edge && y > 0);
            }
        }
        for (int y = -1; y < 5; y++) for (int side = -1; side <= 1; side += 2) add(PICK, 0F, y + 0.5F, side * 0.55F, 1.5F, 1F, 1.1F, (y + 1) / 14F, false);
        for (int z = -8; z < 8; z++) { // the head, bent back towards the arm at both ends
            float far = Math.abs(z + 0.5F) / 7.5F, y = 6.2F - 3.4F * far * far, thick = 2.1F - 1.2F * far;
            add(PICK, 0F, y, z + 0.5F, thick, thick + 0.3F, 1.02F, 0.4F + 0.6F * far, far > 0.72F);
            if (far < 0.45F) add(PICK, 0F, y + 1.35F, z + 0.5F, 1F, 0.7F, 1.02F, 0.45F + 0.5F * far, (z & 1) == 0);
        }
        handle(AXE, 8);
        for (int z = 1; z <= 5; z++) for (int y = 1; y <= 10; y++) { // wider towards the edge
            if (Math.abs(y - 5.5F) > 1.1F + 0.62F * z) continue;
            add(AXE, 0F, y, -z - 0.3F, z == 5 ? 0.6F : 1.3F - 0.12F * z, 1F, 1F, 0.35F + 0.12F * z, z == 5);
        }
        add(AXE, 0F, 5F, 1.4F, 1.6F, 2F, 1F, 0.5F, false);
        handle(SHOVEL, 5);
        for (int y = 5; y <= 11; y++) for (int z = -2; z <= 2; z++) {
            boolean tip = y == 11 || y == 10 && Math.abs(z) == 2;
            if (y == 11 && Math.abs(z) == 2) continue;
            add(SHOVEL, 0.25F * (2 - Math.abs(z)), y + 0.5F, z, 0.8F, 1F, 1F, (y + 1) / 13F, tip);
        }
        handle(HOE, 8);
        for (int z = 1; z <= 5; z++) for (int y = 0; y < (z == 5 ? 3 : z == 4 ? 2 : 1); y++) add(HOE, 0F, 7.6F + y, -z - 0.2F, 1.5F - 0.15F * z, 1F, 1F, 0.45F + 0.1F * z, z == 5 || y > 0);
        add(HOE, 0F, 7.6F, 1.2F, 1.4F, 1F, 1F, 0.45F, false);
        for (int side = -1; side <= 1; side += 2) {
            for (int y = -1; y < 4; y++) add(SHEARS, 0F, y + 0.5F, side * (y == -1 || y == 3 ? 1.2F : 2.1F), 1.2F, 1F, 1F, (y + 1) / 13F, false);
            for (int y = 4; y < 12; y++) add(SHEARS, side * 0.3F, y + 0.5F, side * (0.35F + 0.26F * (y - 4)), 0.6F, 1F, y < 9 ? 1.5F : y < 11 ? 1.1F : 0.7F, (y + 1) / 13F, y > 5 && (y & 1) == 0 || y == 11);
        }
        for (int i = -4; i <= 4; i++) for (int j = -5; j <= 5; j++) {
            float x = i * 1.9F, y = j * 1.9F, far = x * x / (WIDE * WIDE) + y * y / (HIGH * HIGH);
            if (far > 1.06F) continue;
            boolean rim = far > 0.72F, gap = !rim && CutterDrawing.hash(i * 31 + j, 62) < 0.1F;
            if (!gap) add(SHIELD, x, y, 2.6F * far, 1.72F, 1.72F, 0.8F, 0.75F * Mth.sqrt(far), rim && (i + j & 1) == 0);
        }
    }

    private static void handle(List<Cell> cells, int length) {
        for (int y = -1; y < length; y++) for (int side = -1; side <= 1; side += 2) add(cells, 0F, y + 0.5F, side * 0.55F, 1.3F, 1F, 1.1F, (y + 1) / 14F, false);
    }

    private static void add(List<Cell> cells, float x, float y, float z, float w, float h, float d, float order, boolean rim) {
        cells.add(new Cell(x, y, z, w, h, d, Math.clamp(order, 0F, 1F), rim, CutterDrawing.hash(cells.size(), 60)));
    }

    /** 0..1: how far a cell has come. */
    private static float there(Cell cell, float out) {
        return Ease.smooth(Math.clamp(out * 1.6F - cell.order * 0.6F, 0F, 1F));
    }

    /** @param out 0..1; @param base 0xRRGGBB of the grains without light */
    static void tool(Pen pen, Tool tool, float out, float age, int base, int glow) {
        List<Cell> cells = switch (tool) {
            case BLADE -> BLADE;
            case PICK -> PICK;
            case AXE -> AXE;
            case SHOVEL -> SHOVEL;
            case HOE -> HOE;
            case SHEARS -> SHEARS;
        };
        for (int i = 0; i < cells.size(); i++) {
            Cell cell = cells.get(i);
            float t = there(cell, out);
            if (t <= 0F) continue;
            float loose = 1F - t, turn = cell.chance * Mth.TWO_PI * 3F + age * 0.4F, stir = 0.05F * Mth.sin(age * 0.35F + cell.chance * 40F), size = 0.45F + 0.55F * t;
            // From the skin of the forearm, once around it on the way.
            float x = Mth.lerp(t, Mth.cos(turn) * 2.4F, cell.x) + stir, y = Mth.lerp(t, -5F * cell.chance, cell.y), z = Mth.lerp(t, Mth.sin(turn) * 2.4F, cell.z);
            boolean awake = cell.rim || loose > 0.05F && cell.chance < 0.3F;
            pen.grain(x, y, z, cell.w * size, cell.h * size, cell.d * size, awake ? glow : Grains.shade(base, cell.chance), awake, i);
        }
    }

    /** @param hit ticks since it was struck; @param strength of the light, less where that is not wanted */
    static void shield(Pen pen, float out, float hit, float age, int base, int glow) {
        float wave = hit * 1.5F;
        for (int i = 0; i < SHIELD.size(); i++) {
            Cell cell = SHIELD.get(i);
            float t = there(cell, out);
            if (t <= 0F) continue;
            float far = Mth.sqrt(cell.x * cell.x + cell.y * cell.y), struck = hit > 9F ? 0F : Math.max(0F, 1F - Math.abs(far - wave) / 2.5F) * (1F - hit / 9F);
            float stir = 0.12F * Mth.sin(age * 0.3F + cell.chance * 40F), size = (0.4F + 0.6F * t) * (1F - 0.15F * struck);
            float x = Mth.lerp(t, (cell.chance - 0.5F) * 4F, cell.x), y = Mth.lerp(t, 3F + 3F * cell.chance, cell.y), z = Mth.lerp(t, 5F, cell.z) + stir + 1.8F * struck;
            boolean awake = cell.rim || struck > 0.35F || t < 0.95F && cell.chance < 0.3F;
            pen.grain(x, y, z, cell.w * size, cell.h * size, cell.d, awake ? glow : Grains.shade(base, cell.chance), awake, i);
        }
    }

    private SiltTools() {}
}
