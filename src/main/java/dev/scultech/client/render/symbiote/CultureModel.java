package dev.scultech.client.render.symbiote;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.symbiote.Strands.Strand;
import dev.scultech.client.render.symbiote.SymbioteParts.Canvas;
import dev.scultech.client.render.symbiote.SymbioteParts.Part;
import dev.scultech.client.render.symbiote.SymbioteShape.Kind;
import dev.scultech.client.render.symbiote.SymbioteShape.Owner;
import dev.scultech.client.render.symbiote.SymbioteShape.Piece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The culture: a symbiote without a body. In the cradle's glass, in the air during the first bond, and as the last wisp on a shoulder. */
public final class CultureModel {
    private static final List<Part> PARTS = SymbioteParts.of(Owner.CULTURE);
    private static final int FEELERS = 6;

    private CultureModel() {}

    /**
     * Stands on 0,0,0 of the pose stack in ordinary block space (+y up, 1 = 1 block). Fully grown about 0.65 wide and 0.6 high, plus feelers.
     *
     * @param colour  0xRRGGBB, any
     * @param growth  0 a drop .. 1 grown. An eye more at every quarter
     * @param age     ticks incl. partial tick; it never stands still
     * @param lookYaw where it looks, in degrees like an entity's yaw (0 = south)
     * @param flatten 0 .. 1 pressed flat against something in front of it, that is in the direction it looks
     */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, int light, int colour, float growth, float age, float lookYaw, float flatten) {
        submit(pose, collector, light, colour, growth, age, lookYaw, flatten, 1F, 1F);
    }

    /** @param feelers 0..1 how far its feelers are out, @param eyes 0 shut .. 1 open */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, int light, int colour, float growth, float age, float lookYaw, float flatten,
                       float feelers, float eyes) {
        growth = Ease.clamp(growth);
        flatten = Ease.clamp(flatten);
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, 180F - lookYaw);
        pose.scale(-1F, -1F, 1F);
        float size = 0.28F + 0.72F * growth;
        // Breathes, wider when lower. Pressed flat it spreads out.
        float breath = Mth.sin(age * 0.11F) * 0.05F + Mth.sin(age * 0.27F) * 0.015F;
        float wide = size * (1F - breath * 0.6F) * (1F + 0.3F * flatten), high = size * (1F + breath) * (1F + 0.22F * flatten);
        pose.translate(0F, 0F, -0.2F * flatten * size); // towards the glass
        pose.scale(wide, high, size * (1F - breath * 0.6F) * (1F - 0.62F * flatten));

        Canvas canvas = new Canvas(pose, collector, light, OverlayTexture.NO_OVERLAY, 0, colour);
        float beat = heartbeat(age, 26F);
        for (Part part : PARTS) {
            Piece p = part.piece();
            float out = Ease.smooth(Ease.between(growth, p.on() - 0.12F, p.on() + 0.08F));
            if (out <= 0.01F) continue;
            int id = p.id().hashCode();
            float wobble = Mth.sin(age * (0.13F + (id & 7) * 0.012F) + id % 13);
            Matrix4f matrix = new Matrix4f().translation(p.x() + wobble * 0.25F, p.y() + Mth.cos(age * 0.1F + id % 7) * 0.25F, p.z());
            matrix.rotateZYX(p.rz() + wobble * 0.05F, p.ry(), p.rx() + (p.kind() == Kind.RIDGE ? wobble * 0.15F : 0F));
            if (p.kind() == Kind.EYE) {
                float open = out * eyes * blink(age, id);
                matrix.scale(out, Math.max(0.12F, open), 1F);
                canvas.solid(part, matrix);
                if (open > 0.2F) canvas.shine(part, matrix, 1F, 0.15F);
            } else {
                float s = out * (1F + 0.04F * wobble);
                matrix.scale(s, s * (1F - 0.05F * wobble), s);
                canvas.solid(part, matrix);
                canvas.shine(part, matrix, 0.45F + 0.55F * beat, 0F);
            }
        }
        if (feelers > 0.02F) Strands.submit(canvas, feelers(age, growth, flatten, feelers, 0.5F + 0.5F * beat));
        pose.popPose();
    }

    private static List<Strand> feelers(float age, float growth, float flatten, float out, float shine) {
        List<Strand> strands = new ArrayList<>();
        for (int i = 0; i < FEELERS; i++) {
            float mine = Ease.between(growth, i * 0.13F, i * 0.13F + 0.2F) * out;
            if (mine <= 0.05F) continue;
            float round = i * Mth.TWO_PI / FEELERS + 0.5F, x = Mth.cos(round), z = Mth.sin(round);
            float slow = age * 0.07F + i * 1.9F;
            // Rises from the crown, feels its way outwards and curls at the end.
            float length = (6.5F + i * 37 % 5) * mine, sway = Mth.sin(slow) * 2.2F, sway2 = Mth.cos(slow * 0.7F) * 2F;
            Vector3f a = new Vector3f(x * 2.2F, -6F, z * 2.2F);
            Vector3f b = new Vector3f(x * 4F, -6F - length * 0.75F, z * 4F);
            Vector3f c = new Vector3f(x * (4F + length * 0.6F) + sway, -5F - length * 0.9F, z * (4F + length * 0.6F) + sway2);
            Vector3f d = new Vector3f(x * (4.5F + length * 0.75F) + sway * 1.7F, -4F - length * 0.35F * (1F + 0.5F * Mth.sin(slow * 1.3F)), z * (4.5F + length * 0.75F) + sway2 * 1.7F);
            if (flatten > 0F) { // they spread over the glass
                for (Vector3f p : new Vector3f[] {b, c, d}) p.z -= 3F * flatten;
            }
            strands.add(new Strand(Strands.curve(a, b, c, d, 7, 1F), 0.75F, 0.28F, shine));
        }
        return strands;
    }

    /** 1 = open. Now and then, every eye by itself. */
    static float blink(float age, int id) {
        float phase = (age + (id & 31) * 2.3F) % (84F + (id >> 5 & 31));
        return phase < 5F ? Math.abs(phase - 2.5F) / 2.5F : 1F;
    }

    /** 0..1, a double knock at the start of every period. */
    static float heartbeat(float age, float period) {
        float t = Mth.positiveModulo(age, period);
        return Math.max(knock(t), 0.65F * knock(t - 5.5F));
    }

    private static float knock(float t) {
        if (t < 0F) return 0F;
        return t < 1.5F ? t / 1.5F : (float) Math.exp(-(t - 1.5F) * 0.32F);
    }
}
