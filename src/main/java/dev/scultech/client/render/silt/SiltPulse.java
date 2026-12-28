package dev.scultech.client.render.silt;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.client.render.FirstPersonForms;
import dev.scultech.client.render.rivet.RivetPose;
import dev.scultech.client.render.rivet.RivetRenderer;
import dev.scultech.client.render.silt.SiltShape.Piece;
import dev.scultech.registry.ModAttachments;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;

/**
 * A ring of light that runs over somebody from the breastbone to the ends of all limbs, or back: the swarm has taken a module in, or has put its wearer together again.
 * It goes over the bare skin as well, when the suit sleeps below that.
 */
public final class SiltPulse {
    /** Ticks it takes, and how far it goes, see {@link SiltShape#reach}. */
    private static final float LENGTH = 24F, FAR = 41F;

    /** @param back from the limbs to the middle */
    private record Run(long start, boolean back) {}

    /** @param at how far it has come; @param glow of the implant */
    private record Pulse(float at, int glow) {}

    private static final ContextKey<Pulse> KEY = new ContextKey<>(SculTech.id("silt_pulse"));
    private static final Map<Integer, Run> RUNS = new HashMap<>();

    private SiltPulse() {}

    public static void start(Player player, boolean back) {
        RUNS.put(player.getId(), new Run(player.level().getGameTime(), back));
    }

    static void clear() {
        RUNS.clear();
    }

    public static void extract(Player player, AvatarRenderState state) {
        Run run = RUNS.get(player.getId());
        if (run == null) return;
        float t = (player.level().getGameTime() - run.start + state.partialTick) / LENGTH;
        if (t < 0F || t >= 1F) RUNS.remove(player.getId());
        else state.setRenderData(KEY, new Pulse((run.back ? 1F - t : t) * FAR, Grains.glow(ModAttachments.form(player).colours().glow())));
    }

    public static void submitBody(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, PlayerModel model, boolean slim) {
        Pulse pulse = state.getRenderData(KEY);
        if (pulse == null || state.isInvisible) return;
        for (Piece piece : Piece.ALL) submit(pose, collector, light, piece, slim, RivetRenderer.matrix(RivetPose.part(model, piece.limb)), pulse);
    }

    /** On the first person arm. */
    public static void submitArm(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, HumanoidArm side, boolean slim) {
        Pulse pulse = state.getRenderData(KEY);
        if (pulse == null) return;
        ModelPart arm = new ModelPart(List.of(), Map.of()); // only carries the pose
        FirstPersonForms.poseArm(arm, side);
        submit(pose, collector, light, side == HumanoidArm.RIGHT ? Piece.RIGHT_ARM : Piece.LEFT_ARM, slim, RivetRenderer.matrix(arm), pulse);
    }

    private static void submit(PoseStack pose, SubmitNodeCollector collector, int light, Piece piece, boolean slim, Matrix4f at, Pulse pulse) {
        pose.pushPose();
        pose.mulPose(new Matrix4f(at).setTranslation(at.m30() / 16F, at.m31() / 16F, at.m32() / 16F));
        collector.submitCustomGeometry(pose, Grains.TYPE, (last, buffer) -> SiltGrains.ring(new Grains.Pen(last, buffer, light, true), piece, slim, pulse.at, pulse.glow));
        pose.popPose();
    }
}
