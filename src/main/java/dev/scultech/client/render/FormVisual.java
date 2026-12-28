package dev.scultech.client.render;

import dev.scultech.SculTech;
import dev.scultech.form.BodyPart;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitPaint;
import net.minecraft.util.context.ContextKey;
import org.jspecify.annotations.Nullable;

/**
 * Everything the renderers may know about one player's form in one frame. Immutable: it is read later in the frame.
 *
 * @param worn    null while nothing is worn (a refusal scene, or a hidden symbiote that only shows veins)
 * @param genome  the hosted symbiote, or null
 * @param scene   the running scene, or null when settled
 * @param frame   0..scene length, already interpolated. 0 without a scene
 * @param vigor   0 empty .. 4 full
 * @param age     the player's age in ticks incl. partial tick, for idle motion
 * @param toLeft  where the nearest hostile is, -1 right .. 1 left, 0 none (symbiote bristling)
 * @param paint   of the suit
 * @param stowed  the suit is folded up on the back
 * @param open    0..1: a Howler's chest while it draws breath, a Brood's back while it calls
 */
public record FormVisual(@Nullable FormType worn, @Nullable Genome genome, @Nullable Scene scene, float frame, int vigor, float age, float toLeft,
                         SuitPaint paint, boolean stowed, float open) {
    /** Compared by identity, so there must be exactly one instance. */
    public static final ContextKey<FormVisual> KEY = new ContextKey<>(SculTech.id("form_visual"));

    public static @Nullable FormVisual of(FormState state, long gameTime, float partialTick, float age, float toLeft, float open) {
        if (state.worn().isEmpty() && state.scene().isEmpty() && state.genome().isEmpty() && !pack(state)) return null;
        Scene scene = state.scene().orElse(null);
        if (scene != null && scene.type().surgical()) return null; // nothing is worn in it: the table draws all of it
        return new FormVisual(state.worn().orElse(null), state.genome().orElse(null), scene,
                scene == null ? 0F : scene.frame(gameTime, partialTick), state.vigor(), age, toLeft, state.colours(), pack(state), open);
    }

    /** Only a Rivet folds up. A Starling that is with its owner is not seen. */
    private static boolean pack(FormState state) {
        return state.carries(FormType.RIVET);
    }

    public @Nullable SceneType sceneType() {
        return scene == null ? null : scene.type();
    }

    public boolean in(SceneType type) {
        return sceneType() == type;
    }

    /** Worn and nothing moving. */
    public boolean settled() {
        return worn != null && scene == null;
    }

    /** Is this body part covered at this frame? */
    public boolean covers(BodyPart part) {
        if (worn == null) return false;
        return scene == null || scene.type().kind == SceneType.Kind.NEUTRAL || scene.type().protects(part, frame);
    }
}
