package dev.scultech.client.render.symbiote;

import static dev.scultech.client.render.symbiote.Phase.keys;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.SculTech;
import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.SceneCamera;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.symbiote.Strands.Strand;
import dev.scultech.client.render.symbiote.SymbioteParts.Canvas;
import dev.scultech.form.FormState;
import dev.scultech.form.Forms;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Vector3f;

/**
 * What passes between a cradle and a player: the leap of the first bond and the strands of severance. Drawn in the world, so that it is there in
 * first person too. While such a scene runs the creature in the glass is ours as well: CradleRenderer leaves it out (CultureMood.acting).
 */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
final class SymbioteWorld {
    /** The glass above the basin: where the creature sits, relative to the cradle's lower block. */
    private static final Vec3 SEAT = new Vec3(0.5, 17.2 / 16, 0.5);

    /** From here on it is the cradle again that owns it, see Forms.SEVERED. */
    private static final float SEVERED = Forms.SEVERED;

    /** @param chest of the player, @param front unit vector the body faces */
    private record Act(SceneType type, float t, Vec3 seat, Vec3 chest, Vec3 front, int light, int colour, float age) {}

    private static final ContextKey<List<Act>> KEY = new ContextKey<>(SculTech.id("symbiote_acts"));

    /** Jolts of the camera that no sound goes with, as {tick, degrees}. The beats of SceneType have none for a symbiote. */
    private static final Map<SceneType, float[][]> JOLTS = Map.of(
            SceneType.SYMBIOTE_MANIFEST, jolts(0),
            SceneType.SYMBIOTE_FIRST_BOND, jolts(30),
            SceneType.SYMBIOTE_RETRACT, new float[][] {{4, 0.6F}, {16, 0.4F}},
            SceneType.REFUSE_SUIT, new float[][] {{20, 0.6F}},
            SceneType.SEVERANCE, new float[][] {{9, 0.8F}, {40, 1F}, {82, 1.2F}});
    private static float joltedAt = Float.NaN;
    private static Scene jolted;

    private static float[][] jolts(int start) {
        List<float[]> all = new ArrayList<>();
        if (start > 0) for (float[] bite : new float[][] {{3, 0.5F}, {10, 2.4F}, {12, 0.9F}, {17, 0.9F}, {22, 1.1F}, {27, 1.1F}}) all.add(bite);
        for (int ridge = 15; ridge <= 22; ridge++) all.add(new float[] {start + ridge, 0.35F});
        for (float[] face : new float[][] {{35, 0.7F}, {38, 0.8F}, {41, 0.9F}, {44, 1.4F}, {48, 0.9F}}) all.add(new float[] {start + face[0], face[1]});
        return all.toArray(new float[0][]);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Player player = Minecraft.getInstance().player;
        Scene scene = player == null ? null : ModAttachments.form(player).scene().orElse(null);
        float now = scene == null ? Float.NaN : scene.frame(player.level().getGameTime(), 0F), before = joltedAt;
        if (scene != null && scene.equals(jolted) && now < before) return; // a slow server set the clock back
        jolted = scene;
        joltedAt = now;
        if (scene == null || !(now > before) || !JOLTS.containsKey(scene.type())) return;
        for (float[] jolt : JOLTS.get(scene.type())) if (before < jolt[0] && now >= jolt[0]) SceneCamera.kick(jolt[1]);
    }

