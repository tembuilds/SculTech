package dev.scultech.client.render.symbiote;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.client.render.symbiote.SymbioteShape.Box;
import dev.scultech.client.render.symbiote.SymbioteShape.Owner;
import dev.scultech.client.render.symbiote.SymbioteShape.Piece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Unit;
import org.joml.Matrix4f;

/** The baked boxes. Every piece is a model of its own, because each moves by itself. */
final class SymbioteParts {
    record Part(Piece piece, Model.Simple model) {}

    static final List<Part> ALL = bake();

    static List<Part> of(Owner owner) {
        return ALL.stream().filter(p -> p.piece.owner() == owner).toList();
    }

    /** Straight from the table; nothing comes from a resource pack, so once is enough. */
    private static List<Part> bake() {
        List<Part> parts = new ArrayList<>();
        for (Piece piece : SymbioteShape.PIECES) {
            CubeListBuilder cubes = CubeListBuilder.create();
            for (Box b : piece.boxes()) cubes.texOffs(b.u(), b.v()).addBox(b.x(), b.y(), b.z(), b.w(), b.h(), b.d(), new CubeDeformation(b.grow()));
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("piece", cubes, PartPose.ZERO);
            ModelPart root = LayerDefinition.create(mesh, SymbioteShape.TEXTURE_SIZE, SymbioteShape.TEXTURE_HEIGHT).bakeRoot();
            parts.add(new Part(piece, new Model.Simple(root.getChild("piece"), RenderTypes::entityCutout)));
        }
        return List.copyOf(parts);
    }

    /** One player's or creature's share of a frame: where to draw, and how it is lit. */
    record Canvas(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, int outline, int colour) {
        Canvas {
            colour = lift(colour);
        }

        /** Black dye must still glow a little. */
        private static int lift(int rgb) {
            int max = Math.max(ARGB.red(rgb), Math.max(ARGB.green(rgb), ARGB.blue(rgb)));
            return max >= 150 ? rgb & 0xFFFFFF : ARGB.color(ARGB.red(rgb) + 150 - max, ARGB.green(rgb) + 150 - max, ARGB.blue(rgb) + 150 - max) & 0xFFFFFF;
        }

        void push(Matrix4f pixels) {
            pose.pushPose();
            pose.mulPose(new Matrix4f(pixels).m30(pixels.m30() / 16F).m31(pixels.m31() / 16F).m32(pixels.m32() / 16F));
        }

        /** matrix: in pixels. */
        void solid(Part part, Matrix4f matrix) {
            push(matrix);
            collector.submitModel(part.model, Unit.INSTANCE, pose, SymbioteTypes.SOLID, light, overlay, -1, null, outline);
            pose.popPose();
        }

        /** Veins and eyes. heat 0..1: how far the colour burns out to white. */
        void shine(Part part, Matrix4f matrix, float strength, float heat) {
            if (strength < 0.02F) return;
            push(matrix);
            collector.order(1).submitModel(part.model, Unit.INSTANCE, pose, SymbioteTypes.SHINE, 0xF000F0, OverlayTexture.NO_OVERLAY,
                    ARGB.color(Math.min(1F, strength), hot(heat)), null, 0);
            pose.popPose();
        }

        /** @param reached 0..1 of the mask: skin up to here, @param front a glowing rim up to here */
        void spread(Part part, Matrix4f matrix, Identifier mask, float reached, float front, float rim, float veins) {
            push(matrix);
            if (front > 0F && rim > 0F) {
                collector.order(1).submitModel(part.model, Unit.INSTANCE, pose, SymbioteTypes.spreadingLight(SymbioteTypes.EDGE, mask), 0xF000F0,
                        OverlayTexture.NO_OVERLAY, ARGB.color(Math.min(1F, front), ARGB.scaleRGB(hot(0.35F), rim)), null, 0);
            }
            if (reached > 0F) {
                float upTo = Math.min(1F, reached);
                collector.order(2).submitModel(part.model, Unit.INSTANCE, pose, SymbioteTypes.spreadingSkin(mask), light, overlay, ARGB.white(upTo), null, outline);
                collector.order(3).submitModel(part.model, Unit.INSTANCE, pose, SymbioteTypes.spreadingLight(SymbioteTypes.GLOW, mask), 0xF000F0,
                        OverlayTexture.NO_OVERLAY, ARGB.color(upTo, ARGB.scaleRGB(colour, veins)), null, 0);
            }
            pose.popPose();
        }

        /** Only veins, on bare skin, as far as reach. */
        void veins(Part part, Matrix4f matrix, float reach, float strength) {
            push(matrix);
            collector.order(1).submitModel(part.model, Unit.INSTANCE, pose, SymbioteTypes.spreadingLight(SymbioteTypes.GLOW, SymbioteTypes.MASK_ON), 0xF000F0,
                    OverlayTexture.NO_OVERLAY, ARGB.color(Math.clamp(reach, 0F, 1F), ARGB.scaleRGB(colour, strength)), null, 0);
            pose.popPose();
        }

        int hot(float heat) {
            return ARGB.srgbLerp(heat, 0xFF000000 | colour, -1) & 0xFFFFFF;
        }
    }

    private SymbioteParts() {}
}
