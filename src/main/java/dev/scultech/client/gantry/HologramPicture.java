package dev.scultech.client.gantry;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** Draws the hologram into a picture of its own, so that nothing of it can reach over the edge of the monitor. */
public final class HologramPicture extends PictureInPictureRenderer<HologramPicture.State> {
    /** Seen from a little above. */
    static final float TILT = 10F;

    /** scale: GUI pixels per block. */
    public record State(Hologram.Look look, float turn, int x0, int y0, int x1, int y1, float scale, @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds)
            implements PictureInPictureRenderState {
        public State(Hologram.Look look, float turn, int x0, int y0, int x1, int y1, float scale, @Nullable ScreenRectangle scissor) {
            this(look, turn, x0, y0, x1, y1, scale, scissor, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissor));
        }
    }

    @Override
    public Class<State> getRenderStateClass() {
        return State.class;
    }

    @Override
    protected void renderToTexture(State state, PoseStack pose, SubmitNodeCollector collector) {
        Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
        pose.mulPose(view(state.turn));
        Hologram.submit(pose, collector, state.look);
    }

    /** From the model, 1 = 1 block, to what is seen, with the middle of the suit in the middle. */
    public static Matrix4f view(float turn) {
        return new Matrix4f().rotateX((float) Math.toRadians(TILT)).rotateY(turn).translate(0F, -Hologram.MIDDLE / 16F, 0F);
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2F;
    }

    @Override
    protected String getTextureLabel() {
        return "suit hologram";
    }
}
