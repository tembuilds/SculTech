package dev.scultech.client.render.rivet;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.client.render.rivet.ArmShape.Part;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Unit;
import org.joml.Matrix4f;

/** The baked parts of arms and pad. */
public final class ArmParts {
    public static final Identifier TEXTURE = SculTech.id("textures/entity/gantry.png");
    public static final Identifier GLOW = SculTech.id("textures/entity/gantry_glow.png");
    private static final Map<Part, Model.Simple> MODELS = bake();

    private static Map<Part, Model.Simple> bake() {
        Map<Part, Model.Simple> models = new EnumMap<>(Part.class);
        for (Part part : Part.values()) models.put(part, dev.scultech.client.render.suit.SuitPlates.model(ArmShape.BOXES, part, ArmShape.TEXTURE_SIZE));
        return models;
    }

    /** @param matrix blocks, relative to the pose stack; @param glow 0..1 its lamps */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, Part part, Matrix4f matrix, int light, float glow) {
        poseStack.pushPose();
        poseStack.mulPose(matrix);
        collector.submitModel(MODELS.get(part), Unit.INSTANCE, poseStack, RenderTypes.entityCutout(TEXTURE), light, OverlayTexture.NO_OVERLAY, -1, null, 0);
        if (glow > 0.02F) glow(poseStack, collector, part, glow);
        poseStack.popPose();
    }

    /** Only the light of it, for flames and marks. */
    public static void glow(PoseStack poseStack, SubmitNodeCollector collector, Part part, float strength) {
        collector.order(1).submitModel(MODELS.get(part), Unit.INSTANCE, poseStack, RenderTypes.eyes(GLOW), 0xF000F0, OverlayTexture.NO_OVERLAY,
                ARGB.white(Math.min(1F, strength)), null, 0);
    }

    private ArmParts() {}
}
