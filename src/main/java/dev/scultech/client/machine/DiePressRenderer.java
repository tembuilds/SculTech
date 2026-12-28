package dev.scultech.client.machine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.machine.DiePressBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Ram, rod, and what lies on the die. */
final class DiePressRenderer extends MachineRenderer<DiePressBlockEntity, DiePressRenderer.State> {
    /** How far the ram travels, in blocks. */
    private static final float TRAVEL = 4F / 16;
    /** Where it waits between two strokes, as a share of the travel. */
    private static final float REST = 0.55F;
    /** Lower end of the rod in its model, and its length there: from the ram to the head. */
    private static final float ROD_FROM = 8F / 16, ROD_LENGTH = 4F / 16;

    static final class State extends MachineRenderer.State {
        float height;
        final ItemStackRenderState item = new ItemStackRenderState();
    }

    private final ItemModelResolver items;

    DiePressRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DiePressBlockEntity press, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(press, state, partialTicks, camera, breaking);
        state.height = height(press.cycle(partialTicks), press.hitTick(), press.total());
        items.updateForTopItem(state.item, press.shownItem(), ItemDisplayContext.FIXED, press.getLevel(), null, 0);
    }

    /** 0 = on the plate, 1 = top. Slowly up, a breath, down in three ticks, a small bounce, back to rest. */
    static float height(float tick, int hit, int total) {
        float top = hit - 8, fall = hit - 3;
        if (tick < top) return Mth.lerp(Mth.smoothstep(tick / top), REST, 1);
        if (tick < fall) return 1;
        if (tick < hit) {
            float t = (tick - fall) / 3;
            return 1 - t * t;
        }
        float after = tick - hit;
        if (after < 3) return 0.07F * Mth.sin(after / 3 * Mth.PI);
        return REST * Mth.smoothstep(Math.min(1, (after - 3) / Math.max(1, total - hit - 3)));
    }

    @Override
    void submitParts(State state, PoseStack pose, SubmitNodeCollector collector) {
        float up = state.height * TRAVEL;
        pose.pushPose();
        pose.translate(0, up, 0);
        part(MachinesClient.RAM, state, pose, collector);
        pose.popPose();

        pose.pushPose();
        pose.translate(0, ROD_FROM + up, 0);
        pose.scale(1, Math.max(0.01F, (ROD_LENGTH - up) / ROD_LENGTH), 1);
        pose.translate(0, -ROD_FROM, 0);
        part(MachinesClient.ROD, state, pose, collector);
        pose.popPose();

        if (state.item.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5F, 4.2F / 16, 0.5F);
        pose.rotateDegrees(Axis.XP, 90);
        pose.scale(0.42F, 0.42F, 0.42F);
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
