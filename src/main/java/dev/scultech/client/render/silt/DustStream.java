package dev.scultech.client.render.silt;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.ModConfig;
import dev.scultech.client.ability.CutterDrawing;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** What a SILT shoots instead of a laser: fine grains of its swarm in the colours of the suit, out of the hand and off whatever they hit. A function of time, nothing is remembered. */
public final class DustStream {
    /** Grains for each block of the way. */
    private static final int DENSE = 64;

    /** @param own seen from their own eyes; @param base and @param glow 0xRRGGBB; @param reach pixels, at most; @param warm 0..1 how far the damage has risen; @param age ticks */
    public record Stream(int id, boolean own, Vec3 hand, Vec3 end, boolean solid, @Nullable Direction face, int base, int glow, float reach, float warm, float age, int light) {
        public Stream {
            if (base == 0) base = Grains.SLATE;
            base &= 0xFFFFFF;
            glow = Grains.glow(glow);
        }
    }

    /** @param end from the hand, blocks */
    public static void draw(SubmitNodeCollector collector, PoseStack pose, Stream stream, Vector3f end) {
        float length = end.length() * 16F;
        if (length < 4F) return;
        boolean calm = ModConfig.CLIENT.lessFlashing.get();
        Vector3f way = new Vector3f(end).normalize(), side = Math.abs(way.y) > 0.95F ? new Vector3f(1F, 0F, 0F) : new Vector3f(way.z, 0F, -way.x).normalize(), up = new Vector3f(way).cross(side).normalize();
        side = new Vector3f(up).cross(way);
        Vector3f u = side;
        collector.submitCustomGeometry(pose, Grains.TYPE, (last, buffer) -> {
            Grains.Pen pen = new Grains.Pen(last, buffer, stream.light, false);
            fly(pen, stream, way, u, up, length, calm);
            if (stream.solid) bounce(pen, stream, end, way, calm);
        });
    }

    /** Every grain keeps its lane. Those that would be behind the target are not drawn, so none jumps when that moves. */
    private static void fly(Grains.Pen pen, Stream stream, Vector3f way, Vector3f u, Vector3f v, float length, boolean calm) {
        float first = stream.own ? 9F : 2F, begun = stream.age * 30F; // the stream has to get there first
        int count = Math.round(stream.reach / 16F * DENSE);
        for (int i = 0; i < count; i++) {
            float a = CutterDrawing.hash(i, 91), b = CutterDrawing.hash(i, 92), c = CutterDrawing.hash(i, 93);
            float gone = a + stream.age * (calm ? 5F : 22F + 8F * b) / stream.reach, at = (gone - (float) Math.floor(gone)) * stream.reach;
            if (at < first || at > length || at > begun) continue;
            float wide = (0.7F + 3.6F * Math.min(1F, at / 120F)) * Mth.sqrt(c), turn = b * Mth.TWO_PI + at * 0.02F;
            float x = Mth.cos(turn) * wide + 0.6F * Mth.sin(at * 0.07F + a * 30F), y = Mth.sin(turn) * wide + 0.6F * Mth.cos(at * 0.06F + c * 30F);
            float d = CutterDrawing.hash(i, 90);
            boolean awake = d < 0.22F + 0.2F * stream.warm;
            pen.grain(way.x * at + u.x * x + v.x * y, way.y * at + u.y * x + v.y * y, way.z * at + u.z * x + v.z * y, (0.35F + 0.5F * c * a + 0.2F * b) * Math.min(1F, 0.45F + at / 60F), awake ? stream.glow : Grains.shade(stream.base, c), awake, i);
        }
    }

    /** They spring off, and fall. */
    private static void bounce(Grains.Pen pen, Stream stream, Vector3f end, Vector3f way, boolean calm) {
        Vector3f out = stream.face == null ? new Vector3f(way).negate() : new Vector3f(stream.face.getStepX(), stream.face.getStepY(), stream.face.getStepZ());
        for (int i = 0; i < (calm ? 30 : 90); i++) {
            float clock = stream.age * (calm ? 0.04F : 0.11F) + CutterDrawing.hash(i, 94), t = clock - (float) Math.floor(clock);
            int one = i * 463 + (int) Math.floor(clock) * 71;
            float far = (4F + 12F * CutterDrawing.hash(one, 95)) * t, a = CutterDrawing.hash(one, 96) * 2F - 1F, b = CutterDrawing.hash(one, 97) * 2F - 1F, c = CutterDrawing.hash(one, 98) * 2F - 1F;
            boolean awake = CutterDrawing.hash(one, 99) < 0.45F * (1F - t);
            pen.grain(end.x * 16F + (out.x * 0.7F + a) * far + out.x * 0.5F, end.y * 16F + (out.y * 0.7F + b) * far + out.y * 0.5F - 6F * t * t, end.z * 16F + (out.z * 0.7F + c) * far + out.z * 0.5F, 0.9F * (1F - 0.6F * t),
                    awake ? stream.glow : Grains.shade(stream.base, Math.abs(a)), awake, i);
        }
    }

    private DustStream() {}
}
