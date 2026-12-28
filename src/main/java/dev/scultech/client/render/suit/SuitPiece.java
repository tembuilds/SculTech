package dev.scultech.client.render.suit;

import dev.scultech.client.render.rivet.RivetShape.Limb;
import org.joml.Vector3f;

/** One rigid part of a suit, whichever suit it is. An enum constant, so it can be compared with ==. No Minecraft classes: the texture makers load it too. */
public interface SuitPiece {
    /** How a gripper takes it. forward: the way the hand points; across: the way the jaws move; grasp: half the distance between them, pixels. In the space of the piece. */
    record Hold(Vector3f forward, Vector3f across, float grasp) {}

    Limb limb();

    /** 1.. in the order the gantry welds them: it is there as soon as the suit has that many sections. */
    int section();

    /** Where it is held, relative to the limb's pivot. A new vector each time. */
    Vector3f grip();

    /** Where that point hangs on the gantry, model space. A new vector each time. */
    Vector3f hook();

    /** Around y, on its hook: the side it is held by looks to the front. */
    float hungDegrees();

    Hold hold();

    /** Which arm brings it: the one on the player's left hand side, or the other. */
    boolean leftArm();

    /** Hangs in the middle of the pad, in the ring, and not on a column. No arm holds it. */
    boolean inPad();

    /** The piece it hangs on and is carried with, mostly itself. */
    default SuitPiece holder() {
        return this;
    }

    /** How far around y it is turned while it is welded, to show its outside to the torch. */
    default float workDegrees() {
        return 0F;
    }
}
