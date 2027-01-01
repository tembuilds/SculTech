package dev.scultech.client.render;

import dev.scultech.client.ability.AbilityEffects;
import dev.scultech.client.render.silt.SiltMotion;
import dev.scultech.client.render.silt.SiltPulse;
import dev.scultech.client.render.starling.Flying;
import dev.scultech.client.render.starling.Shrikes;
import dev.scultech.client.render.symbiote.SculkHalf;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Scene;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;

/** Runs after vanilla filled the state: attach our data, then hide what vanilla would draw over it. */
public final class FormStateModifier extends AvatarRenderStateModifier {
    @Override
    public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
        if (!(avatar instanceof Player player) || player.isSpectator()) return;
        FormState form = ModAttachments.form(player);
        form.scene().filter(scene -> scene.type().surgical()).ifPresent(scene -> lie(state, scene));
        SiltPulse.extract(player, state);
        FormVisual visual = FormVisual.of(form, player.level().getGameTime(), state.partialTick, state.ageInTicks, ThreatSense.toLeft(player), AbilityEffects.open(player.getId(), state.partialTick));
        if (visual == null) return;
        state.setRenderData(FormVisual.KEY, visual);

        if (visual.worn() != null) bare(state);
        if (visual.stowed()) { // where they would be is the pack
            state.showCape = false;
            if (!state.isFallFlying && state.chestEquipment.has(DataComponents.GLIDER)) state.chestEquipment = ItemStack.EMPTY;
        }
        if (visual.scene() != null) {
            state.rightArmPose = FormPoses.SCENE.getValue();
            state.leftArmPose = FormPoses.SCENE.getValue();
            if (visual.sceneType().suit() == null || !visual.sceneType().suit().flies()) { // whose wearer goes on with what they are doing
                state.rightHandItemState.clear();
                state.leftHandItemState.clear();
            }
        }
        FormRenderer renderer = FormRenderers.of(visual);
        if (renderer == FormRenderers.STARLING) {
            Flying.extract(player, state);
            Shrikes.extract(player, state);
        }
        if (renderer == FormRenderers.SILT) {
            Flying.extract(player, state);
            SiltMotion.extract(player, state);
        }
        if (renderer == FormRenderers.SCULTECH) {
            Flying.extract(player, state);
            SculkHalf.extract(player, state);
            SiltMotion.extract(player, state);
        }
        if (renderer == FormRenderers.SYMBIOTE) FormRenderers.SYMBIOTE.remember(player, state, visual);
        renderer.extract(state, visual);
    }

    /** On the nanobot fabricator, as in a bed: the head at the anchor, the feet where they look. Nothing on them, so that the swarm finds its way. */
    private static void lie(AvatarRenderState state, Scene scene) {
        state.pose = Pose.SLEEPING; // the server tells it too, but later than the scene
        state.bedOrientation = Direction.fromYRot(scene.yaw()).getOpposite();
        state.eyeHeight = 1.62F; // how far the model is moved towards the feet
        state.xRot = 0F;
        state.yRot = 0F;
        state.isCrouching = false;
        state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        state.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        state.rightHandItemState.clear();
        state.leftHandItemState.clear();
        bare(state);
    }

    private static void bare(AvatarRenderState state) {
        state.headEquipment = ItemStack.EMPTY;
        state.chestEquipment = ItemStack.EMPTY; // also hides the elytra
        state.legsEquipment = ItemStack.EMPTY;
        state.feetEquipment = ItemStack.EMPTY;
        state.headItem.clear();
        state.wornHeadType = null;
        state.wornHeadProfile = null;
        state.showCape = false;
    }
}
