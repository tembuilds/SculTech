package dev.scultech.client.render.silt;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.client.render.suit.SuitPlates;
import dev.scultech.client.render.symbiote.SymbioteTypes;
import dev.scultech.form.SuitPaint;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Unit;
import org.joml.Matrix4f;

/**
 * The worn skin of a SILT, limb by limb: a thin layer that is always closed, and the thick one over it, which sinks in and gets holes as the reserve runs out.
 * While it spreads, a pixel is there once the alpha of the tint has reached that of the mask, see tools/SiltSuitArt.java.
 */
public final class SiltBody {
    /** Pictures of what wanders over it. */
    public static final int STIR = 8;
    /** Steps in which it sinks in. */
    private static final int LEVELS = 10;
    /** Below this share of the reserve there are holes. */
    private static final float HOLES = 0.75F;
    private static final int PALE = 0x7C8B96;

    private static final Identifier BASE = texture(""), GLOW = texture("_glow"), PAINT = texture("_paint"), TRIM = texture("_trim"), LAMP = texture("_lamp"), SPREAD = texture("_spread"), THIN = texture("_thin");
    private static final Identifier[] STIRS = new Identifier[STIR];

    static {
        for (int i = 0; i < STIR; i++) STIRS[i] = texture("_stir" + i);
    }

    private static Identifier texture(String name) {
        return SculTech.id("textures/entity/silt/suit" + name + ".png");
    }

    /**
     * How all of it looks in this frame.
     *
     * @param upTo  tick up to which it has spread, or less than 0 when it is all there; @param thick 0..1, of the reserve
     * @param stir  which picture; less than 0: none; @param power 0..1, of the lights
     */
    public record Look(float upTo, float thick, int stir, float power, SuitPaint colours) {}

    /** [slim][level][piece], level 0 is the thin layer. */
    private final Model.Simple[][][] models = new Model.Simple[2][LEVELS + 1][SiltShape.Piece.ALL.size()];

    /** Nothing in it comes from a resource pack. */
    SiltBody() {
        for (int slim = 0; slim < 2; slim++) for (int level = 0; level <= LEVELS; level++) {
            List<SiltShape.Box> boxes = SiltShape.worn(slim == 1, level == 0, (float) level / LEVELS);
            for (SiltShape.Piece piece : SiltShape.Piece.ALL) models[slim][level][piece.ordinal()] = SuitPlates.model(boxes, piece, SiltShape.TEXTURE_SIZE);
        }
    }

    /** @param at the limb, in pixels, in the model space of the player */
    void submit(PoseStack poseStack, SubmitNodeCollector collector, SiltShape.Piece piece, boolean slim, Matrix4f at, Look look, int light, int overlay, int outline) {
        if (look.upTo == 0F) return;
        poseStack.pushPose();
        poseStack.mulPose(new Matrix4f(at).setTranslation(at.m30() / 16F, at.m31() / 16F, at.m32() / 16F));
        Model.Simple[][] all = models[slim ? 1 : 0];
        layer(poseStack, collector, all[0][piece.ordinal()], look, true, light, overlay, outline);
        int level = Math.round(look.thick * LEVELS);
        if (level > 0) layer(poseStack, collector, all[level][piece.ordinal()], look, false, light, overlay, outline);
        poseStack.popPose();
    }

    private static void layer(PoseStack pose, SubmitNodeCollector collector, Model.Simple model, Look look, boolean under, int light, int overlay, int outline) {
        Identifier mask = look.upTo >= 0F ? SPREAD : !under && look.thick < HOLES ? THIN : null;
        // At the end a few grains are left between the holes.
        int alpha = mask == SPREAD ? Math.clamp((int) (6 * look.upTo), 1, 255) : (int) (255 * (0.3F + 0.6F * look.thick / HOLES));
        SuitPaint colours = look.colours;
        solid(pose, collector, model, 0, BASE, mask, alpha, 0xFFFFFF, light, overlay, outline);
        if (colours.primary() != 0) solid(pose, collector, model, 1, PAINT, mask, alpha, colours.primary(), light, overlay, 0);
        if (colours.secondary() != 0) solid(pose, collector, model, 2, TRIM, mask, alpha, colours.secondary(), light, overlay, 0);
        if (look.stir >= 0) solid(pose, collector, model, 3, STIRS[look.stir], mask, alpha, under ? ARGB.scaleRGB(stirred(colours), 0.55F) : stirred(colours), light, overlay, 0);
        float power = look.power;
        if (colours.glow() != 0) { // the glass in that colour, and never quite dark
            solid(pose, collector, model, 1, LAMP, mask, alpha, ARGB.scaleRGB(colours.glow(), 0.35F), light, overlay, 0);
            power = Math.max(power, 0.3F);
        }
        if (power <= 0.02F) return;
        int tint = colours.glow() == 0 ? 0xFFFFFF : colours.glow();
        Identifier lights = colours.glow() == 0 ? GLOW : LAMP;
        if (mask == SPREAD) {
            collector.order(4).submitModel(model, Unit.INSTANCE, pose, SymbioteTypes.spreadingLight(lights, mask), 0xF000F0, OverlayTexture.NO_OVERLAY, ARGB.color(alpha, tint), null, 0);
        } else { // no light falls out of it
            collector.order(4).submitModel(model, Unit.INSTANCE, pose, RenderTypes.eyes(lights), 0xF000F0, OverlayTexture.NO_OVERLAY, ARGB.color(Math.min(power, 1F), tint), null, 0);
        }
    }

    /** A little paler than the skin it wanders over. */
    private static int stirred(SuitPaint colours) {
        return colours.primary() == 0 ? PALE : ARGB.srgbLerp(0.25F, 0xFF000000 | colours.primary(), -1);
    }

    private static void solid(PoseStack pose, SubmitNodeCollector collector, Model.Simple model, int order, Identifier texture, Identifier mask, int alpha, int tint, int light, int overlay, int outline) {
        RenderType type = mask == null ? RenderTypes.entityCutout(texture) : RenderTypes.entityCutoutDissolve(texture, mask);
        collector.order(order).submitModel(model, Unit.INSTANCE, pose, type, light, overlay, ARGB.color(mask == null ? 255 : alpha, tint), null, outline);
    }
}
