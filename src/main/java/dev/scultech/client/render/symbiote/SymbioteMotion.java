package dev.scultech.client.render.symbiote;

import static dev.scultech.client.render.symbiote.Phase.keys;

import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.symbiote.SymbioteShape.Kind;
import dev.scultech.client.render.symbiote.SymbioteShape.Owner;
import dev.scultech.client.render.symbiote.SymbioteShape.Piece;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** Where every piece is and how it glows, from the frame alone. Pure maths. */
final class SymbioteMotion {
    /** From the pivot of its limb outwards; null while the piece is not there at all. */
    static @Nullable Matrix4f place(Piece p, Phase phase, FormVisual visual) {
        float t = phase.t(), age = visual.age();
        int id = p.id().hashCode();
        float slow = Mth.sin(age * (0.07F + (id & 7) * 0.006F) + id % 19);
        float x = p.x(), y = p.y(), z = p.z(), rx = p.rx(), ry = p.ry(), rz = p.rz(), sx = 1F, sy = 1F, sz = 1F;
        float out = p.slow() > 0F ? phase.leaving() ? 1F - Ease.smooth(Ease.between(t, p.off() - p.slow() * 0.6F, p.off())) : Ease.smooth(Ease.between(t, p.on() - p.slow(), p.on()))
                : phase.leaving() ? 1F - Ease.smooth(Ease.between(t, p.off() - 3.5F, p.off())) : pop(t - p.on(), p.kind() == Kind.CLAW || p.kind() == Kind.RIDGE ? 0.45F : 0.22F);
        switch (p.kind()) {
            case LUMP -> {
                if (phase.leaving()) return null;
                float up = SymbiotePose.bump(t, p.on(), 3F);
                if (up <= 0.02F) return null;
                sx = sy = 0.55F + 0.55F * up;
                sz = up * (1.15F + 0.15F * Mth.sin(t * 3F));
            }
            case DRIP -> {
                if (phase.leaving() || t < p.on() - 5F || t > p.on() + 0.4F) return null;
                sy = t < p.on() - 0.4F ? Ease.smooth(Ease.between(t, p.on() - 5F, p.on() - 0.4F)) * (1F + 0.06F * Mth.sin(t * 4F)) : 1F - Ease.between(t, p.on() - 0.4F, p.on() + 0.4F);
                if (sy <= 0.02F) return null;
                sx = sz = 1.25F - 0.45F * sy;
            }
            case LACE -> {
                if (phase.leaving() || t < p.on() - 0.2F || t > 44.3F) return null;
                sx = Ease.out(Ease.between(t, p.on() - 0.2F, p.on() + 1.6F));
                sy = 1.2F - 0.3F * Ease.between(t, p.on() + 2F, 44F);
                sz = 1F - 0.8F * Ease.smooth(Ease.between(t, p.on() + 1.6F, 43.6F));
                if (sx <= 0.02F) return null;
            }
            case SPLASH -> {
                if (phase.leaving() || t < p.on() - 2F || t > 45F) return null;
                sx = Ease.out(Ease.between(t, p.on() - 2F, p.on() + 1.5F)) * (1F - 0.7F * Ease.smooth(Ease.between(t, 36F, 45F)));
                sz = 0.6F + 0.6F * sx;
                sy = 1F - Ease.between(t, 38F, 45F) * 0.9F;
                if (sx <= 0.02F) return null;
            }
            case EYE -> {
                float open = open(p, phase, age);
                if (out <= 0.02F && !phase.leaving() || !phase.leaving() && t < 43.9F) return null;
                if (phase.leaving() && t > 6F) return null;
                sy = Math.max(0.1F, open);
                sx = 1F + 0.12F * (1F - Math.min(1F, open));
            }
            case RIDGE -> {
                if (out <= 0.02F) return null;
                float alarm = Math.min(1F, Math.abs(visual.toLeft()) * 1.4F);
                rx *= 1F - 0.42F * alarm;
                rx += 0.05F * Mth.sin(age * 0.12F - p.y() * 0.45F) + 0.035F * alarm * Mth.sin(age * 2.3F + id % 5);
                rz += 0.03F * slow;
                sx = sz = Math.min(1.1F, 0.5F + 0.5F * out);
                sy = out * (1F + 0.18F * alarm);
            }
            case CLAW -> {
                if (out <= 0.02F) return null;
                // Fingers play one after the other, and sometimes the whole hand closes.
                boolean toe = p.id().startsWith("toe");
                float play = Mth.sin(age * 0.085F + p.z() * 0.9F), clench = Math.max(0F, Mth.sin(age * 0.023F + (p.x() > 0 ? 2F : 0F)) - 0.72F) * 2.2F;
                if (!toe) {
                    rx += 0.09F * play;
                    rz += (p.limb().x > 0 ? 1F : -1F) * (0.05F * play + 0.5F * clench);
                }
                sx = sz = Math.min(1.1F, 0.4F + 0.6F * out);
                sy = out;
            }
            case FEELER -> {
                if (out <= 0.02F) return null;
                float twitch = Math.max(0F, Mth.sin(age * 0.041F + id % 11) - 0.93F) * 14F;
                rx += 0.07F * slow + 0.12F * twitch * Mth.sin(age * 1.7F);
                rz += 0.06F * Mth.sin(age * 0.09F + id % 5);
                if (p.slow() > 0F) rx -= 0.9F * (1F - out); // lies flat at first and rises as it grows
                sx = sz = Math.min(1.1F, 0.5F + 0.5F * out);
                sy = out;
            }
            default -> { // GROWTH
                if (out <= 0.02F) return null;
                float breath = 1F + 0.014F * Mth.sin(age * 0.08F - p.y() * 0.1F);
                sx = sy = sz = out * breath;
                float open = visual.open();
                if (open > 0F) {
                    // Trembles at full stretch.
                    float wide = open * (1F + 0.05F * Mth.sin(age * 2.9F + id % 7));
                    if (p.id().startsWith("flap")) ry += (p.x() > 0 ? -1.25F : 1.25F) * wide;
                    else if (p.id().startsWith("lid_up")) rx += 1.9F * wide;
                    else if (p.id().startsWith("lid_down")) rx -= 1.9F * wide;
                    else if (p.id().equals("jaw")) rx += 0.55F * wide;
                    else if (p.id().startsWith("sac")) sx = sy = sz = sx * (1F + 0.35F * wide);
                    else if (p.id().startsWith("glow_")) sz *= 1F + 1.6F * wide;
                }
            }
        }
        return new Matrix4f().translation(x, y, z).rotateZYX(rz, ry, rx).scale(sx, sy, sz);
    }

