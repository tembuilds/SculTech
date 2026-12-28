package dev.scultech.client.render.suit;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.client.render.rivet.RivetMotion;
import dev.scultech.client.render.rivet.RivetShape;
import dev.scultech.form.SuitPaint;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Unit;
import org.joml.Matrix4f;

/** The baked plates of one suit and its textures. Each plate is its own model, because every one can be somewhere else. */
public class SuitPlates {
    private final Identifier texture;
    /** Only the lamps. */
    private final Identifier glow;
    /** Grey, only where a plate takes paint: tinted and drawn over the metal. */
    private final Identifier paint;
    /** The same for the second colour. */
    private final Identifier trim;
    /** The lamps in white, for any colour. */
    private final Identifier lamp;
    /** All of it in white. */
    private final Identifier flash;
    /** White edges, to draw a plate that is not there. */
    private final Identifier wire;
    /** Only the edges of the plates, for the moment after contact. */
    private final Identifier seam;
    private final int hot;
    private final Map<Object, Model.Simple> models = new IdentityHashMap<>();

    /**
     * Baked straight from the table; nothing here comes from a resource pack, so no layer needs to be registered.
     *
     * @param textures path of the first of its eight pictures, without ending; @param hot colour of a plate struck by {@link #flare}
     */
    protected SuitPlates(String textures, int textureSize, List<? extends SuitBox> boxes, int hot) {
        texture = SculTech.id(textures + ".png");
        glow = SculTech.id(textures + "_glow.png");
        paint = SculTech.id(textures + "_paint.png");
        trim = SculTech.id(textures + "_trim.png");
        lamp = SculTech.id(textures + "_lamp.png");
        flash = SculTech.id(textures + "_flash.png");
        wire = SculTech.id(textures + "_wire.png");
        seam = SculTech.id(textures + "_seam.png");
        this.hot = hot;
        for (SuitBox box : boxes) if (!models.containsKey(box.piece())) models.put(box.piece(), model(boxes, box.piece(), textureSize));
    }

    public static Model.Simple model(List<? extends SuitBox> boxes, Enum<?> piece, int textureSize) {
        CubeListBuilder straight = CubeListBuilder.create();
        for (SuitBox box : boxes) if (box.piece() == piece && box.tilt() == null) add(straight, box);
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot().addOrReplaceChild("part", straight, PartPose.ZERO); // copies what is in the list by now
        for (SuitBox box : boxes) {
            SuitBox.Tilt tilt = box.tilt();
            if (box.piece() != piece || tilt == null) continue;
            part.addOrReplaceChild("at" + box.u() + "_" + box.v(), add(CubeListBuilder.create(), box),
                    PartPose.offsetAndRotation(tilt.px(), tilt.py(), tilt.pz(), tilt.xRot(), tilt.yRot(), tilt.zRot()));
        }
        return new Model.Simple(LayerDefinition.create(mesh, textureSize, textureSize).bakeRoot().getChild("part"), RenderTypes::entityCutout);
    }

    private static CubeListBuilder add(CubeListBuilder cubes, SuitBox box) {
        return cubes.texOffs(box.u(), box.v()).addBox(box.x(), box.y(), box.z(), box.w(), box.h(), box.d(), new CubeDeformation(grow(box)));
    }

    /** The legs reach into each other. The right one is a hair thinner, or their faces would lie in one plane and flicker. */
    public static float grow(SuitBox box) {
        return box.piece() instanceof SuitPiece piece && piece.limb() == RivetShape.Limb.RIGHT_LEG ? box.grow() - 0.03F : box.grow();
    }

    /** @param poseStack the player's model space (1 = 1 block); @param colours its three colours */
    public final void submit(PoseStack poseStack, SubmitNodeCollector collector, SuitPiece piece, RivetMotion.Placement at, SuitPaint colours, int light, int overlay, int outline) {
        submit(poseStack, collector, (Object) piece, at, colours, light, overlay, outline);
    }

    /** @param part a constant that stands in the table of boxes */
    protected final void submit(PoseStack poseStack, SubmitNodeCollector collector, Object part, RivetMotion.Placement at, SuitPaint colours, int light, int overlay, int outline) {
        Model.Simple model = models.get(part);
        poseStack.pushPose();
        poseStack.mulPose(blocks(at.matrix()));
        collector.submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(texture), light, overlay, -1, null, outline);
        if (colours.primary() != 0) collector.order(1).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(paint), light, overlay, colours.primary(), null, 0);
        if (colours.secondary() != 0) collector.order(2).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(trim), light, overlay, colours.secondary(), null, 0);
        if (colours.glow() != 0) { // the glass in that colour, and never quite dark
            collector.order(1).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(lamp), light, overlay, ARGB.scaleRGB(colours.glow(), 0.35F), null, 0);
            glow(poseStack, collector, model, lamp, Math.max(at.power(), 0.3F), colours.glow());
        } else if (at.power() > 0.02F) glow(poseStack, collector, model, glow, at.power(), -1);
        if (at.flash() > 0.02F) glow(poseStack, collector, model, seam, at.flash(), -1);
        poseStack.popPose();
    }

    /** Only its edges, as light. */
    public final void wire(PoseStack poseStack, SubmitNodeCollector collector, SuitPiece piece, Matrix4f at, int colour, float strength) {
        light(poseStack, collector, piece, at, wire, strength, colour);
    }

    /** The whole plate white hot, for a moment. */
    public final void flare(PoseStack poseStack, SubmitNodeCollector collector, SuitPiece piece, Matrix4f at, float strength) {
        light(poseStack, collector, piece, at, flash, strength, hot);
    }

    private void light(PoseStack poseStack, SubmitNodeCollector collector, SuitPiece piece, Matrix4f at, Identifier texture, float strength, int colour) {
        if (strength <= 0.02F) return;
        poseStack.pushPose();
        poseStack.mulPose(blocks(at));
        glow(poseStack, collector, models.get(piece), texture, strength, colour);
        poseStack.popPose();
    }

    /** The same place with its distance in blocks and not in pixels. */
    private static Matrix4f blocks(Matrix4f at) {
        return new Matrix4f(at).setTranslation(at.m30() / 16F, at.m31() / 16F, at.m32() / 16F);
    }

    private static void glow(PoseStack poseStack, SubmitNodeCollector collector, Model.Simple model, Identifier texture, float strength, int colour) {
        collector.order(3).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.eyes(texture), 0xF000F0, OverlayTexture.NO_OVERLAY,
                ARGB.color(Math.min(strength, 1F), colour), null, 0);
    }
}
