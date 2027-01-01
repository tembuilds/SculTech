package dev.scultech.client.render.scultech;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.client.WarmUp;
import dev.scultech.client.render.rivet.RivetShape;
import dev.scultech.client.render.scultech.ScultechShape.Box;
import dev.scultech.client.render.scultech.ScultechShape.Kind;
import dev.scultech.client.render.silt.SiltShape.Piece;
import dev.scultech.client.render.suit.SuitPlates;
import dev.scultech.client.render.symbiote.SymbioteTypes;
import dev.scultech.form.SuitPaint;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The SculTech suit, limb by limb. While it grows, a pixel is there once the alpha of the tint has reached that of the mask, see tools/ScultechArt.java. */
public final class ScultechBody {
    /** Pictures of a beat on its way through the veins, and ticks that each is seen. */
    public static final int WAVES = 8;
    public static final float WAVE = 3F;
    /** Ticks and pixels a plate slides. */
    private static final float SLIDE = 4F, FROM = 5F;

    private static final Identifier BASE = texture(""), PAINT = texture("_paint"), TRIM = texture("_trim"), LAMP = texture("_lamp"), GLOW = texture("_glow"), VEIN = texture("_vein"), SEAM = texture("_seam"), SPREAD = texture("_spread");
    private static final Identifier[] WAVE_ON = new Identifier[WAVES];

    static {
        for (int i = 0; i < WAVES; i++) WAVE_ON[i] = texture("_wave" + i);
    }

    private static Identifier texture(String name) {
        return SculTech.id("textures/entity/scultech/suit" + name + ".png");
    }

    /** See {@link WarmUp}: sixteen pictures at once would be felt at the first time they come out. */
    public static void preload() {
        WarmUp.textures(List.of(BASE, PAINT, TRIM, LAMP, GLOW, VEIN, SEAM, SPREAD));
        WarmUp.textures(List.of(WAVE_ON));
    }

    /**
     * How all of it looks in this frame.
     *
     * @param upTo  tick of the way on up to which it is there, or less than 0 when it is whole; @param power 0..1, of the lights; @param pulse 0..1, of the veins
     * @param wave  where the beat is, 0..WAVES; @param flash 0..1, of the seam; @param breath -1..1
     */
    public record Look(float upTo, float power, float pulse, float wave, float flash, float breath, SuitPaint colours) {}

    private record Plate(Box box, Model.Simple model) {}

    private record Limb(Model.Simple whole, Model.Simple shell, Model.@Nullable Simple living, List<Plate> plates) {}

    private static @Nullable ScultechBody instance;

    private final Limb[][] limbs = new Limb[2][Piece.ALL.size()];
    /** Of wide arms, each side alone: tech and sculk. Null where a side has nothing. */
    private final Model.@Nullable Simple[][] halves = new Model.Simple[2][Piece.ALL.size()];

    /** Render thread. Nothing in it comes from a resource pack, so it is made once. */
    public static ScultechBody get() {
        if (instance == null) instance = new ScultechBody();
        return instance;
    }

    private ScultechBody() {
        for (Piece piece : Piece.ALL) {
            List<Box> boxes = ScultechShape.worn(false).stream().filter(box -> box.piece() == piece).toList();
            boolean trunk = piece.limb == RivetShape.Limb.HEAD || piece.limb == RivetShape.Limb.BODY, left = piece == Piece.LEFT_ARM || piece == Piece.LEFT_LEG;
            for (int side = 0; side < 2; side++) {
                boolean sculk = side == 1;
                if (trunk) halves[side][piece.ordinal()] = model(boxes, piece, box -> sculk ? box.kind() == Kind.SCULK || box.kind() == Kind.LIVING : box.kind() == Kind.TECH || box.kind() == Kind.PLATE);
                else if (left == sculk) halves[side][piece.ordinal()] = model(boxes, piece, box -> true);
            }
        }
        for (int slim = 0; slim < 2; slim++) for (Piece piece : Piece.ALL) {
            List<Box> boxes = ScultechShape.worn(slim == 1).stream().filter(box -> box.piece() == piece).toList();
            limbs[slim][piece.ordinal()] = new Limb(model(boxes, piece, box -> box.kind() != Kind.LIVING), model(boxes, piece, box -> box.kind() != Kind.LIVING && box.kind() != Kind.PLATE),
                    boxes.stream().anyMatch(box -> box.kind() == Kind.LIVING) ? model(boxes, piece, box -> box.kind() == Kind.LIVING) : null,
                    boxes.stream().filter(box -> box.kind() == Kind.PLATE).map(box -> new Plate(box, model(boxes, piece, other -> other == box))).toList());
        }
    }

    private static Model.Simple model(List<Box> boxes, Piece piece, Predicate<Box> which) {
        return SuitPlates.model(boxes.stream().filter(which).toList(), piece, ScultechShape.TEXTURE_SIZE);
    }

