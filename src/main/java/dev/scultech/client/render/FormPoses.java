package dev.scultech.client.render;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/** The arm pose of everything that moves the body by itself: scenes, and flying. Named in META-INF/enumextensions.json. Loaded very early, so keep every other static field out of here. */
public final class FormPoses {
    public static final EnumProxy<HumanoidModel.ArmPose> SCENE = new EnumProxy<>(
            HumanoidModel.ArmPose.class, false, false, (IArmPoseTransformer) FormPoses::scene);

    private FormPoses() {}

    private static void scene(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm side) {
        FormVisual visual = state.getRenderData(FormVisual.KEY);
        if (visual == null || visual.scene() != null) {
            // Otherwise the attack swing bends the arms again. Not earlier: the first person hands read it from the same state.
            state.currentSwing = null;
            state.swingAnimation = 0F;
        }
        if (visual != null && state instanceof AvatarRenderState avatar) FormRenderers.of(visual).pose(model, avatar, visual, side);
    }
}
