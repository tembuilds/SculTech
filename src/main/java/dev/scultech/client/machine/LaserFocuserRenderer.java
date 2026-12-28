package dev.scultech.client.machine;

import static dev.scultech.client.ability.CutterDrawing.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.ModConfig;
import dev.scultech.client.ability.CutterDrawing;
import dev.scultech.machine.LaserFocuserBlockEntity;
import dev.scultech.machine.WorkBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The beams, what circles around the point where they meet, and what grows in it. */
final class LaserFocuserRenderer extends MachineRenderer<LaserFocuserBlockEntity, LaserFocuserRenderer.State> {
    /** From the focus to the tips of the lasers, in pixels, as in tools/MachineModels: four at the sides, one behind, one below. */
    private static final float ACROSS = 4F * Mth.cos(Mth.PI / 6), UP = 2F;
    private static final float[][] TIPS = {{ACROSS, UP, 0}, {ACROSS, -UP, 0}, {-ACROSS, UP, 0}, {-ACROSS, -UP, 0}, {0, UP, ACROSS}, {0, -3.8F, 0}};
    /** So many pieces of one kind are shown at most. */
    private static final int PIECES = 4;
    /** The last piece is gone at this share of the work. */
    private static final float MOLTEN = 0.92F;

    static final class State extends MachineRenderer.State {
        final ItemStackRenderState[] kinds = {new ItemStackRenderState(), new ItemStackRenderState(), new ItemStackRenderState()};
        final int[] counts = new int[LaserFocuserBlockEntity.INPUTS];
        final ItemStackRenderState core = new ItemStackRenderState();
        float time, done;
        boolean working;
    }

    private final ItemModelResolver items;

    LaserFocuserRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(LaserFocuserBlockEntity focuser, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(focuser, state, partialTicks, camera, breaking);
        state.time = focuser.getLevel().getGameTime() % 72_000 + partialTicks;
        state.done = focuser.done(partialTicks);
        state.working = focuser.status() == WorkBlockEntity.Status.WORKING;
        for (int kind = 0; kind < state.kinds.length; kind++) {
            ItemStack stack = focuser.shown(kind);
            state.counts[kind] = Math.min(PIECES, stack.getCount());
            items.updateForTopItem(state.kinds[kind], stack, ItemDisplayContext.FIXED, focuser.getLevel(), null, 0);
        }
        ItemStack core = state.done > 0 ? focuser.result() : focuser.shown(LaserFocuserBlockEntity.OUTPUT);
        if (state.done == 0 && !core.isEmpty()) state.done = -1; // finished
        items.updateForTopItem(state.core, core, ItemDisplayContext.FIXED, focuser.getLevel(), null, 0);
    }

    @Override
    void submitParts(State state, PoseStack pose, SubmitNodeCollector collector) {
        pose.translate(0.5F, 8.2F / 16, 0.5F);
        float done = Math.max(0, state.done), grown = state.done < 0 ? 1 : done;
        int all = state.counts[0] + state.counts[1] + state.counts[2], piece = 0;
        for (int kind = 0; kind < state.kinds.length; kind++) {
            for (int i = 0; i < state.counts[kind]; i++, piece++) {
                // One after the other they fall into the middle, faster and faster.
                float gone = Math.clamp(done / MOLTEN * all - piece, 0, 1), left = 1 - gone * gone;
                if (left <= 0) continue;
                float angle = state.time * 0.05F + Mth.TWO_PI * piece / all + gone * 5;
                pose.pushPose();
                pose.translate(Mth.cos(angle) * left * 0.21F, Mth.sin(state.time * 0.08F + piece * 2) * left * 0.02F, Mth.sin(angle) * left * 0.21F);
                item(state.kinds[kind], state, pose, collector, -angle * Mth.RAD_TO_DEG, 0.09F + 0.11F * left, gone > 0);
                pose.popPose();
            }
        }
        // Two of them crossed, so that it is a star from every side.
        if (!state.core.isEmpty()) for (int cross = 0; cross < 180; cross += 90) item(state.core, state, pose, collector, state.time * 2 + cross, 0.1F + 0.36F * grown, true);
        if (!state.working) return;

        boolean calm = ModConfig.CLIENT.lessFlashing.get();
        collector.submitCustomGeometry(pose, CutterDrawing.TYPE, (last, buffer) -> {
            Pen pen = new Pen(last, buffer, 0);
            for (int i = 0; i < TIPS.length; i++) {
                float[] tip = TIPS[i];
                float length = Mth.sqrt(tip[0] * tip[0] + tip[1] * tip[1] + tip[2] * tip[2]);
                pen.at(tip[0] / 16, tip[1] / 16, tip[2] / 16, -tip[0], -tip[1], -tip[2]);
                pen.beam(0, length, 0.55F, HOT, i, false, false);
                // pulses that run inwards
                for (float run = (state.time * (calm ? 0.08F : 0.3F) + i * 0.7F) % 2; run < length; run += 2) pen.beam(run, Math.min(length, run + 0.9F), 1, LIGHT, i, true, true);
            }
            // where they meet
            float hot = 1 - 0.4F * grown + (calm ? 0 : 0.15F * ((int) state.time / 2 % 2));
            pen.at(0, 0, 0, 0, 0, 1);
            pen.box(-hot, -hot, -hot, hot, hot, hot, HOT, 1);
        });
    }

    private static void item(ItemStackRenderState item, State state, PoseStack pose, SubmitNodeCollector collector, float turn, float size, boolean bright) {
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, turn);
        pose.scale(size, size, size);
        item.submit(pose, collector, bright ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
