package dev.scultech.form;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What the rules remember about a player between two ticks. Not saved: starting from scratch after login or respawn is always fine. */
final class Body {
    private static final Map<ServerPlayer, Body> ALL = new WeakHashMap<>();

    /** Counts the ticks this player lived through. Unlike the game time it also runs during "tick freeze". */
    int clock;
    int lastHurt = -1000;
    /** Until then, holding the form key again drops the armour that does not fit into the inventory. */
    int dropArmourUntil = -1;

    /** Kills in a row, and until when they count. */
    int frenzy;
    int frenzyUntil = -1;

    /** Waiting for the Starling's home to load, -1 = not. And: the armour may be dropped. */
    int callUntil = -1;
    boolean callDrops;
    /** Nobody asked for it: the Reflex Beacon did, if the suit has one. And from when on it may do so again. */
    boolean callAuto;
    int reflexFrom;
    /** The same for a SILT: it comes out in the next tick. */
    boolean reflexOut;
    /** Looking for a crash copy at home until then, -1 = no. */
    int copyUntil = -1;

    // Flight.
    boolean boost;
    /** Where their own game says they are, and whether they stand there. By the end of a tick the server has let them fall a little by itself. */
    Vec3 place = Vec3.ZERO;
    boolean ground;
    @Nullable Vec3 lastPlace;
    /** Ticks in the air without saying so. */
    int hanging;
    /** Ticks flown and blocks covered since the last bill. */
    int flown;
    double way;

    /** On a nanobot fabricator, and the sneak key was up since. */
    boolean lying, sneakReleased;

    private int sceneSeed;
    private SceneType sceneType;
    private float frameBefore = -1F;
    private float frame = -1F;

    static Body of(ServerPlayer player) {
        return ALL.computeIfAbsent(player, p -> new Body());
    }

    void follow(Scene scene, long gameTime) {
        boolean same = scene.type() == sceneType && scene.seed() == sceneSeed;
        frameBefore = same ? frame : -1F;
        frame = scene.frame(gameTime, 0F);
        sceneType = scene.type();
        sceneSeed = scene.seed();
    }

    /** True once, in the tick in which the scene plays past this moment. Never backwards, never while frozen. */
    boolean passed(Scene scene, int tick) {
        return scene.rate() > 0F && frameBefore < tick && tick <= frame;
    }
}
