package dev.scultech.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.client.render.silt.SiltPulse;
import dev.scultech.client.render.starling.Flying;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** The one layer on every player renderer; hands over to the renderer of the path. */
public final class FormLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private final boolean slim;

    public FormLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, boolean slim) {
        super(parent);
        this.slim = slim;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Flying.after(); // this layer has its own copy of the turned pose
        SiltPulse.submitBody(poseStack, collector, light, state, getParentModel(), slim);
        FormVisual visual = state.getRenderData(FormVisual.KEY);
        if (visual == null) return;
        // Whatever else is going on: a refused symbiote does not make the pack disappear.
        FormRenderers.RIVET.submitPack(poseStack, collector, light, LivingEntityRenderer.getOverlayCoords(state, 0F), state, visual, getParentModel());
        FormRenderers.of(visual).submitBody(poseStack, collector, light, LivingEntityRenderer.getOverlayCoords(state, 0F), state, visual,
                getParentModel(), slim);
    }
}
