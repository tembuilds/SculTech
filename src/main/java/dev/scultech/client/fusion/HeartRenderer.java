package dev.scultech.client.fusion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.ModConfig;
import dev.scultech.client.ability.CutterDrawing;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.scultech.ScultechBody;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitPaint;
import dev.scultech.fusion.Balance.Band;
import dev.scultech.fusion.HeartBlockEntity;
import dev.scultech.registry.ModAttachments;
import dev.scultech.silt.SculTechItem;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Both halves of the suit in the chamber: how they grow, meet, wait for somebody, close around them and come out of them again. And what flows from the injectors. */
final class HeartRenderer implements BlockEntityRenderer<HeartBlockEntity, HeartRenderer.State> {
    /** Blocks that each half is away from the middle: at the start, when all has grown, and to let somebody in. */
    private static final float FAR = 0.62F, NEAR = 0.24F, DOOR = 0.6F;
    /** The last tick of the way on, see {@link ScultechBody.Look#upTo}. */
    private static final float GROWN = SceneType.FUSED;

    static final class State extends BlockEntityRenderState {
        float turn, age, gap, upTo, flash, power, shake;
        /** 0..1 of the light that runs through the ring after both halves met, or -1. */
        float pulse;
        boolean shown;
        /** 0..10, and nothing flows while it pauses. */
        int tech, sculk;
        SuitPaint colours = SuitPaint.NONE;
    }

    HeartRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(HeartBlockEntity heart, State state, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(heart, state, partial, camera, breaking);
        HeartBlockEntity.View view = heart.view();
        state.shown = false;
        state.tech = state.sculk = 0;
        state.pulse = -1F;
        state.flash = state.shake = 0F;
        if (heart.getLevel() == null) return;
        state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(heart.getLevel(), heart.getBlockPos().above()));
        state.turn = 180F - heart.facing().toYRot();
        long now = heart.getLevel().getGameTime();
        state.age = (float) (now % 100_000) + partial;
        state.colours = view.colours();
        boolean calm = ModConfig.CLIENT.lessFlashing.get();
        ChamberEffects.Motion motion = ChamberEffects.motion(heart);
        Player occupant = heart.occupant();
        if (occupant != null) {
            Scene scene = ModAttachments.form(occupant).scene().orElseThrow();
            float frame = scene.frame(now, partial);
            if (scene.type() == SceneType.SCULTECH_JOIN) join(state, frame, motion.open(partial));
            else part(state, frame);
        } else if (view.fuses()) {
            float grown = motion.progress(partial);
            state.shown = true;
            state.upTo = 2F + (GROWN - 2F) * grown;
            state.gap = Mth.lerp(grown, FAR, NEAR);
            state.power = 0.35F + 0.5F * grown;
            if (view.runs() && view.finale() == 0) {
                state.tech = view.tech();
                state.sculk = view.sculk();
                state.shake = view.band() == Band.FAR ? 1F : view.band() == Band.NEAR ? 0.3F : 0F;
            }
            if (view.finale() != 0) {
                float frame = now - view.finale() + partial, back = Ease.smooth(Ease.between(frame, 14F, HeartBlockEntity.MEET - 6F)), shut = Ease.in(Ease.between(frame, HeartBlockEntity.MEET - 6F, HeartBlockEntity.MEET));
                state.gap = Mth.lerp(shut, NEAR + 0.3F * back, 0F);
                state.upTo = frame < HeartBlockEntity.MEET ? GROWN : -1F;
                state.power = frame < HeartBlockEntity.MEET ? 0.85F : 1F;
                state.flash = frame < HeartBlockEntity.MEET ? 0F : 1F - Ease.between(frame, HeartBlockEntity.MEET, HeartBlockEntity.FINALE);
                if (frame >= HeartBlockEntity.MEET) state.pulse = Ease.between(frame, HeartBlockEntity.MEET, HeartBlockEntity.MEET + 18F);
                state.shake = 0.4F * back * (1F - shut);
            }
        } else if (view.suit()) {
            state.shown = true;
            state.upTo = -1F;
            state.gap = DOOR * Ease.smooth(motion.open(partial));
            state.power = 0.8F;
        }
        if (calm) {
            state.flash *= 0.35F;
            state.shake = 0F;
        }
    }

    private static void join(State state, float frame, float open) {
        state.shown = frame < SceneType.INSIDE;
        state.gap = DOOR * Ease.smooth(open) * (1F - Ease.in(Ease.between(frame, 26F, SceneType.SHUTS)));
        state.upTo = frame < SceneType.SINKS_IN ? -1F : GROWN * (1F - Ease.between(frame, SceneType.SINKS_IN, SceneType.INSIDE));
        state.power = 1F;
        state.flash = frame < SceneType.SHUTS ? 0F : 1F - Ease.between(frame, SceneType.SHUTS, SceneType.SHUTS + 14F);
        if (frame >= SceneType.SHUTS) state.pulse = Ease.between(frame, SceneType.SHUTS, SceneType.SHUTS + 18F);
    }

    private static void part(State state, float frame) {
        state.shown = frame > SceneType.COMES;
        state.upTo = frame >= SceneType.STANDS ? -1F : GROWN * Ease.between(frame, SceneType.COMES, SceneType.STANDS);
        state.gap = DOOR * Ease.smooth(Ease.between(frame, SceneType.STANDS + 12F, SceneType.PARTED));
        state.power = 0.8F;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 1F, 0.5F);
        pose.rotateDegrees(Axis.YP, state.turn);
        if (state.shown && state.upTo != 0F) body(state, pose, collector);
        if (state.tech + state.sculk > 0) flows(state, pose, collector);
        if (state.pulse >= 0F && state.pulse < 1F) pulse(state, pose, collector);
        pose.popPose();
    }

    private static void body(State state, PoseStack pose, SubmitNodeCollector collector) {
        float beat = Mth.sin(state.age * Mth.TWO_PI / (ScultechBody.WAVE * ScultechBody.WAVES));
        ScultechBody.Look look = new ScultechBody.Look(state.upTo, state.power, 0.72F + 0.15F * beat, Mth.positiveModulo(state.age / ScultechBody.WAVE, ScultechBody.WAVES), state.flash, Mth.sin(state.age * 0.085F), state.colours);
        pose.pushPose();
        pose.translate(0.03F * state.shake * Mth.sin(state.age * 2.9F), 0F, 0.02F * state.shake * Mth.sin(state.age * 3.7F));
        pose.scale(-0.9375F, -0.9375F, 0.9375F); // as a player is drawn
        pose.translate(0F, -1.501F, 0F);
        ScultechBody.get().stand(pose, collector, state.gap, look, state.lightCoords);
        pose.popPose();
    }

    /** From each injector to its half, as thick as what flows. Here +x is the tech side and y goes up. */
    private static void flows(State state, PoseStack pose, SubmitNodeCollector collector) {
        int amber = state.colours.glow() == 0 ? SculTechItem.AMBER : state.colours.glow();
        for (int side = 0; side < 2; side++) {
            int flow = side == 0 ? state.tech : state.sculk, seed = side, sign = side == 0 ? 1 : -1;
            if (flow <= 0) continue;
            collector.submitCustomGeometry(pose, CutterDrawing.TYPE, (last, buffer) -> {
                CutterDrawing.Pen pen = new CutterDrawing.Pen(last, buffer, seed == 0 ? amber : SculTechItem.CYAN);
                float length = 16F * (1.45F - state.gap - 0.3F);
                pen.at(sign * 1.45F, 1.5F, 0F, -sign, -0.18F, 0F);
                float thick = 0.6F + 0.22F * flow;
                for (float at = 0F; at < length; at += 4F) pen.beam(at, Math.min(length, at + 4F), thick * (0.8F + 0.4F * CutterDrawing.hash((int) (at + state.age / 3F), seed)), CutterDrawing.LIGHT, (int) at, false, false);
                float run = state.age * (0.4F + 0.12F * flow) % 6F;
                for (float at = run; at + 1.5F < length; at += 6F) pen.beam(at, at + 1.5F, thick + 1F, CutterDrawing.HOT, (int) at, true, true);
            });
        }
    }

    /** Both halves of the light run from the floor up the sides and meet in the top. */
    private static void pulse(State state, PoseStack pose, SubmitNodeCollector collector) {
        float way = state.pulse * 96F; // pixels from the middle of the floor to the middle of the top
        for (int side = 0; side < 2; side++) {
            int sign = side == 0 ? 1 : -1, colour = side == 0 ? SculTechItem.AMBER : SculTechItem.CYAN;
            collector.submitCustomGeometry(pose, CutterDrawing.TYPE, (last, buffer) -> {
                CutterDrawing.Pen pen = new CutterDrawing.Pen(last, buffer, colour);
                float[][] legs = {{0, 0, sign, 0, 24}, {sign * 24, 0, 0, 1, 48}, {sign * 24, 48, -sign, 0, 24}};
                float done = 0F;
                for (float[] leg : legs) {
                    float from = Math.max(0F, way - 18F - done), to = Math.min(leg[4], way - done);
                    done += leg[4];
                    if (to <= from) continue;
                    pen.at(leg[0] / 16F, leg[1] / 16F, 0F, leg[2], leg[3], 0F);
                    pen.beam(from, to, 2.4F, CutterDrawing.LIGHT, (int) done, true, true);
                }
            });
        }
    }

    @Override
    public AABB getRenderBoundingBox(HeartBlockEntity heart) {
        return new AABB(heart.getBlockPos()).inflate(2, 0, 2).expandTowards(0, 4, 0);
    }
}
