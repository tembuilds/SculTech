package dev.scultech.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;

/** Draws one path on a player. See docs/api/render-player.md: drawing is delayed, so never keep changing state between submits. */
public interface FormRenderer {
    /** After every resource reload. Called before anything is drawn. */
    void bake(EntityModelSet models);

    /**
     * Third person, and the inventory preview. The pose stack is in model space (1 = 1 block, +y down, front -z).
     *
     * @param model the player's own model, posed right now. Read it, do not change or keep it
     */
    void submitBody(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, AvatarRenderState state, FormVisual visual,
                    PlayerModel model, boolean slim);

    /** First person, one arm, in the space of the arm's model as in FirstPersonForms. */
    void submitArm(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, FormVisual visual,
                   HumanoidArm side, boolean slim);

    /** First person: true when the player's own bare arm must not be drawn under it. */
    boolean hidesArm(FormVisual visual, HumanoidArm side);

    /** Third person: hide body parts, sleeves and so on in the state. Vanilla armour and cape are already hidden. */
    void extract(AvatarRenderState state, FormVisual visual);

    /** Poses the player during scenes. Called once per arm after vanilla's own pose; may move every part. */
    void pose(HumanoidModel<?> model, AvatarRenderState state, FormVisual visual, HumanoidArm side);
}
