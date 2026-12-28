package dev.scultech.client.machine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.machine.CoreDrillBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The drill. */
final class CoreDrillRenderer extends MachineRenderer<CoreDrillBlockEntity, CoreDrillRenderer.State> {
    /** How far it can be lifted, in blocks. */
    private static final float TRAVEL = 1.8F / 16;

    static final class State extends MachineRenderer.State {
        float angle, height;
    }

    CoreDrillRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CoreDrillBlockEntity drill, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(drill, state, partialTicks, camera, breaking);
        state.angle = drill.angle(partialTicks);
        state.height = drill.height(partialTicks) * TRAVEL;
    }

    @Override
    void submitParts(State state, PoseStack pose, SubmitNodeCollector collector) {
        pose.translate(0.5F, state.height, 0.5F);
        pose.rotateDegrees(Axis.YP, state.angle);
        pose.translate(-0.5F, 0, -0.5F);
        part(MachinesClient.BIT, state, pose, collector);
    }
}
