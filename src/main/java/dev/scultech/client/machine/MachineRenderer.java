package dev.scultech.client.machine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.machine.MachineBlock;
import dev.scultech.machine.MachineBlockEntity;
import java.util.List;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

/** Draws moving parts in the space of the block model: origin at the lower corner, front to the north, units of one block. */
abstract class MachineRenderer<T extends MachineBlockEntity, S extends MachineRenderer.State> implements BlockEntityRenderer<T, S> {
    private static final int[] NO_TINT = {};

    static class State extends BlockEntityRenderState {
        float turn;
    }

    @Override
    public void extractRenderState(T machine, S state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(machine, state, partialTicks, camera, breaking);
        state.turn = 180 - machine.getBlockState().getValue(MachineBlock.FACING).toYRot();
        if (machine.getLevel() != null) {
            state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(machine.getLevel(), machine.getBlockPos().above()));
        }
    }

    @Override
    public final void submit(S state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.rotateDegrees(Axis.YP, state.turn);
        pose.translate(-0.5F, 0, -0.5F);
        submitParts(state, pose, collector);
        pose.popPose();
    }

    abstract void submitParts(S state, PoseStack pose, SubmitNodeCollector collector);

    static void part(StandaloneModelKey<BlockStateModelPart> key, State state, PoseStack pose, SubmitNodeCollector collector) {
        collector.submitBlockModel(pose, Sheets.cutoutBlockItemSheet(), List.of(MachinesClient.model(key)), NO_TINT, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
    }
}
