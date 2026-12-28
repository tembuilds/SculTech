package dev.scultech.client.render.silt;

import dev.scultech.client.render.suit.SuitPlates;
import org.jspecify.annotations.Nullable;

/** The skin of the SILT. */
public final class SiltPlates extends SuitPlates {
    private static @Nullable SiltPlates instance;

    private SiltPlates() {
        super("textures/entity/silt/suit", SiltShape.TEXTURE_SIZE, SiltShape.BOXES, 0xFFEEFFC4);
    }

    /** Render thread. Nothing in it comes from a resource pack, so it is made once. */
    public static SiltPlates get() {
        if (instance == null) instance = new SiltPlates();
        return instance;
    }
}
