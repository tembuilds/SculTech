package dev.scultech.client.render.scultech;

import dev.scultech.client.render.suit.SuitPlates;
import org.jspecify.annotations.Nullable;

/** The same body as rigid plates, for the hologram. */
public final class ScultechPlates extends SuitPlates {
    private static @Nullable ScultechPlates instance;

    private ScultechPlates() {
        super("textures/entity/scultech/suit", ScultechShape.TEXTURE_SIZE, ScultechShape.worn(false), 0xFFD8FFF4);
    }

    /** Render thread. Nothing in it comes from a resource pack, so it is made once. */
    public static ScultechPlates get() {
        if (instance == null) instance = new ScultechPlates();
        return instance;
    }
}
