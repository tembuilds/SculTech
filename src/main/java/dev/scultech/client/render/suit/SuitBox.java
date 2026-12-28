package dev.scultech.client.render.suit;

import org.jspecify.annotations.Nullable;

/** One box of a table that both the model and its texture are made from. Pixels; u, v: corner of its unfolded faces, laid out as ModelPart does. */
public interface SuitBox {
    /** Turned around a point of the limb, as ModelPart turns: z, then y, then x, radians. The box is measured from that point then. */
    record Tilt(float px, float py, float pz, float xRot, float yRot, float zRot) {}

    Enum<?> piece();

    float x();

    float y();

    float z();

    int w();

    int h();

    int d();

    float grow();

    int u();

    int v();

    default @Nullable Tilt tilt() {
        return null;
    }
}
