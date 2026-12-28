package dev.scultech.form;

import net.minecraft.server.level.ServerPlayer;

/** What the form code needs from an incubation cradle for severance. Implemented by the block entity of its lower half. */
public interface SymbioteVessel {
    /** Empty? Asked at the start and once more at the end. */
    boolean canReceive(ServerPlayer player);

    /** Takes the symbiote in. Returns false, and changes nothing, if that is not possible any more. */
    boolean receive(SymbioteData symbiote);
}
