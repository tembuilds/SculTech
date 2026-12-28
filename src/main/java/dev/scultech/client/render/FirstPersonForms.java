package dev.scultech.client.render;

import dev.scultech.client.ability.AbilityEffects;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.client.render.silt.SiltPulse;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** Draws the form on the first person arms. Render layers do not run there. Game bus, client. */
public final class FirstPersonForms {
    private FirstPersonForms() {}

    /** The pose vanilla gives the bare first person arm. Use it for everything drawn on that arm. */
    public static void poseArm(ModelPart arm, HumanoidArm side) {
        float right = side == HumanoidArm.RIGHT ? 1F : -1F;
        arm.setPos(right * -5F, 2F, 0F);
        arm.setRotation(0F, 0F, right * 0.1F);
    }

    /** Fired for the empty main hand, and for both arms holding a map. */
    public static void onRenderArm(RenderArmEvent event) {
        AvatarRenderState state = event.getPlayerRenderState().avatarRenderState;
        FormVisual visual = state == null ? null : state.getRenderData(FormVisual.KEY);
        if (state != null) SiltPulse.submitArm(event.getPoseStack(), event.getSubmitNodeCollector(), event.getLightCoords(), state, event.getArm(), slim(state));
        if (visual == null || visual.worn() == null && visual.scene() == null) return; // a hidden symbiote does not show on your own hand
        FormRenderer renderer = FormRenderers.of(visual);
        renderer.submitArm(event.getPoseStack(), event.getSubmitNodeCollector(), event.getLightCoords(), state, visual, event.getArm(), slim(state));
        if (renderer.hidesArm(visual, event.getArm())) event.setCanceled(true);
    }

    /**
     * During a scene the empty main hand moves with it. Only that one: it is the only bare arm the game shows, so nothing pops up when the scene
     * begins or vanishes when it ends. Items and maps stay as the game draws them.
     */
    public static void onRenderHand(RenderHandEvent event) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self != null && (ModAttachments.form(self).scene().filter(scene -> scene.type().surgical()).isPresent() // they lie at their sides
                || AbilityEffects.dustLeft(self.getId(), event.getPartialTick()) > 0F)) { // or are dust
            event.setCanceled(true);
            return;
        }
        AvatarRenderState state = event.getPlayerState().avatarRenderState;
        FormVisual visual = state == null ? null : state.getRenderData(FormVisual.KEY);
        if (visual == null || visual.scene() == null || visual.in(SceneType.REFUSE_SYMBIOTE)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty() || state.isInvisible || event.getPlayerState().firstPersonHandsAndItems.isScoping) return;
        event.setCanceled(true);

        AvatarRenderer<?> player = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(state);
        FormRenderer renderer = FormRenderers.of(visual);
        Identifier skin = state.skin.body().texturePath();
        PoseStack poseStack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        int light = event.getPackedLight();
        HumanoidArm side = state.mainArm;
        poseStack.pushPose();
        if (renderer == FormRenderers.SYMBIOTE) FormRenderers.SYMBIOTE.holdUp(poseStack, visual, side);
        placeEmptyHand(poseStack, side, event.getEquipProgress());
        if (!renderer.hidesArm(visual, side)) { // these two do not fire RenderArmEvent
            if (side == HumanoidArm.RIGHT) player.submitRightHand(poseStack, collector, light, skin, state.showRightSleeve);
            else player.submitLeftHand(poseStack, collector, light, skin, state.showLeftSleeve);
        }
        renderer.submitArm(poseStack, collector, light, state, visual, side, slim(state));
        poseStack.popPose();
    }

    private static boolean slim(AvatarRenderState state) {
        return state.skin.model() == PlayerModelType.SLIM;
    }

    /** Same numbers as vanilla's submitPlayerArm without a swing. lower: 0 = up, 1 = out of view. */
    public static void placeEmptyHand(PoseStack poseStack, HumanoidArm side, float lower) {
        float invert = side == HumanoidArm.RIGHT ? 1F : -1F;
        poseStack.translate(invert * 0.64F, -0.6F - 0.6F * lower, -0.72F);
        poseStack.rotateDegrees(Axis.YP, invert * 45F);
        poseStack.translate(invert * -1F, 3.6F, 3.5F);
        poseStack.rotateDegrees(Axis.ZP, invert * 120F);
        poseStack.rotateDegrees(Axis.XP, 200F);
        poseStack.rotateDegrees(Axis.YP, invert * -135F);
        poseStack.translate(invert * 5.6F, 0F, 0F);
    }
}