    @SubscribeEvent
    static void extract(ExtractLevelRenderStateEvent event) {
        List<Act> acts = null;
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (Player player : event.getLevel().players()) {
            FormState form = ModAttachments.form(player);
            Scene scene = form.scene().orElse(null);
            if (scene == null || scene.machine().isEmpty() || form.genome().isEmpty()) continue;
            if (scene.type() != SceneType.SYMBIOTE_FIRST_BOND && scene.type() != SceneType.SEVERANCE) continue;
            BlockPos cradle = scene.machine().get();
            FormVisual visual = FormVisual.of(form, event.getLevel().getGameTime(), partial, player.tickCount + partial, 0F, 0F);
            float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD, t = visual.frame();
            boolean ownEyes = player == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
            Vec3 front = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
            Vec3 chest = player.getPosition(partial);
            if (scene.type() == SceneType.SEVERANCE) {
                chest = chest.add(0, 1.2 - 0.52 * keys(t, 0, 0, 9, 1, 88, 1, 99, 0), 0).add(front.scale(0.12 + 0.1 * keys(t, 38, 0, 46, 1, 80, 1, 84, 0)));
            } else {
                chest = chest.add(0, ownEyes ? 1.32 : 1.12, 0).add(front.scale(0.22));
            }
            if (acts == null) acts = new ArrayList<>();
            acts.add(new Act(scene.type(), t, Vec3.atLowerCornerOf(cradle).add(SEAT), chest, front,
                    LightCoordsUtil.getLightCoords(event.getLevel(), cradle.above()), form.genome().get().colour(), visual.age()));
        }
        if (acts != null) event.getRenderState().setRenderData(KEY, acts);
    }

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        List<Act> acts = event.getLevelRenderState().getRenderData(KEY);
        if (acts == null) return;
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = event.getPoseStack();
        for (Act act : acts) {
            pose.pushPose();
            pose.translate(act.seat.subtract(camera));
            Canvas canvas = new Canvas(pose, event.getSubmitNodeCollector(), act.light, OverlayTexture.NO_OVERLAY, 0, act.colour);
            if (act.type == SceneType.SEVERANCE) severance(canvas, act);
            else leap(canvas, act);
            pose.popPose();
        }
    }

    /** About as big as CradleRenderer shows it, with its feelers drawn in: they would reach through the glass. */
    private static void inGlass(Canvas canvas, Act act, float growth, float yaw, float flatten, float eyes) {
        PoseStack pose = canvas.pose();
        pose.pushPose();
        pose.scale(0.74F, 0.74F, 0.74F);
        CultureModel.submit(pose, canvas.collector(), canvas.light(), canvas.colour(), growth, act.age * 2F, yaw, flatten, 0.22F, eyes);
        pose.popPose();
    }

    private static float yawTo(Vec3 way) {
        return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    /** 0-4 it throws itself at the glass twice, 4-10 it is out and across, thinner the faster it goes. */
    private static void leap(Canvas canvas, Act act) {
        float t = act.t;
        if (t >= 10.2F) return;
        Vec3 way = act.chest.subtract(act.seat);
        float yaw = yawTo(way);
        PoseStack pose = canvas.pose();
        if (t < 4F) {
            float throwing = Math.max(SymbiotePose.bump(t, 1.1F, 0.9F), SymbiotePose.bump(t, 3.3F, 0.9F));
            pose.pushPose();
            pose.translate(new Vec3(way.x, 0, way.z).normalize().scale(0.14 * throwing - 0.06 * (1 - throwing)).add(0, 0.04 * throwing, 0));
            inGlass(canvas, act, 1F, yaw, 0.95F * throwing, 1F);
            pose.popPose();
            return;
        }
        float s = Ease.between(t, 4F, 10F), at = 0.35F * s + 0.65F * s * s;
        Vec3 here = arc(way, at);
        Vec3 speed = arc(way, Math.min(1F, at + 0.05F)).subtract(arc(way, Math.max(0F, at - 0.05F)));
        float pitch = (float) Math.toDegrees(Math.atan2(speed.y, speed.horizontalDistance()));
        float size = 0.74F + 0.12F * s, stretch = 1F + 0.55F * Mth.sin(s * Mth.PI);
        pose.pushPose();
        pose.translate(here);
        pose.rotateDegrees(Axis.YP, -yaw);
        pose.rotateDegrees(Axis.XP, -pitch);
        pose.scale(size / Mth.sqrt(stretch), size / Mth.sqrt(stretch), size * stretch);
        pose.translate(0F, -0.26F, 0F); // turns around its middle
        CultureModel.submit(pose, canvas.collector(), canvas.light(), canvas.colour(), 1F, act.age * 3F, 0F, 0F, 0.22F + 0.78F * Ease.between(t, 4F, 6F), 1F);
        pose.popPose();

        // Threads that still hold on to the basin, until they snap at 8.
        List<Strand> strands = new ArrayList<>();
        float held = 1F - Ease.between(t, 8F, 9.6F), thin = 1F - 0.5F * s;
        for (int i = 0; i < 4 && held > 0F; i++) {
            Vec3 side = new Vec3(Math.cos(i * 1.7), 0, Math.sin(i * 1.7)).scale(0.2);
            Vector3f from = px(side), to = px(here), sag = px(way.scale(at * 0.5).add(side.x * 0.6, -0.12 - 0.05 * i + 0.3 * s, side.z * 0.6));
            Vector3f[] points = Strands.curve(to, new Vector3f(sag).lerp(to, 0.4F), new Vector3f(sag).lerp(from, 0.4F), from, 9, held);
            strands.add(new Strand(points, 1.1F * thin, 0.5F * thin, 0.9F));
        }
        // Reaching for the chest, ahead of itself.
        for (int i = 0; i < 5; i++) {
            float ahead = Ease.smooth(Ease.between(t, 5F, 8.5F));
            if (ahead <= 0F) break;
            Vec3 across = act.front.yRot(Mth.HALF_PI).scale((i - 2) * 0.1);
            Vec3 goal = here.lerp(way.add(across.scale(1.6)).add(0, (i % 2) * 0.24 - 0.1, 0), 0.75 * ahead);
            Vec3 bow = here.lerp(goal, 0.5).add(across.scale(1.8)).add(0, i % 2 * 0.25 - 0.05, 0);
            strands.add(new Strand(Strands.curve(px(here), px(bow), px(bow.lerp(goal, 0.5)), px(goal), 7, 1F), 1F, 0.35F, 1F));
        }
        Strands.submit(canvas, strands);
    }

    private static Vec3 arc(Vec3 way, float s) {
        return way.scale(s).add(0, 0.42 * Math.sin(s * Math.PI) + 0.26 * (1 - s), 0);
    }

    /** 40-80 it flows out of the chest into the glass and grows there. */
    private static void severance(Canvas canvas, Act act) {
        float t = act.t;
        if (t < 40F) return;
        Vec3 way = act.chest.subtract(act.seat);
        float yaw = yawTo(way), there = Ease.smooth(Ease.between(t, 46F, SEVERED));
        PoseStack pose = canvas.pose();
        // Grows with its back to the player.
        if (there > 0.01F) inGlass(canvas, act, there, yaw + 150F * (1F - Ease.smooth(Ease.between(t, 74F, 88F))), 0F, 1F);
        if (t >= SEVERED) return;
        List<Strand> strands = new ArrayList<>();
        Vec3 left = act.front.yRot(Mth.HALF_PI);
        for (int i = 0; i < 8; i++) {
            float mine = t - i * 0.5F;
            float out = Ease.smooth(Ease.between(mine, 40F, 47F)), let = Ease.in(Ease.between(mine, 70F, 76F));
            if (out <= 0.02F || let >= 1F) continue;
            float round = i * Mth.TWO_PI / 8F, wave = Mth.sin(act.age * 0.16F + i * 1.3F) * 0.05F;
            Vec3 root = way.add(left.scale(Mth.cos(round) * 0.17)).add(0, Mth.sin(round) * 0.2, 0);
            Vec3 end = new Vec3(Mth.sin(round) * 0.12, 0.26 + 0.1 * Mth.cos(round), Mth.cos(round) * 0.12);
            Vec3 b = root.lerp(end, 0.33).add(left.scale(Mth.cos(round) * 0.28 + wave)).add(0, Mth.sin(round) * 0.3 + wave, 0);
            Vec3 c = root.lerp(end, 0.7).add(left.scale(Mth.cos(round) * 0.16 - wave)).add(0, 0.18 + Mth.sin(round) * 0.16, 0);
            // From the glass backwards while it lets go of the chest, from the chest forwards while it reaches out.
            Vector3f[] points = let > 0F ? Strands.curve(px(end), px(c), px(b), px(root), 18, 1F - let) : Strands.curve(px(root), px(b), px(c), px(end), 18, out);
            float thick = 0.78F - 0.14F * (i % 4);
            strands.add(new Strand(points, thick, thick * 0.55F, 0.75F + 0.25F * Mth.sin(act.age * 0.5F - i)));
        }
        Strands.submit(canvas, strands);
        // Swallows of it on their way along the strands.
        for (int i = 0; i < 5; i++) {
            float s = (t - 46F) / 11F - i * 0.55F;
            if (s <= 0F || s >= 1F || t > 78F) continue;
            Vec3 at = way.lerp(new Vec3(0, 0.25, 0), Ease.smooth(s)).add(left.scale(0.14 * Math.sin(i * 2.4 + s * 3))).add(0, 0.24 * Math.sin(s * Math.PI), 0);
            pose.pushPose();
            pose.translate(at);
            float size = 0.42F * Mth.sin(s * Mth.PI) + 0.1F;
            pose.scale(size, size, size);
            CultureModel.submit(pose, canvas.collector(), canvas.light(), canvas.colour(), 0.2F, act.age * 2F + i * 31, yaw + 180F, 0F, 0F, 1F);
            pose.popPose();
        }
    }

    private static Vector3f px(Vec3 blocks) {
        return blocks.scale(16).toVector3f();
    }

    private SymbioteWorld() {}
}
