package dev.scultech.form;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * One audible or visible moment of a scene. Played by every client itself when the scene's frame crosses the tick.
 *
 * @param part     where on the body, null = at the feet
 * @param sound    vanilla sound event id, null = silent
 * @param particle id of a particle type without parameters, null = none
 * @param kick     strength of the camera kick in degrees for the person in the scene, 0 = none
 */
public record Beat(int tick, @Nullable BodyPart part, @Nullable Identifier sound, float volume, float pitch,
                   @Nullable Identifier particle, int count, float kick) {
    static Beat sound(int tick, @Nullable BodyPart part, String sound, float volume, float pitch) {
        return new Beat(tick, part, Identifier.withDefaultNamespace(sound), volume, pitch, null, 0, 0F);
    }

    /** A hard contact: sound, sparks and a kick. */
    static Beat hit(int tick, BodyPart part, String sound, float pitch, int sparks, float kick) {
        return new Beat(tick, part, Identifier.withDefaultNamespace(sound), 0.8F, pitch,
                Identifier.withDefaultNamespace("electric_spark"), sparks, kick);
    }

    static Beat puff(int tick, @Nullable BodyPart part, String sound, float volume, float pitch, String particle, int count) {
        return new Beat(tick, part, Identifier.withDefaultNamespace(sound), volume, pitch,
                Identifier.withDefaultNamespace(particle), count, 0F);
    }
}