    /** @param at the limb, in pixels, in the model space of the player */
    void submit(PoseStack pose, SubmitNodeCollector collector, Piece piece, boolean slim, Matrix4f at, Look look, int light, int overlay, int outline) {
        if (look.upTo == 0F) return;
        Limb limb = limbs[slim ? 1 : 0][piece.ordinal()];
        pose.pushPose();
        pose.mulPose(new Matrix4f(at).setTranslation(at.m30() / 16F, at.m31() / 16F, at.m32() / 16F));
        layers(pose, collector, look.upTo < 0F ? limb.whole : limb.shell, look, look.upTo >= 0F, light, overlay, outline);
        if (look.upTo >= 0F) for (Plate plate : limb.plates) {
            float left = plate.box.locks() - look.upTo;
            if (left >= SLIDE) continue;
            Vector3f from = new Vector3f(plate.box.cx(), 0F, plate.box.cz()).normalize(FROM / 16F * Mth.square(Math.max(0F, left) / SLIDE));
            pose.pushPose();
            pose.translate(from.x, from.y, from.z);
            layers(pose, collector, plate.model, look, false, light, overlay, outline);
            pose.popPose();
        }
        if (limb.living != null) {
            // It breathes, and never quite as deep as the shell lies under it.
            float wide = 1F + 0.022F * look.breath;
            pose.scale(wide, 1F + 0.006F * look.breath, wide);
            layers(pose, collector, limb.living, look, look.upTo >= 0F, light, overlay, outline);
        }
        pose.popPose();
    }

    /** All of it, standing. In the space of a player's model. @param gap blocks that each half is away from the middle */
    public void stand(PoseStack pose, SubmitNodeCollector collector, float gap, Look look, int light) {
        if (look.upTo == 0F) return;
        for (Piece piece : Piece.ALL) {
            RivetShape.Limb limb = piece.limb;
            Matrix4f at = new Matrix4f().translation(limb.x, limb.y, limb.z);
            if (gap <= 0F) {
                submit(pose, collector, piece, false, at, look, light, OverlayTexture.NO_OVERLAY, 0);
                continue;
            }
            for (int side = 0; side < 2; side++) {
                Model.Simple model = halves[side][piece.ordinal()];
                if (model == null) continue;
                pose.pushPose();
                pose.translate((side == 0 ? -gap : gap) + limb.x / 16F, limb.y / 16F, limb.z / 16F);
                layers(pose, collector, model, look, look.upTo >= 0F, light, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
    }

    private static void layers(PoseStack pose, SubmitNodeCollector collector, Model.Simple model, Look look, boolean grows, int light, int overlay, int outline) {
        int alpha = grows ? Math.clamp((int) (ScultechShape.STEPS * look.upTo), 1, 255) : 255;
        SuitPaint colours = look.colours;
        solid(pose, collector, model, 0, BASE, grows, alpha, 0xFFFFFF, light, overlay, outline);
        if (colours.primary() != 0) solid(pose, collector, model, 1, PAINT, grows, alpha, colours.primary(), light, overlay, 0);
        if (colours.secondary() != 0) solid(pose, collector, model, 2, TRIM, grows, alpha, colours.secondary(), light, overlay, 0);
        float power = look.power;
        if (colours.glow() != 0) { // the glass in that colour, and never quite dark
            solid(pose, collector, model, 1, LAMP, grows, alpha, ARGB.scaleRGB(colours.glow(), 0.35F), light, overlay, 0);
            power = Math.max(power, 0.3F);
        }
        light(pose, collector, model, colours.glow() == 0 ? GLOW : LAMP, grows, alpha, colours.glow() == 0 ? 0xFFFFFF : colours.glow(), power);
        light(pose, collector, model, VEIN, grows, alpha, 0xFFFFFF, look.pulse);
        if (!grows) {
            int now = (int) look.wave;
            float next = look.wave - now;
            light(pose, collector, model, WAVE_ON[now % WAVES], false, alpha, 0xFFFFFF, look.pulse * (1F - next));
            light(pose, collector, model, WAVE_ON[(now + 1) % WAVES], false, alpha, 0xFFFFFF, look.pulse * next);
        }
        light(pose, collector, model, SEAM, false, alpha, 0xFFFFFF, look.flash);
    }

    private static void solid(PoseStack pose, SubmitNodeCollector collector, Model.Simple model, int order, Identifier texture, boolean grows, int alpha, int tint, int light, int overlay, int outline) {
        collector.order(order).submitModel(model, Unit.INSTANCE, pose, grows ? RenderTypes.entityCutoutDissolve(texture, SPREAD) : RenderTypes.entityCutout(texture), light, overlay, ARGB.color(alpha, tint), null, outline);
    }

    private static void light(PoseStack pose, SubmitNodeCollector collector, Model.Simple model, Identifier texture, boolean grows, int alpha, int tint, float strength) {
        if (strength <= 0.02F) return;
        collector.order(4).submitModel(model, Unit.INSTANCE, pose, grows ? SymbioteTypes.spreadingLight(texture, SPREAD) : RenderTypes.eyes(texture), 0xF000F0, OverlayTexture.NO_OVERLAY,
                ARGB.color(grows ? alpha : Math.round(255 * Math.min(strength, 1F)), tint), null, 0);
    }
}