    /** The second skin of one limb: over the clothes at first, then drawn tight. */
    static Matrix4f cover(Piece p, Phase phase, FormVisual visual) {
        float w = phase.tight(p.on()), breath = 1F + 0.012F * Mth.sin(visual.age() * 0.08F - p.y() * 0.1F);
        float sx = 1F, sy = 1F, sz = 1F;
        if (phase.strain() == Owner.STALKER) {
            switch (p.limb()) {
                case HEAD -> { sx = 0.62F; sy = 0.55F; sz = 0.72F; }
                case BODY -> { sx = 0.58F; sz = 0.72F; }
                case LEFT_ARM, RIGHT_ARM -> { sx = 0.58F; sz = 0.58F; }
                default -> { sx = 0.64F; sz = 0.66F; }
            }
        } else if (phase.strain() == Owner.HOWLER) {
            switch (p.limb()) {
                case HEAD -> { sx = 0.86F; sy = 0.92F; sz = 0.9F; }
                case BODY -> { sx = 0.9F; sz = 0.9F; }
                default -> { sx = 0.86F; sz = 0.86F; }
            }
        } else if (phase.strain() == Owner.GRAPPLER) {
            switch (p.limb()) {
                case HEAD -> { sx = 0.82F; sy = 0.84F; sz = 0.86F; }
                case BODY -> { sx = 0.72F; sz = 0.8F; }
                case LEFT_ARM, RIGHT_ARM -> { sx = 0.56F; sz = 0.56F; }
                default -> { sx = 0.7F; sz = 0.72F; }
            }
        } else {
            switch (p.limb()) {
                case HEAD -> { sx = 0.94F; sy = 0.9F; sz = 0.96F; }
                case BODY -> { sx = 0.98F; sz = 1.05F; }
                default -> { }
            }
        }
        // It flinches where it has just closed.
        float since = phase.leaving() ? -1F : phase.t() - p.on(), swell = since > -6F && since < 6F ? 0.07F * SymbiotePose.bump(since, 0F, 6F) : 0F;
        return new Matrix4f().translation(p.x(), p.y(), p.z())
                .scale((1F + (sx - 1F) * w) * breath + swell, 1F + (sy - 1F) * w, (1F + (sz - 1F) * w) * breath + swell);
    }

