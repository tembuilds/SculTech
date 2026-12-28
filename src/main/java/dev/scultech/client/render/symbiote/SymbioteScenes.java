package dev.scultech.client.render.symbiote;

import static dev.scultech.client.render.symbiote.Phase.keys;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.symbiote.Strands.Strand;
import dev.scultech.client.render.symbiote.SymbioteParts.Canvas;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** What only happens in one scene, and hangs on the player. Pixels in the space of a limb. */
final class SymbioteScenes {
    /** The boot waits here when it is hit at 24: RivetMotion holds it 6 pixels outside the left foot. */
    private static final Vector3f BOOT = new Vector3f(7.5F, 9.5F, 0F);

    /** Refused suit: tendrils burst out of the left leg at 20, wind up, and slap at 24. Leg space, +x outwards. */
    static void slap(List<Strand> strands, Matrix4f leg, float t) {
        if (t < 19.2F || t > 29.8F) return;
        float[][] roots = {{2, 2.5F, -0.5F}, {2, 5, 0.8F}, {1.6F, 7.5F, -1.2F}, {1.5F, 4, -1.8F}, {1.2F, 8.5F, 1.6F}};
        for (int i = 0; i < roots.length; i++) {
            float late = t - i * 0.22F, wild = Mth.sin(t * 1.9F + i * 2F), spread = (i - 2) * 1.3F;
            Vector3f root = new Vector3f(roots[i][0], roots[i][1], roots[i][2]);
            // Out, up and back, down on the boot, far through, home.
            Vector3f tip = new Vector3f(
                    keys(late, 19.2F, 2, 20.6F, 9 + i % 3, 22.8F, 7 + i, 24, BOOT.x + 0.5F, 25.4F, 19 - i, 27.5F, 11, 29.4F, 1),
                    keys(late, 19.2F, root.y, 20.6F, 2 - i, 22.8F, -8 + i, 24, BOOT.y - 1.5F + i * 0.6F, 25.4F, 5 + spread, 27.5F, -1 + i, 29.4F, root.y),
                    keys(late, 19.2F, root.z, 20.6F, spread * 1.6F, 22.8F, 4 + spread, 24, spread * 0.6F, 25.4F, -5 + spread, 27.5F, spread * 2, 29.4F, root.z)).add(0, wild * 0.7F, wild * 0.5F);
            // The middle runs ahead when it winds up and drags behind in the blow.
            Vector3f near = new Vector3f(root).add(keys(late, 19.2F, 0, 20.6F, 4, 22.8F, 6.5F, 24, 5, 29, 1), keys(late, 19.2F, 0, 22.8F, -4, 24, -5, 25.4F, 0, 29, 0), 0);
            Vector3f far = new Vector3f(root).lerp(tip, 0.7F).add(keys(late, 20.6F, 2, 22.8F, 6, 23.6F, 5, 24.2F, 1, 29, 0), keys(late, 20.6F, -2, 22.8F, -3, 23.6F, -6, 24.4F, -2, 29, 0), spread * 0.5F);
            Vector3f[] points = Strands.curve(root, near, far, tip, 10, 1F);
            for (Vector3f p : points) leg.transformPosition(p);
            float out = Ease.between(late, 19.2F, 20.2F) * (1F - 0.6F * Ease.between(late, 27F, 29.6F));
            strands.add(new Strand(points, (i < 3 ? 1.05F : 0.7F) * out, (i < 3 ? 0.5F : 0.3F) * out, 0.9F));
        }
    }

    /** First bond, from the hit on: it sits on the chest, holds on with all it has and digs in. */
    static void gripped(Canvas canvas, List<Strand> strands, Matrix4f body, FormVisual visual) {
        float t = visual.frame();
        if (t < 10F || t > 33F) return;
        float in = Ease.smooth(Ease.between(t, 14F, 32F));
        float bite = 0F;
        for (float at : new float[] {12F, 17F, 22F, 27F}) bite = Math.max(bite, SymbiotePose.bump(t, at + 0.6F, 1.6F));
        // Trunk space, front is -z.
        PoseStack pose = canvas.pose();
        canvas.push(new Matrix4f(body).translate(0.3F, 7.5F - 2F * in, -1.6F + 2.6F * in));
        pose.scale(-1F, -1F, 1F);
        float squeeze = (1F + 0.16F * bite) * (1F - 0.55F * in);
        pose.scale(squeeze, squeeze * (1F - 0.12F * bite), squeeze);
        CultureModel.submit(pose, canvas.collector(), canvas.light(), canvas.colour(), 0.95F, visual.age() * 2F, 180F, keys(t, 10, 0.3F, 11.5F, 0.95F, 14, 0.7F), 1F - in, bite > 0.4F ? 0.35F : 1F);
        pose.popPose();

        float[][] ends = {{4.9F, 0.5F, -1}, {-4.9F, 1.2F, -1}, {5, 7, 1.6F}, {-5, 6, 1.8F}, {3.4F, 12, -2.8F}, {-2.8F, 12.4F, -2.8F}, {1.6F, -1.4F, -2.6F}, {-2, -1, -2.8F}};
        for (int i = 0; i < ends.length; i++) {
            float grip = Ease.out(Ease.between(t, 10F + i * 0.3F, 13F + i * 0.5F)), thin = 1F - Ease.between(t, 24F, 32F);
            if (grip <= 0F || thin <= 0F) continue;
            Vector3f end = new Vector3f(ends[i][0], ends[i][1], ends[i][2]);
            Vector3f root = new Vector3f(end).mul(0.25F).add(0.3F, 3F, -2.6F);
            float strain = 0.8F + 0.8F * (1F - bite) + 0.3F * Mth.sin(t * 1.1F + i);
            Vector3f middle = new Vector3f(root).lerp(end, 0.5F);
            middle.z = -3F - strain;
            Vector3f hook = new Vector3f(end).add(end.x * 0.12F, 0, -1.6F);
            Vector3f[] points = Strands.curve(root, middle, hook, end, 7, grip);
            for (Vector3f p : points) body.transformPosition(p);
            strands.add(new Strand(points, 0.8F * thin, 0.4F * thin, 0.7F + 0.3F * bite));
        }
    }

    /** Taking it off: the last of it sits on the left shoulder, has a look at its host, and slips in. */
    static void wisp(Canvas canvas, Matrix4f body, FormVisual visual) {
        float t = visual.frame();
        if (t < 17.5F || t >= 23.9F) return;
        float up = Ease.out(Ease.between(t, 17.5F, 19.6F)), gone = Ease.in(Ease.between(t, 21.9F, 23.9F));
        PoseStack pose = canvas.pose();
        canvas.push(new Matrix4f(body).translate(5.8F - 2F * gone, 1.2F - 1.6F * up + 4.5F * gone, 0F));
        pose.scale(-1F, -1F, 1F);
        float size = up * (1F - 0.75F * gone);
        pose.scale(size, size * (1F + 0.4F * gone), size);
        // Towards the head on its right, and a little to the front so that it can be seen.
        CultureModel.submit(pose, canvas.collector(), canvas.light(), canvas.colour(), 0.45F, visual.age() * 1.6F, -118F, 0F, up * (1F - gone), t > 20.7F && t < 21.5F ? 0.1F : 1F);
        pose.popPose();
    }

    private SymbioteScenes() {}
}
