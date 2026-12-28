package dev.scultech.client.machine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.machine.ThermalDynamoBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The flywheel. */
final class ThermalDynamoRenderer extends MachineRenderer<ThermalDynamoBlockEntity, ThermalDynamoRenderer.State> {
    private static final float SHAFT_Y = 8.5F / 16;

    static final class State extends MachineRenderer.State {
        float angle;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ThermalDynamoBlockEntity dynamo, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(dynamo, state, partialTicks, camera, breaking);
        state.angle = dynamo.wheelAngle(partialTicks);
    }

    @Override
    void submitParts(State state, PoseStack pose, SubmitNodeCollector collector) {
        pose.translate(0.5F, SHAFT_Y, 0);
        pose.rotateDegrees(Axis.ZP, state.angle);
        pose.translate(-0.5F, -SHAFT_Y, 0);
        part(MachinesClient.WHEEL, state, pose, collector);
    }
}
