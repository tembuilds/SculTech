package dev.scultech.form;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What the form code needs from a gantry pad. Implemented by its block entity, found at the block the player stands in or on. */
public interface SuitDock {
    enum Answer {
        READY, NO_SUIT, UNFINISHED, NO_ARMS, NO_POWER, BUSY, NOT_YOURS;

        /** Under "message.scultech.". */
        final String message = name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Can it dress someone now? READY also means that the price of dressing (10,000 FE) is there. */
    Answer canDress(ServerPlayer player);

    /** Pays the price and hands over the suit item. The dock forgets it: a suit is only ever in one place. Only after READY. */
    ItemStack release(ServerPlayer player);

    /** What hangs here, or empty. Not to be kept or changed. */
    ItemStack docked();

    /** Its owner called it from afar: hands over the suit and forgets it. Costs the dock nothing. Empty while someone else is busy with it. */
    ItemStack recall(ServerPlayer player);

    /** Can a worn suit be hung up here: no other suit docked, both arms there, nothing going on? */
    boolean canTakeBack(ServerPlayer player);

    /** Hangs up a suit, by hand. Returns false, and changes nothing, if that is not possible (any more). */
    boolean dock(ItemStack suit);

    /** The same for a suit that somebody wore or had with them: it stays the very same one, and does not jump at whoever stands there. */
    default boolean comeHome(ItemStack suit) {
        return dock(suit);
    }

    /** Keeps one piece of the player's own armour in the pad's armour slots. Returns what did not fit. */
    ItemStack storeArmour(ItemStack armour);

    /** Gives back a piece kept by {@link #storeArmour} that looks exactly like this one, so it can be put on again. Empty if there is none. */
    default ItemStack takeArmour(ItemStack like) {
        return ItemStack.EMPTY;
    }

    /** Asked every tick of a scene. False, for example without both arms, ends the scene and the suit folds up on the player's back. */
    default boolean intact() {
        return true;
    }

    /** Where the player stands during the scene (feet), and which way they face. */
    Vec3 anchor();

    float yaw();
}