    /** 0 before, over the top at the tick, then 1. */
    static float pop(float since, float over) {
        if (since < -1.8F) return 0F;
        if (since < 0F) return (1F + over) * Ease.in((since + 1.8F) / 1.8F);
        return 1F + over * (float) (Math.exp(-since * 0.75F) * Math.cos(since * 2.1F));
    }

    /** Eyelids: 0 shut .. 1 open. They open at 44, not together, and blink once at 47, not together either. */
    static float open(Piece p, Phase phase, float age) {
        int i = p.id().charAt(p.id().length() - 1) - '0';
        float t = phase.t();
        if (phase.leaving()) return 1F - Ease.smooth(Ease.between(t, i * 0.6F, 1.6F + i * 0.6F));
        if (phase.settled()) return CultureModel.blink(age, p.id().hashCode() * 31);
        float since = t - 44F - new float[] {0F, 0.9F, 0.6F, 0.3F}[i], blink = new float[] {47F, 47.9F, 47.3F, 48.3F}[i];
        float up = since < 0F ? 0F : since < 0.7F ? 1.35F * since / 0.7F : 1F + 0.35F * (float) Math.exp(-(since - 0.7F) * 1.5F);
        return Math.min(up, 1F - SymbiotePose.bump(t, blink, 0.9F));
    }

    // ---- light ----

    /** 0..1, a knock that runs from the breastbone outwards. Hungry: fast and thin. */
    static float pulse(FormVisual visual, float distance, boolean calm) {
        int vigor = visual.vigor();
        if (vigor <= 0) return 0.05F;
        float period = vigor == 1 ? 13F : 42F - 4F * vigor, floor = vigor == 1 ? 0.16F : 0.2F + 0.085F * vigor, high = vigor == 1 ? 0.6F : 1F;
        float beat = CultureModel.heartbeat(visual.age() - distance * 0.32F, period);
        return floor + (high - floor) * beat * (calm ? 0.45F : 1F);
    }

    /** Roughly from the breastbone to a piece, in pixels. */
    static float distance(Piece p) {
        float x = p.limb().x + p.x(), y = p.limb().y + p.y() - 3F, z = p.limb().z + p.z();
        return p.kind() == Kind.COVER ? (p.limb().y > 5F ? 13F : Math.abs(p.limb().x) > 3F ? 7F : p.limb().ordinal() == 0 ? 6F : 1F) : Mth.sqrt(x * x + y * y + z * z);
    }

    /** How far the veins on bare skin reach, 0..1 of the way to the fingertips; 0 = none. */
    static float reach(Piece p, Phase phase, FormVisual visual) {
        float f = visual.frame();
        if (visual.sceneType() == null) return 0F;
        return switch (visual.sceneType()) {
            case SYMBIOTE_MANIFEST -> keys(f, 0, 0.02F, 6, 0.45F, 13, 0.72F, 19, 1F);
            case SYMBIOTE_FIRST_BOND -> keys(f, 10, 0F, 12.8F, 0.2F, 15, 0.16F, 17.8F, 0.32F, 20, 0.27F, 22.8F, 0.42F, 25, 0.38F, 27.8F, 0.55F, 44, 0.62F, 60, 1F);
            case SYMBIOTE_RETRACT -> keys(f, 0, 1F, 8, 1F, 20, 0.1F, 24, 0F);
            case REFUSE_SUIT -> p.limb().name().equals("LEFT_LEG") ? keys(f, 2, 0F, 18, 0.95F, 25, 1F, 30, 0F) : p.limb().name().equals("BODY") ? keys(f, 0, 0F, 12, 0.24F, 24, 0.3F, 30, 0F) : 0F;
            case SEVERANCE -> keys(f, 0, 0F, 5, 1F, 9, 1F, 40, 0.14F, 60, 0.12F, 76, 0.06F, 80, 0F);
            default -> 0F;
        };
    }

    private SymbioteMotion() {}
}
