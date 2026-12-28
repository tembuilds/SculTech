package dev.scultech.client.render.rivet;

import dev.scultech.client.render.rivet.RivetShape.Limb;
import dev.scultech.client.render.rivet.RivetShape.Pack;
import dev.scultech.client.render.rivet.RivetShape.Piece;
import dev.scultech.client.render.suit.SuitPiece;
import dev.scultech.form.SceneType;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The choreography of the gantry: where every plate and both grippers are at any frame. Pure maths, one source for the plates on the player and
 * for the arms beside them. All positions are model space of the player, in pixels (+y down, -z front, +x the player's left).
 */
public final class RivetMotion {
    /** @param matrix from the limb's own space to model space, pixels; @param flash 0..1 seam glow just after contact; @param power 0..1 lamps */
    public record Placement(Matrix4f matrix, boolean locked, float flash, float power) {}

    /** Ticks a piece is pressed on after contact. */
    private static final float PRESS = 2F;
    /** The clap holds both plates wide here before slamming. */
    private static final float STANDOFF = 11F;

    private static final List<Piece> LEFT = carried(true);
    private static final List<Piece> RIGHT = carried(false);

    private static List<Piece> carried(boolean leftArm) {
        return Stream.of(Piece.values()).filter(p -> p.leftArm == leftArm && p != Piece.BELT && p != Piece.VISOR)
                .sorted(java.util.Comparator.comparingInt((Piece p) -> p.contact)).toList();
    }

    // ---- plates ----

    /** A finished suit that is simply worn. */
    public static Placement worn(Piece piece, Function<Limb, Matrix4f> limbs, float power) {
        return new Placement(new Matrix4f(limbs.apply(piece.limb)), true, 0F, power);
    }

    /** Hanging on the columns, belt in the pad. */
    public static Placement docked(SuitPiece piece) {
        return new Placement(at(piece, piece.hook(), hung(piece)), false, 0F, 0F);
    }

    /**
     * @param near first person: the piece comes from close by, along the limb, instead of from its column
     * @return null while the piece is not to be seen
     */
    public static @Nullable Placement during(SceneType scene, float frame, Piece piece, Function<Limb, Matrix4f> limbs, boolean near) {
        return switch (scene) {
            case RIVET_DRESS -> dress(frame, piece, limbs, near);
            case RIVET_UNDRESS -> undress(frame, piece, limbs, near);
            case RIVET_EJECT -> eject(frame, piece, limbs, near);
            case RIVET_UNFOLD -> unfold(frame, piece, limbs, near);
            case REFUSE_SUIT -> refuse(frame, piece, limbs);
            default -> docked(piece);
        };
    }

    private static @Nullable Placement dress(float frame, Piece piece, Function<Limb, Matrix4f> limbs, boolean near) {
        Matrix4f limb = limbs.apply(piece.limb);
        Matrix4f result;
        float since = frame - piece.contact;
        boolean locked = since >= 0F;
        if (locked) {
            // Pressed in a little too far, then back.
            float press = since < PRESS ? 0.7F * (float) Math.sin(since / PRESS * Math.PI) : 0F;
            Vector3f in = approach(piece).mul(-press);
            result = new Matrix4f(limb).translate(in);
        } else {
            float pick = pick(piece);
            if (frame < pick) {
                if (near) return null;
                result = docked(piece).matrix;
            } else {
                result = at(piece, path(piece, frame, limb, near), carried(piece, frame, limb));
            }
        }
        if (piece == Piece.VISOR) {
            float shut = frame < 100F ? 1F - Ease.smooth(Ease.between(frame, 92F, 97F)) : Ease.in(Ease.between(frame, 105F, 108F));
            float bounce = frame > 108F && frame < 111F ? 0.08F * (float) Math.sin((frame - 108F) / 3F * Math.PI) : 0F;
            hinge(result, 1F - shut + bounce);
        }
        float landed = piece == Piece.VISOR ? frame - 108F : since;
        float flash = landed < 0F ? 0F : 0.75F * (1F - Ease.between(landed, 0.5F, 4.5F));
        return new Placement(result, locked, flash, power(piece, frame));
    }

    /** The light starts in the chest at 112 and reaches hands, feet and eyes at 118. */
    private static float power(Piece piece, float frame) {
        float from = switch (piece) {
            case CHEST, BACK -> 112F;
            case BELT, SHOULDER_LEFT, SHOULDER_RIGHT -> 113.5F;
            case GAUNTLET_LEFT, GAUNTLET_RIGHT, GREAVE_LEFT, GREAVE_RIGHT -> 115F;
            default -> 116.5F;
        };
        return Ease.between(frame, from, from + 2F);
    }

    private static int leaves(Piece piece) {
        return switch (piece) {
            case HELMET, VISOR -> 10;
            case SHOULDER_LEFT, GAUNTLET_LEFT -> 20;
            case SHOULDER_RIGHT, GAUNTLET_RIGHT -> 24;
            case CHEST, BACK -> 34;
            case BELT -> 40;
            case BOOT_LEFT, GREAVE_LEFT -> 46;
            case BOOT_RIGHT, GREAVE_RIGHT -> 50;
        };
    }

    private static final float HOME = 7F; // ticks from the limb back to the hook

    private static @Nullable Placement undress(float frame, Piece piece, Function<Limb, Matrix4f> limbs, boolean near) {
        Matrix4f limb = limbs.apply(piece.limb);
        float since = frame - leaves(piece);
        float power = piece == Piece.CHEST ? 1F - Ease.between(frame, 4F, 9F) : 1F - Ease.between(frame, 0F, 4F);
        Matrix4f result;
        if (since < 0F) {
            result = new Matrix4f(limb);
        } else {
            float t = Ease.between(since, 0F, HOME);
            if (near && t >= 1F) return null;
            result = at(piece, away(piece, t, limb, near), returned(piece, t, limb));
        }
        if (piece == Piece.VISOR) hinge(result, Ease.out(Ease.between(frame, 1F, 5F)) * (1F - Ease.between(frame, 14F, 18F)));
        return new Placement(result, since < 0F, 0F, power);
    }

    private static Vector3f away(Piece piece, float t, Matrix4f limb, boolean near) {
        Vector3f on = grip(piece, limb);
        // A shoulder leaves together with its gauntlet, as one arm, like a greave with its boot.
        Piece leader = piece == Piece.SHOULDER_LEFT ? Piece.GAUNTLET_LEFT : piece == Piece.SHOULDER_RIGHT ? Piece.GAUNTLET_RIGHT : piece;
        Vector3f off = new Vector3f(on).add(limb.transformDirection(approach(leader)).mul(STANDOFF));
        Vector3f home = near ? standoff(piece, limb, 34F) : piece.hook();
        return t < 0.35F ? on.lerp(off, Ease.smooth(t / 0.35F)) : off.lerp(home, Ease.smooth((t - 0.35F) / 0.65F));
    }

    private static @Nullable Placement eject(float frame, Piece piece, Function<Limb, Matrix4f> limbs, boolean near) {
        Matrix4f limb = limbs.apply(piece.limb);
        // From top to bottom, head at 0, feet at 4.
        float height = limb.transformPosition(new Vector3f(piece.cx, piece.cy, piece.cz)).y; // -9 .. 22
        float blown = (height + 9F) / 31F * 3F;
        if (frame < blown) return new Placement(new Matrix4f(limb), true, 0F, 1F - Ease.between(frame, 0F, 2F));
        float called = 9F + (piece == Piece.VISOR ? Piece.HELMET : piece).ordinal() * 0.65F; // boots first, helmet last
        if (frame >= called + 5F) return null;
        Vector3f on = grip(piece, limb);
        Vector3f out = new Vector3f(on.x, (on.y - 8F) * 0.4F, on.z);
        if (out.lengthSquared() < 1F) out.set(0F, -1F, 0F);
        out.normalize(10F); // 0.6 blocks
        float burst = Ease.out(Ease.between(frame, blown, blown + 5F));
        float drift = (float) Math.sin(frame * 0.35F + piece.ordinal()) * 0.5F;
        Vector3f hang = new Vector3f(on).add(new Vector3f(out).mul(burst)).add(0F, drift * burst, 0F);
        float fold = Ease.in(Ease.between(frame, called, called + 5F));
        hang.lerp(inside(limbs, near), fold);
        float spin = burst * 0.5F + fold * 5F;
        Quaternionf rotation = limb.getNormalizedRotation(new Quaternionf())
                .rotateXYZ(spin * (piece.ordinal() % 3 - 1), spin * (piece.leftArm ? 1F : -1F), 0F);
        Matrix4f result = new Matrix4f().translation(hang).rotate(rotation).scale(1F - 0.85F * fold).translate(-piece.cx, -piece.cy, -piece.cz);
        return new Placement(result, false, 1F - Ease.between(frame, blown, blown + 4F), 0F);
    }

    /** Where the plates vanish: in the pack, or behind the arm in first person, where there is no back to be seen. */
    private static Vector3f inside(Function<Limb, Matrix4f> limbs, boolean near) {
        return near ? new Vector3f(0F, 8F, 13F) : limbs.apply(Limb.BODY).transformPosition(new Vector3f(0F, 5F, 4F));
    }

    private static final float FLIGHT = 7F; // ticks from the pack to the limb

    /** When the piece lands. The locks of {@link SceneType#RIVET_UNFOLD} are the same numbers. */
    private static float lands(Piece piece) {
        return switch (piece) {
            case BOOT_LEFT -> 8F;
            case BOOT_RIGHT -> 9F;
            case GREAVE_LEFT -> 10F;
            case GREAVE_RIGHT -> 11F;
            case BELT -> 12F;
            case GAUNTLET_LEFT, GAUNTLET_RIGHT -> 13F;
            case SHOULDER_LEFT, SHOULDER_RIGHT -> 14F;
            case CHEST -> 16F;
            case BACK -> 18F; // where the pack was
            case HELMET, VISOR -> 20F;
        };
    }

    private static @Nullable Placement unfold(float frame, Piece piece, Function<Limb, Matrix4f> limbs, boolean near) {
        Matrix4f limb = limbs.apply(piece.limb);
        float lands = lands(piece), power = Ease.between(frame, 20F, 23F);
        if (frame >= lands) return new Placement(new Matrix4f(limb), true, 0.75F * (1F - Ease.between(frame, lands + 0.5F, lands + 4F)), power);
        float t = Ease.between(frame, lands - FLIGHT, lands);
        if (t <= 0F) return null;
        // Out of the pack, around the body, and on from its own side.
        Vector3f on = grip(piece, limb), wide = new Vector3f(on).add(limb.transformDirection(approach(piece)).mul(12F));
        if (piece == Piece.CHEST) wide.add(0F, -14F, 0F);
        else if (piece.limb != Limb.HEAD) wide.add(0F, 0F, 5F);
        Vector3f start = near ? standoff(piece, limb, 34F) : inside(limbs, false);
        Vector3f at = start.lerp(wide, Ease.out(t)).lerp(new Vector3f(wide).lerp(on, Ease.in(t)), Ease.smooth(t));
        float spin = (1F - Ease.smooth(t)) * 4F;
        Quaternionf rotation = turn(limb).rotateXYZ(spin * (piece.ordinal() % 3 - 1), spin * (piece.leftArm ? 1F : -1F), 0F);
        Matrix4f result = at(piece, at, rotation);
        float size = 0.15F + 0.85F * Ease.smooth(t / 0.6F);
        return new Placement(result.scaleAround(size, piece.cx, piece.cy, piece.cz), false, 0F, 0F);
    }

    // ---- the pack ----

    public static Placement packed(Pack part, Matrix4f body, float power) {
        return pack(part, body, 1F, 0F, 0F, 0F, power);
    }

    /** Its case grows on the back, catches the plates and snaps shut: sides, door, lid. Unfolding is the other way round, and at the end the back plate is there instead. */
    public static @Nullable Placement packDuring(SceneType scene, float frame, Pack part, Matrix4f body) {
        if (scene == SceneType.RIVET_EJECT) {
            float size = Ease.out(Ease.between(frame, 8F, 12F));
            return size <= 0F ? null : pack(part, body, size, 1F - Ease.in(Ease.between(frame, 17F, 19F)), 1F - Ease.in(Ease.between(frame, 19F, 21F)),
                    1F - Ease.in(Ease.between(frame, 21F, 23F)), Ease.between(frame, 22F, 24F));
        }
        float size = 1F - Ease.in(Ease.between(frame, 14F, 18F));
        return size <= 0F ? null : pack(part, body, size, Ease.out(Ease.between(frame, 2F, 4F)), Ease.out(Ease.between(frame, 1F, 3F)), Ease.out(Ease.between(frame, 0F, 2F)),
                1F - Ease.between(frame, 0F, 3F));
    }

    /** @param sides 0 shut .. 1 open, like door and lid */
    private static Placement pack(Pack part, Matrix4f body, float size, float sides, float door, float lid, float power) {
        Matrix4f at = new Matrix4f(body).translate(0F, 6F, 2F).scale(Math.max(size, 0.01F)).translate(0F, -6F, -2F);
        switch (part) {
            case SIDE_LEFT -> at.translate(4F, 0F, 2F).rotateY(1.4F * sides).translate(-4F, 0F, -2F);
            case SIDE_RIGHT -> at.translate(-4F, 0F, 2F).rotateY(-1.4F * sides).translate(4F, 0F, -2F);
            case DOOR -> at.translate(0F, 8F, 5F).rotateX(-1.6F * door).translate(0F, -8F, -5F);
            case LID -> at.translate(0F, 1F, 2F).rotateX(1.7F * lid).translate(0F, -1F, -2F);
            case CASE -> {}
        }
        return new Placement(at, false, 0F, power);
    }

    /** Only the left boot moves: taken, brought close, slapped back at 24. */
    private static Placement refuse(float frame, Piece piece, Function<Limb, Matrix4f> limbs) {
        if (piece != Piece.BOOT_LEFT || frame < 6F) return docked(piece);
        Vector3f grip = refusedBoot(frame, limbs.apply(piece.limb));
        float spin = frame < 24F ? 0F : (1F - Ease.between(frame, 24F, 30F)) * 9F;
        return new Placement(at(piece, grip, new Quaternionf().rotateZ(spin).mul(refusedTurn(frame, limbs.apply(piece.limb)))), false, 0F, 0F);
    }

    private static Vector3f refusedBoot(float frame, Matrix4f limb) {
        Vector3f near = standoff(Piece.BOOT_LEFT, limb, 6F);
        Vector3f home = Piece.BOOT_LEFT.hook();
        if (frame < 24F) return home.lerp(near, Ease.smooth(Ease.between(frame, 6F, 20F)));
        float t = Ease.between(frame, 24F, 29F);
        return near.lerp(home, Ease.out(t)).add(0F, -9F * (float) Math.sin(t * Math.PI), 0F);
    }

    private static Quaternionf refusedTurn(float frame, Matrix4f limb) {
        float there = frame < 24F ? Ease.smooth(Ease.between(frame, 6F, 18F)) : 1F - Ease.smooth(Ease.between(frame, 24F, 29F));
        return hung(Piece.BOOT_LEFT).slerp(turn(limb), there);
    }

    // ---- grippers ----

    /**
     * @param position between the tips of the jaws; @param rotation of the gripper: +y points out of the hand, x is the way the jaws move
     * @param grasp    half the distance between the closed jaws, pixels; @param open 0 closed .. 1 wide; @param carrying whether something is held
     * @param tool     0..1: the nozzle between the jaws is out, for rivets and welding
     */
    public record Gripper(Vector3f position, Quaternionf rotation, float grasp, float open, boolean carrying, float tool) {
        /** From this one to another. For changes between idling, welding and scenes. */
        public Gripper blend(Gripper to, float t) {
            return new Gripper(new Vector3f(position).lerp(to.position, t), new Quaternionf(rotation).slerp(to.rotation, t), grasp + (to.grasp - grasp) * t,
                    open + (to.open - open) * t, t < 0.5F ? carrying : to.carrying, tool + (to.tool - tool) * t);
        }
    }

    /** Where an arm rests when it has nothing to do: gripper tucked in front of its column. */
    public static Vector3f rest(boolean leftArm) {
        return new Vector3f(leftArm ? 19F : -19F, -12F, -12F);
    }

    private static Gripper resting(boolean leftArm) {
        return new Gripper(rest(leftArm), pointing(new Vector3f(leftArm ? -0.35F : 0.35F, 0.75F, -0.55F)), 2F, 0.25F, false, 0F);
    }

    public static Gripper gripper(SceneType scene, float frame, boolean leftArm) {
        Function<Limb, Matrix4f> limbs = RivetPose::limb;
        return switch (scene) {
            case RIVET_DRESS -> dressing(frame, leftArm, limbs);
            case RIVET_UNDRESS -> undressing(frame, leftArm, limbs);
            case REFUSE_SUIT -> refusing(frame, leftArm, limbs);
            default -> resting(leftArm);
        };
    }

    private static Gripper dressing(float frame, boolean leftArm, Function<Limb, Matrix4f> limbs) {
        List<Piece> pieces = leftArm ? LEFT : RIGHT;
        Gripper from = resting(leftArm);
        float left = 2F; // when the arm sets out from there
        for (Piece piece : pieces) {
            float pick = pick(piece);
            Matrix4f limb = limbs.apply(piece.limb);
            if (frame < pick) return travel(from, holding(piece, piece.hook(), hung(piece)), Ease.between(frame, left, pick - 0.5F), leftArm);
            if (frame < piece.contact) return holding(piece, path(piece, frame, limb, false), carried(piece, frame, limb));
            from = holding(piece, grip(piece, limb), turn(limb));
            left = piece.contact + PRESS;
            if (frame < left) return from;
        }
        if (!leftArm && frame < 97F) { // the rivet run: one per tick from 88 to 95
            float t = frame - 88F;
            if (t < 0F) return travel(from, rivet(rivetAt(0)), Ease.between(frame, left, 88F), false);
            int i = Math.min((int) t, RivetShape.RIVETS.length - 1);
            Vector3f here = rivetAt(i), next = rivetAt(Math.min(i + 1, RivetShape.RIVETS.length - 1));
            float part = t - i;
            float hop = part < 1F ? (float) Math.sin(Ease.clamp(part) * Math.PI) * 2.5F : 0F;
            return rivet(here.lerp(next, Ease.smooth(part)).add(0F, 0F, -hop));
        }
        if (!leftArm) {
            from = rivet(rivetAt(RivetShape.RIVETS.length - 1));
            left = 97F;
        }
        return travel(from, resting(leftArm), Ease.between(frame, left, left + 10F), leftArm);
    }

    private static Vector3f rivetAt(int i) {
        float[] r = RivetShape.RIVETS[i];
        return new Vector3f(r[0], r[1], r[2] - 0.8F);
    }

    /** Tool out, pressed on from the front. */
    private static Gripper rivet(Vector3f at) {
        return new Gripper(at, pointing(new Vector3f(0.45F, 0.25F, 1F)), 2F, 0F, false, 1F);
    }

    private static final List<Piece> OFF_LEFT = List.of(Piece.HELMET, Piece.GAUNTLET_LEFT, Piece.CHEST, Piece.GREAVE_LEFT);
    private static final List<Piece> OFF_RIGHT = List.of(Piece.GAUNTLET_RIGHT, Piece.BACK, Piece.GREAVE_RIGHT);

    private static Gripper undressing(float frame, boolean leftArm, Function<Limb, Matrix4f> limbs) {
        Gripper from = resting(leftArm);
        float left = 1F;
        for (Piece piece : leftArm ? OFF_LEFT : OFF_RIGHT) {
            Matrix4f limb = limbs.apply(piece.limb);
            float leaves = leaves(piece);
            if (frame < leaves) return travel(from, holding(piece, grip(piece, limb), turn(limb)), Ease.between(frame, left, leaves - 1F), leftArm);
            float t = (frame - leaves) / HOME;
            if (t < 1F) return holding(piece, away(piece, t, limb, false), returned(piece, t, limb));
            from = holding(piece, piece.hook(), hung(piece));
            left = leaves + HOME;
        }
        return travel(from, resting(leftArm), Ease.between(frame, left, 60F), leftArm);
    }

    private static Gripper refusing(float frame, boolean leftArm, Function<Limb, Matrix4f> limbs) {
        Gripper rest = resting(leftArm);
        // Recoil: up and away.
        float recoil = Ease.out(Ease.between(frame, 24F, 27F)) * (1F - Ease.smooth(Ease.between(frame, 27F, 30F)));
        Vector3f shy = new Vector3f(leftArm ? 8F : -8F, -12F, 0F).mul(recoil);
        if (!leftArm) return new Gripper(rest.position.add(shy), rest.rotation, 2F, 0.25F + 0.75F * recoil, false, 0F);
        if (frame < 6F) return travel(rest, holding(Piece.BOOT_LEFT, Piece.BOOT_LEFT.hook(), hung(Piece.BOOT_LEFT)), Ease.between(frame, 0F, 5.5F), true);
        Matrix4f limb = limbs.apply(Limb.LEFT_LEG);
        if (frame < 24F) return holding(Piece.BOOT_LEFT, refusedBoot(frame, limb), refusedTurn(frame, limb));
        Gripper back = holding(Piece.BOOT_LEFT, refusedBoot(23.99F, limb), refusedTurn(23.99F, limb)).blend(rest, Ease.smooth(Ease.between(frame, 24F, 30F)));
        // The jaws are still wide open from the shock when it is all over; idling closes them.
        return new Gripper(back.position.add(shy), back.rotation, back.grasp, Math.min(1F, (frame - 24F) / 2F), false, 0F);
    }

    /** An empty gripper on its way: swings out towards its column so it never passes through the player. */
    static Gripper travel(Gripper from, Gripper to, float t, boolean leftArm) {
        Gripper at = from.blend(to, Ease.smooth(t));
        float wave = (float) Math.sin(t * Math.PI), far = Math.min(1F, from.position.distance(to.position) / 20F);
        at.position.x += (leftArm ? 6F : -6F) * wave * far;
        at.position.z -= 3F * wave * far;
        float open = Math.max(from.open * (1F - t) + to.open * t, wave);
        return new Gripper(at.position, at.rotation, at.grasp, open, false, at.tool);
    }

    /** The gripper that holds this piece, wherever the piece is and however it is turned. */
    static Gripper holding(SuitPiece piece, Vector3f at, Quaternionf turned) {
        SuitPiece.Hold hold = piece.hold();
        return new Gripper(at, new Quaternionf(turned).mul(frame(hold.forward(), hold.across())), hold.grasp(), 0F, true, 0F);
    }

    /** Pointing this way, jaws as level as possible. */
    public static Quaternionf pointing(Vector3f forward) {
        Vector3f across = new Vector3f(forward).cross(0F, 1F, 0F);
        if (across.lengthSquared() < 1E-4F) across.set(1F, 0F, 0F);
        return frame(new Vector3f(forward).normalize(), across.normalize());
    }

    private static Quaternionf frame(Vector3f forward, Vector3f across) {
        return new Quaternionf().setFromNormalized(new Matrix3f(across, forward, new Vector3f(across).cross(forward)));
    }

    /** Where metal meets metal at this tick, and from which side: {place, direction outwards}. Pixels, for sparks and sounds. Null if nowhere special. */
    public static Vector3f @Nullable [] contact(SceneType scene, int tick) {
        if (scene == SceneType.RIVET_DRESS && tick >= 88 && tick < 88 + RivetShape.RIVETS.length) return new Vector3f[] {rivetAt(tick - 88), new Vector3f(0F, 0F, -1F)};
        if (scene == SceneType.REFUSE_SUIT) {
            return tick == 24 ? new Vector3f[] {refusedBoot(23.9F, RivetPose.limb(Limb.LEFT_LEG)), new Vector3f(1F, -0.3F, 0F)} : null;
        }
        for (Piece piece : Piece.ALL) {
            if (scene == SceneType.RIVET_DRESS ? piece.contact == tick : scene == SceneType.RIVET_UNDRESS && leaves(piece) == tick) {
                Matrix4f limb = RivetPose.limb(piece.limb);
                Vector3f way = limb.transformDirection(approach(piece));
                return new Vector3f[] {piece == Piece.VISOR ? new Vector3f(0F, -4F, -5F) : grip(piece, limb), way};
            }
        }
        return null;
    }

    // ---- the way of one plate ----

    /** When its arm lifts it off the hook. An arm with little time between two contacts takes the next piece later and moves it faster. */
    public static float pick(Piece piece) {
        return switch (piece) {
            case BELT -> 30F;
            case SHOULDER_LEFT, SHOULDER_RIGHT, GAUNTLET_LEFT, GAUNTLET_RIGHT -> piece.contact - 6.5F;
            case BOOT_LEFT -> 13F;
            case BOOT_RIGHT -> 19F;
            case GREAVE_LEFT, GREAVE_RIGHT -> piece.contact - 7F;
            case CHEST, BACK -> 45F;
            case HELMET, VISOR -> 91F;
        };
    }

    /** On its hook a piece is turned so that the side it is held by looks to the front: that is where the gripper has room. */
    static Quaternionf hung(SuitPiece piece) {
        return new Quaternionf().rotateY((float) Math.toRadians(piece.hungDegrees()));
    }

    private static Quaternionf turn(Matrix4f limb) {
        return limb.getNormalizedRotation(new Quaternionf());
    }

    /** From the hook to the limb, with a little roll on the way, straight again in time for the landing. */
    private static Quaternionf carried(Piece piece, float frame, Matrix4f limb) {
        float t = Ease.between(frame, pick(piece), piece.contact - 4);
        float roll = piece == Piece.BELT ? 0F : (float) Math.sin(t * Math.PI) * 0.3F * (piece.leftArm ? 1F : -1F);
        return hung(piece).slerp(turn(limb), Ease.smooth(t)).rotateZ(roll);
    }

    private static Quaternionf returned(Piece piece, float t, Matrix4f limb) {
        return turn(limb).slerp(hung(piece), Ease.smooth(Ease.between(t, 0.25F, 1F)));
    }

    /** The gripper's position while it carries this piece. */
    private static Vector3f path(Piece piece, float frame, Matrix4f limb, boolean near) {
        float pick = pick(piece);
        Vector3f target = grip(piece, limb);
        if (piece == Piece.BELT) return piece.hook().lerp(target, Ease.smooth(Ease.between(frame, pick, piece.contact)));
        float strike = piece.contact - Math.min(4F, (piece.contact - pick) * 0.4F);
        Vector3f wide = standoff(piece, limb, STANDOFF);
        Vector3f start = near ? standoff(piece, limb, 34F) : piece.hook();
        if (frame < strike) {
            float t = Ease.between(frame, pick, strike - (piece.contact == 58 ? 4F : 0F));
            Vector3f at = start.lerp(wide, Ease.smooth(t));
            // A last little step back before the blow.
            float wind = Ease.smooth(Ease.between(frame, strike - 3F, strike));
            return at.add(limb.transformDirection(approach(piece)).mul(2.5F * wind));
        }
        wide.add(limb.transformDirection(approach(piece)).mul(2.5F));
        return wide.lerp(target, Ease.in(Ease.between(frame, strike, piece.contact)));
    }

    /** From which side it comes, in the limb's own space. */
    private static Vector3f approach(Piece piece) {
        float side = piece.leftArm ? 1F : -1F;
        return switch (piece) {
            case CHEST -> new Vector3f(0F, 0F, -1F);
            case BACK -> new Vector3f(0F, 0F, 1F);
            case HELMET, VISOR -> new Vector3f(0F, -1F, 0F);
            case BELT -> new Vector3f(0F, 1F, 0F);
            case GAUNTLET_LEFT, GAUNTLET_RIGHT -> new Vector3f(side * 0.35F, 0.94F, 0F);
            case SHOULDER_LEFT, SHOULDER_RIGHT -> new Vector3f(side * 0.8F, -0.6F, 0F);
            default -> new Vector3f(side, 0F, 0F);
        };
    }

    private static Vector3f grip(Piece piece, Matrix4f limb) {
        return limb.transformPosition(new Vector3f(piece.cx, piece.cy, piece.cz));
    }

    private static Vector3f standoff(Piece piece, Matrix4f limb, float distance) {
        return grip(piece, limb).add(limb.transformDirection(approach(piece)).mul(distance));
    }

    /** The piece with its grip point at this place. */
    static Matrix4f at(SuitPiece piece, Vector3f grip, Quaternionf rotation) {
        return new Matrix4f().translation(grip).rotate(rotation).translate(piece.holder().grip().negate());
    }

    /** 0 shut .. 1 flipped up. */
    private static void hinge(Matrix4f matrix, float open) {
        matrix.translate(0F, -6F, -2F).rotateX(-1.75F * open).translate(0F, 6F, 2F);
    }

    private RivetMotion() {}
}
