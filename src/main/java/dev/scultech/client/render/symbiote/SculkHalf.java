package dev.scultech.client.render.symbiote;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.client.render.symbiote.Strands.Strand;
import dev.scultech.client.render.symbiote.SymbioteParts.Canvas;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What moves by itself on the left half of a SculTech suit: two tendrils on the back, which trail behind in flight, and two feelers on the head. */
public final class SculkHalf {
    /** @param turn from the way the chains were reckoned to the way the body is drawn, radians */
    private record Chains(Vector3f[][] points, float turn) {}

    private static final ContextKey<Chains> KEY = new ContextKey<>(SculTech.id("sculk_half"));

    private SculkHalf() {}

    /** After everything that turns the body. */
    public static void extract(Player player, AvatarRenderState state) {
        Vector3f[][] points = Tendrils.shown(player, state.partialTick);
        if (points == null || points.length != Tendrils.kinds(FormType.SCULTECH).length) return; // not yet ticked in this suit
        state.setRenderData(KEY, new Chains(points, Mth.wrapDegrees(Mth.rotLerp(state.partialTick, player.yBodyRotO, player.yBodyRot) - state.bodyRot) * Mth.DEG_TO_RAD));
    }

    /**
     * @param body and head in pixels, in the model space of the player; @param turned how flying has turned all of it, fast: 0..1, lying in the air
     * @param out   0..1, how much of them is there; @param shine 0..1, of their veins
     */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, int outline, AvatarRenderState state, Matrix4f body, Matrix4f head, Quaternionf turned, float fast, float out, float feelers, float shine) {
        Chains chains = state.getRenderData(KEY);
        Tendrils.Kind[] kinds = Tendrils.kinds(FormType.SCULTECH);
        Vector3f[][] all = chains == null ? Tendrils.still(FormType.SCULTECH, state.ageInTicks) : chains.points;
        Quaternionf back = new Quaternionf(turned).conjugate().rotateY(chains == null ? 0F : chains.turn);
        List<Strand> strands = new ArrayList<>();
        for (int i = 0; i < kinds.length && out > 0.03F; i++) {
            Vector3f[] chain = all[i], points = new Vector3f[chain.length];
            Vector3f root = body.transformPosition(new Vector3f(kinds[i].x(), kinds[i].y(), kinds[i].z()));
            for (int k = 0; k < points.length; k++) {
                float at = k * out;
                Vector3f p = new Vector3f(chain[(int) at]).lerp(chain[Math.min(chain.length - 1, (int) at + 1)], at - (int) at).sub(chain[0]);
                // Above the legs, or they would trail inside them.
                p.y -= fast * (0.75F * k + 0.14F * k * Mth.sin(state.ageInTicks * 0.7F - k * 0.9F + 2F * i));
                points[k] = back.transform(p).add(root);
            }
            strands.add(new Strand(points, kinds[i].thick() * (0.4F + 0.6F * out), kinds[i].thick() * 0.35F, shine, false));
        }
        if (feelers > 0.03F) for (int i = 0; i < 2; i++) {
            // One in front of the other, curled up over the skull.
            float sway = Mth.sin(state.ageInTicks * 0.07F + i * 2.3F), z = i == 0 ? -1.6F : 1.7F, high = i == 0 ? 1F : 0.72F;
            Vector3f[] points = Strands.curve(new Vector3f(2.6F + 0.5F * i, -8.2F, z), new Vector3f(3.2F + 0.7F * i, -11.5F * high, z - 0.4F),
                    new Vector3f(5.6F + 0.5F * sway, -14F * high, z + 0.8F + 0.4F * sway), new Vector3f(6.9F + 0.7F * sway, -11.4F * high, z + 1.5F + 0.9F * sway), 7, feelers);
            for (Vector3f point : points) head.transformPosition(point);
            strands.add(new Strand(points, 0.55F, 0.28F, shine, false));
        }
        Strands.submit(new Canvas(pose, collector, light, overlay, outline, Genome.DEFAULT_COLOUR), strands);
    }
}
