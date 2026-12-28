package dev.scultech.form;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What the form code needs from a nanobot fabricator. Implemented by its block entity. */
public interface ImplantTable {
    /** An implant that was taken out lies in it, so nothing has to be made. */
    boolean holdsImplant();

    /** All parts for a new one are in it. */
    boolean stocked();

    /** The FE for the implant that would be made or put in now are there. Always for someone in creative. */
    boolean powered(ServerPlayer player);

    /** Somebody else lies on it. */
    boolean taken(ServerPlayer player);

    /** Pays with parts and FE, or with the implant that lies in it and FE, and hands it over. Empty, and nothing taken, if anything is missing. */
    ItemStack assemble(ServerPlayer player);

    /** Takes an implant out of a player's hands. False, and nothing changed, if one lies in it already. */
    boolean receive(ItemStack implant);

    /** To disk, at once. */
    void save();

    /** Still there, both halves. */
    boolean intact();

    /** Where the player's head rests, and which way they look when they look at their feet. */
    Vec3 anchor();

    float yaw();
}
