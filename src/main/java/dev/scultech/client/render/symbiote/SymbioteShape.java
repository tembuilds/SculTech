package dev.scultech.client.render.symbiote;

import dev.scultech.client.render.rivet.RivetShape.Limb;
import java.util.ArrayList;
import java.util.List;

/**
 * The symbiote as plain boxes. No Minecraft classes in here: the painter (tools/SymbiotePainter.java) reads the same table, so model, texture and
 * the moment at which every pixel appears can never disagree.
 *
 * <p>Lengths are model pixels (16 = 1 block of an unscaled player), +y is DOWN, -z is the front, +x is the player's left. A piece hangs on a limb
 * at a pivot of its own; its boxes are built around that pivot, and it grows out of it.
 */
public final class SymbioteShape {
    /** Width and height of the texture. */
    public static final int TEXTURE_SIZE = 256, TEXTURE_HEIGHT = 384;

    /** Whose piece it is. */
    public enum Owner { ANY, REAVER, STALKER, CULTURE, HOWLER, BROOD, GRAPPLER }

    /** Arms come in two widths. */
    public enum Arms { ANY, WIDE, SLIM }

    public enum Kind {
        /** The second skin: creeps over the body pixel by pixel. */
        COVER,
        /** Veins on bare skin, shown as far from the breastbone as wanted. */
        VEIN,
        /** The few veins that betray a hidden symbiote. */
        HOST,
        /** Muscle and shell: wells up at its tick and stays. */
        GROWTH,
        /** Along the spine: pops up, ripples, bristles. */
        RIDGE,
        /** Snaps out and flexes. */
        CLAW,
        /** Thin things that sway. */
        FEELER,
        EYE,
        /** Mass that wells up and sinks back in. */
        LUMP,
        /** Hangs off the fingers before it snaps back into claws. */
        DRIP,
        /** Laced across the face. */
        LACE,
        /** Dark puddle at the feet. */
        SPLASH
    }

    public enum Material { FLESH, SHELL, BONE, GLOW, GOO, VEINS, NECK_VEINS, HAND_VEINS }

    /** One box around the piece's pivot. u, v: corner of its unfolded faces, laid out as ModelPart does: width 2(d+w), height d+h. */
    public record Box(Material material, float x, float y, float z, int w, int h, int d, float grow, int u, int v) {}

    /**
     * @param x,y,z    pivot relative to the limb's pivot
     * @param rx,ry,rz rest rotation (applied z, y, x like ModelPart)
     * @param on       tick of symbiote_manifest at which it is fully out
     * @param off      tick of symbiote_retract at which it is gone
     * @param slow     ticks it takes to grow out, 0: it bursts out
     */
    public record Piece(String id, Kind kind, Owner owner, Arms arms, Limb limb, float x, float y, float z, float rx, float ry, float rz,
                        float on, float off, float slow, List<Box> boxes) {}


    public static final List<Piece> PIECES;

    static {
        Builder b = new Builder();
        body(b);
        reaver(b);
        stalker(b);
        culture(b);
        // After the others: every piece is painted from its number, so those before keep their looks.
        howler(b);
        brood(b);
        grappler(b);
        PIECES = b.finish();
    }

    // ---- everybody ----

    private static void body(Builder b) {
        // Outside vanilla's jacket (0.25) and hat (0.5).
        for (Kind kind : new Kind[] {Kind.COVER, Kind.VEIN}) {
            float g = kind == Kind.COVER ? 0.36F : 0.3F;
            Material m = kind == Kind.COVER ? Material.FLESH : Material.VEINS;
            String n = kind == Kind.COVER ? "cover_" : "vein_";
            b.piece(n + "head", kind, Limb.HEAD, 0, 0, 0).time(44, 10).box(m, -4, -8, -4, 8, 8, 8, g + 0.24);
            b.piece(n + "body", kind, Limb.BODY, 0, 0, 0).time(22, 20).box(m, -4, 0, -2, 8, 12, 4, g);
            b.piece(n + "right_arm", kind, Limb.RIGHT_ARM, -1, 0, 0).arms(Arms.WIDE).time(28, 16).box(m, -2, -2, -2, 4, 12, 4, g);
            b.piece(n + "left_arm", kind, Limb.LEFT_ARM, 1, 0, 0).arms(Arms.WIDE).time(26, 16).box(m, -2, -2, -2, 4, 12, 4, g);
            b.piece(n + "right_arm_slim", kind, Limb.RIGHT_ARM, -0.5, 0, 0).arms(Arms.SLIM).time(28, 16).box(m, -1.5, -2, -2, 3, 12, 4, g);
            b.piece(n + "left_arm_slim", kind, Limb.LEFT_ARM, 0.5, 0, 0).arms(Arms.SLIM).time(26, 16).box(m, -1.5, -2, -2, 3, 12, 4, g);
            b.piece(n + "right_leg", kind, Limb.RIGHT_LEG, 0, 0, 0).time(34, 16).box(m, -2, 0, -2, 4, 12, 4, g);
            b.piece(n + "left_leg", kind, Limb.LEFT_LEG, 0, 0, 0).time(32, 16).box(m, -2, 0, -2, 4, 12, 4, g);
        }
        b.piece("host_neck", Kind.HOST, Limb.BODY, 0, 0, 0).box(Material.NECK_VEINS, -4, 0, -2, 8, 4, 4, 0.3);
        b.piece("host_jaw", Kind.HOST, Limb.HEAD, 0, 0, 0).box(Material.NECK_VEINS, -4, -3, -4, 8, 3, 8, 0.06);
        b.piece("host_right", Kind.HOST, Limb.RIGHT_ARM, -1, 5, 0).arms(Arms.WIDE).box(Material.HAND_VEINS, -2, 0, -2, 4, 5, 4, 0.3);
        b.piece("host_left", Kind.HOST, Limb.LEFT_ARM, 1, 5, 0).arms(Arms.WIDE).box(Material.HAND_VEINS, -2, 0, -2, 4, 5, 4, 0.3);
        b.piece("host_right_slim", Kind.HOST, Limb.RIGHT_ARM, -0.5, 5, 0).arms(Arms.SLIM).box(Material.HAND_VEINS, -1.5, 0, -2, 3, 5, 4, 0.3);
        b.piece("host_left_slim", Kind.HOST, Limb.LEFT_ARM, 0.5, 5, 0).arms(Arms.SLIM).box(Material.HAND_VEINS, -1.5, 0, -2, 3, 5, 4, 0.3);

        // Surges over the chest, one after the other.
        b.piece("lump_a", Kind.LUMP, Limb.BODY, -1.5, 3, -1.8).time(8, 0).box(Material.GOO, -2, -2, -2, 4, 4, 3, 0);
        b.piece("lump_b", Kind.LUMP, Limb.BODY, 2.2, 4.5, -1.8).time(10, 0).box(Material.GOO, -1.5, -2, -2, 3, 5, 3, 0);
        b.piece("lump_c", Kind.LUMP, Limb.BODY, -1, 7.5, -1.8).time(12.5, 0).box(Material.GOO, -3, -1, -1.5, 5, 3, 2, 0);
        b.piece("lump_d", Kind.LUMP, Limb.BODY, 3.6, 1, 0).time(13.5, 0).box(Material.GOO, -1, -2, -2, 3, 3, 4, 0);
        b.piece("lump_e", Kind.LUMP, Limb.RIGHT_LEG, 0, 4, -1.5).time(29, 0).box(Material.GOO, -2, -1, -1, 4, 3, 2, 0);
        b.piece("lump_f", Kind.LUMP, Limb.LEFT_LEG, 0, 4, -1.5).time(27, 0).box(Material.GOO, -2, -1, -1, 4, 3, 2, 0);

        b.piece("drip_right_a", Kind.DRIP, Limb.RIGHT_ARM, -1.8, 9.5, -0.9).time(28, 0).box(Material.GOO, -0.5, 0, -0.5, 1, 6, 1, 0.15);
        b.piece("drip_right_b", Kind.DRIP, Limb.RIGHT_ARM, -0.2, 9.5, 0.6).time(28, 0).box(Material.GOO, -0.5, 0, -0.5, 1, 4, 1, 0.3);
        b.piece("drip_left_a", Kind.DRIP, Limb.LEFT_ARM, 1.6, 9.5, 0.8).time(26, 0).box(Material.GOO, -0.5, 0, -0.5, 1, 6, 1, 0.15);
        b.piece("drip_left_b", Kind.DRIP, Limb.LEFT_ARM, 0.4, 9.5, -0.8).time(26, 0).box(Material.GOO, -0.5, 0, -0.5, 1, 4, 1, 0.3);

        // The strands follow the bands in the painter's timing of the face: eyes first, then the mouth, then the brow.
        b.piece("lace_a", Kind.LACE, Limb.HEAD, 4.6, -4.2, -4.7).turn(0, 0, 0.14).time(35, 0).box(Material.GOO, -9, -1, -0.5, 9, 1, 1, 0.1)
                .box(Material.GOO, -7, -2, -0.4, 5, 3, 1, -0.1);
        b.piece("lace_b", Kind.LACE, Limb.HEAD, -4.6, -2, -4.7).turn(0, 0, 0.12).time(38, 0).box(Material.GOO, 0, -1, -0.5, 9, 1, 1, 0.1)
                .box(Material.GOO, 3, -1, -0.4, 5, 2, 1, -0.05);
        b.piece("lace_c", Kind.LACE, Limb.HEAD, 4.6, -7, -4.7).turn(0, 0, -0.1).time(41, 0).box(Material.GOO, -9, -1, -0.5, 9, 1, 1, 0.12)
                .box(Material.GOO, -6, -1, -0.4, 4, 3, 1, -0.1);

        // Around the feet, model space of the standing body.
        double[][] splash = {{-7, 0, 0.3}, {-4, -6, 1.1}, {3, -7, 1.9}, {7, -1, 3.0}, {4, 6, 4.0}, {-3, 6, 5.1}};
        for (int i = 0; i < splash.length; i++) {
            b.piece("splash_" + i, Kind.SPLASH, Limb.BODY, 0, 23.9, 0).turn(0, splash[i][2], 0).time(31 + i % 3, 0)
                    .box(Material.GOO, -6 - i % 2 * 2, -0.6 - i * 0.07, -1.5, 7 + i % 2 * 2, 1, 3, -0.2);
        }
    }

    /** Three on the left, one on the right, none alike. */
    private static void eyes(Builder b, double z, double[][] at) {
        for (int i = 0; i < 4; i++) {
            double[] e = at[i];
            b.piece("eye_" + i, Kind.EYE, Limb.HEAD, e[0], e[1], z).turn(0, 0, e[4]).time(44, 4)
                    .box(Material.SHELL, -e[2] / 2, -e[3] / 2, -0.3, (int) e[2], (int) e[3], 1, 0.35)
                    .box(Material.GLOW, -e[2] / 2, -e[3] / 2, -0.7, (int) e[2], (int) e[3], 1, 0.02);
        }
    }

    // ---- strains ----

    private static void reaver(Builder b) {
        b.owner(Owner.REAVER);
        // Trunk: a mountain behind the neck, plates over the chest, a glow between the ribs.
        b.piece("hunch", Kind.GROWTH, Limb.BODY, 0.5, 2, 1.5).turn(-0.35, 0, 0.06).time(16, 19)
                .box(Material.FLESH, -5, -4, -1, 9, 7, 5, 0.4).box(Material.FLESH, -4, -5, 0, 6, 4, 4, 0.1);
        b.piece("lats", Kind.GROWTH, Limb.BODY, 0, 3, 0).time(17, 18).box(Material.FLESH, -5, -2, -2, 10, 6, 4, 0.25);
        b.piece("heart", Kind.GROWTH, Limb.BODY, 0.4, 3.6, -2.5).turn(0, 0, 0.12).time(11, 16).box(Material.GLOW, -1, -1.6, -0.5, 2, 2, 1, 0.1).box(Material.GLOW, -0.4, 0.8, -0.4, 1, 2, 1, 0);
        for (int i = 0; i < 3; i++) {
            b.piece("rib_right_" + i, Kind.GROWTH, Limb.BODY, -4.4, 1.2 + i * 2.1, -2.2).turn(0, -0.12, 0.2 - i * 0.04).time(12 + i, 16)
                    .box(Material.SHELL, 0, -0.5, -0.9, 4, 1, 1, 0.22);
            b.piece("rib_left_" + i, Kind.GROWTH, Limb.BODY, 4.6, 0.9 + i * 2.1, -2.2).turn(0, 0.12, -0.2 + i * 0.04).time(12.5 + i, 16)
                    .box(Material.SHELL, i == 1 ? -4 : -3, -0.5, -0.9, i == 1 ? 4 : 3, 1, 1, 0.22);
        }
        b.piece("belly", Kind.GROWTH, Limb.BODY, 0, 9, -2).turn(0.1, 0, 0).time(17, 16).box(Material.FLESH, -3, -1, -0.7, 6, 4, 1, 0.1);

        double[] size = {3, 5, 6, 6, 5, 4, 3, 2};
        for (int i = 0; i < 8; i++) {
            double z = i < 5 ? new double[] {4.2, 6, 6.6, 5.6, 4.2}[i] : 2.4;
            b.piece("ridge_" + i, Kind.RIDGE, Limb.BODY, 0.5 + (i % 2 == 0 ? 0.3 : -0.3), -2.4 + i * 1.75, z).turn(-0.75 - i * 0.09, 0, (i % 2 == 0 ? 0.12 : -0.16))
                    .time(15 + i, 20 - i * 0.5).box(Material.SHELL, -1, -2, -1, 2, 3, 2, 0.2).box(Material.BONE, -0.5, -size[i], -0.5, 1, (int) size[i], 1, 0.05);
        }

        // Head: low brow, a closed wedge of a muzzle, blades swept back.
        b.piece("brow_left", Kind.GROWTH, Limb.HEAD, 2.6, -5.9, -3.9).turn(0.3, 0.16, 0.2).time(43, 7).box(Material.SHELL, -2, -2, -1.6, 5, 2, 4, 0.12);
        b.piece("brow_right", Kind.GROWTH, Limb.HEAD, -2.5, -5.2, -3.8).turn(0.2, -0.2, -0.24).time(42.5, 7).box(Material.SHELL, -3, -2, -1.4, 5, 2, 3, 0.05);
        b.piece("scalp", Kind.GROWTH, Limb.HEAD, 0.3, -7.6, 0).turn(-0.12, 0, 0.05).time(43.5, 7).box(Material.FLESH, -3, -1.4, -3, 6, 2, 7, 0.3);
        b.piece("muzzle", Kind.GROWTH, Limb.HEAD, 0, -1, -4).turn(0.12, 0, 0).time(42, 6).box(Material.SHELL, -2, -2, -2.3, 4, 3, 3, 0.1)
                .box(Material.FLESH, -3, -1, -1.4, 6, 2, 3, 0.2);
        b.piece("cheek_left", Kind.GROWTH, Limb.HEAD, 4.4, -3, -1).turn(0, 0.25, -0.1).time(41, 8).box(Material.SHELL, -0.5, -2, -3, 1, 4, 5, 0.1);
        b.piece("cheek_right", Kind.GROWTH, Limb.HEAD, -4.4, -2.6, -1).turn(0, -0.25, 0.14).time(41, 8).box(Material.SHELL, -0.5, -2, -3, 1, 4, 5, 0.1);
        b.piece("crest_a", Kind.FEELER, Limb.HEAD, 2.6, -7.6, -1).turn(-1.0, 0.18, 0.1).time(49, 5).box(Material.SHELL, -1, -3, -1, 2, 4, 2, 0.1)
                .box(Material.BONE, -0.5, -9, -0.5, 1, 7, 1, 0.1);
        b.piece("crest_b", Kind.FEELER, Limb.HEAD, -2.4, -7.8, -0.5).turn(-1.1, -0.2, -0.16).time(48.5, 5).box(Material.SHELL, -1, -2, -1, 2, 3, 2, 0.1)
                .box(Material.BONE, -0.5, -6, -0.5, 1, 5, 1, 0.1);
        b.piece("crest_c", Kind.FEELER, Limb.HEAD, 0.4, -7.9, 1.4).turn(-0.9, 0, 0).time(49.5, 5).box(Material.BONE, -0.5, -5, -0.5, 1, 5, 1, 0);
        eyes(b, -4.9, new double[][] {{2.1, -4, 2, 2, 0.18}, {3.9, -5, 1, 1, 0}, {3.5, -2.8, 1, 1, 0.3}, {-2.1, -4.1, 2, 1, -0.2}});

        // Left: a jagged shoulder, a lean arm.
        b.piece("shoulder_left", Kind.GROWTH, Limb.LEFT_ARM, 1, -1, 0).turn(0, 0, 0.12).time(23, 13).box(Material.SHELL, -2, -2, -3, 5, 4, 6, 0.3)
                .box(Material.FLESH, -2, 1, -2, 4, 4, 4, 0.75);
        double[][] shards = {{1.5, -2.4, -1.6, 0.35, 0.35, 7}, {2.8, -2, 0.4, -0.1, 0.75, 9}, {3.2, -0.6, 2, -0.55, 1.05, 6}, {0.4, -2.6, 1.6, -0.5, 0.1, 5},
                {3.4, 0.4, -1.8, 0.4, 1.35, 4}};
        for (int i = 0; i < shards.length; i++) {
            double[] s = shards[i];
            b.piece("shard_" + i, Kind.RIDGE, Limb.LEFT_ARM, s[0], s[1], s[2]).turn(s[3], 0, s[4]).time(22 + i, 12 + i * 0.4)
                    .box(Material.SHELL, -1, -3, -1, 2, 4, 2, 0.05).box(Material.BONE, -0.5, -s[5], -0.5, 1, (int) s[5], 1, 0.12);
        }
        b.piece("cuff_left", Kind.GROWTH, Limb.LEFT_ARM, 1, 5, 0).time(25, 11).box(Material.SHELL, 1, -1, -2, 2, 5, 4, 0.1);
        for (int i = 0; i < 4; i++) {
            b.piece("claw_left_" + i, Kind.CLAW, Limb.LEFT_ARM, i == 3 ? -0.6 : 2.4 - i * 0.2, 9.8, i == 3 ? -1.2 : -1.6 + i * 1.6).turn(i == 3 ? -0.3 : -0.12 + i * 0.12, 0, i == 3 ? 0.35 : -0.08)
                    .time(26, 9).box(Material.SHELL, -0.5, -0.8, -0.5, 1, 2, 1, 0.15).box(Material.BONE, -0.5, 1, -0.5, 1, 3 + i % 2, 1, -0.05);
        }

        // Right: one forearm as thick as the chest.
        b.piece("shoulder_right", Kind.GROWTH, Limb.RIGHT_ARM, -1, 0, 0).time(24, 14).box(Material.FLESH, -3, -3, -3, 5, 6, 6, 0.1);
        b.piece("forearm", Kind.GROWTH, Limb.RIGHT_ARM, -1.6, 6, 0).time(28, 11).box(Material.FLESH, -4, -3, -3, 7, 8, 7, 0.5)
                .box(Material.FLESH, -4, 1, -4, 7, 6, 9, 0.35);
        b.piece("plate_a", Kind.GROWTH, Limb.RIGHT_ARM, -5, 4.5, 0).turn(0, 0, 0.16).time(29, 10.5).box(Material.SHELL, -1, -3, -3, 2, 6, 6, 0.1);
        b.piece("plate_b", Kind.GROWTH, Limb.RIGHT_ARM, -5.3, 9.5, 0).turn(0, 0, 0.02).time(29.6, 10).box(Material.SHELL, -1, -2, -3, 2, 4, 6, 0);
        b.piece("spur_a", Kind.RIDGE, Limb.RIGHT_ARM, -5.2, 2.6, 0.5).turn(-0.3, 0, -0.55).time(30, 10).box(Material.BONE, -0.5, -5, -1, 1, 5, 2, 0.05);
        b.piece("spur_b", Kind.RIDGE, Limb.RIGHT_ARM, -5.8, 6.6, 1.5).turn(-0.6, 0, -0.8).time(30.5, 10).box(Material.BONE, -0.5, -4, -0.5, 1, 4, 1, 0.1);
        double[][] claws = {{-3.8, -2.6, 0.12}, {-4.2, 0, 0.06}, {-3.8, 2.6, 0.0}, {0.9, -1.8, -0.45}};
        for (int i = 0; i < 4; i++) {
            b.piece("claw_right_" + i, Kind.CLAW, Limb.RIGHT_ARM, claws[i][0], 11.6, claws[i][1]).turn(-0.18 + i * 0.14, 0, claws[i][2]).time(28, 9)
                    .box(Material.SHELL, -1, -1, -1, 2, 3, 2, 0.05).box(Material.BONE, -0.5, 1, -1, 1, i == 3 ? 3 : 5, 2, -0.1);
        }

        // Legs: heavy thighs, spurs, three toes.
        for (int side = -1; side <= 1; side += 2) {
            Limb limb = side > 0 ? Limb.LEFT_LEG : Limb.RIGHT_LEG;
            String n = side > 0 ? "_left" : "_right";
            double t = side > 0 ? 0 : 2;
            b.piece("thigh" + n, Kind.GROWTH, limb, side * 0.3, 2, 0).time(27 + t, 14).box(Material.FLESH, -2, -2, -2, 4, 6, 4, 0.75);
            b.piece("knee" + n, Kind.GROWTH, limb, 0, 5.6, -2.2).turn(0.2, 0, 0).time(29 + t, 12).box(Material.SHELL, -2, -2, -1, 4, 3, 1, 0.15);
            b.piece("heel" + n, Kind.RIDGE, limb, 0, 7.5, 2).turn(-0.9, 0, 0).time(31 + t, 11).box(Material.BONE, -0.5, -4, -0.5, 1, 4, 1, 0.1);
            for (int i = 0; i < 3; i++) {
                b.piece("toe" + n + i, Kind.CLAW, limb, (i - 1) * 1.7, 11.2, -2.2).turn(-1.35, (i - 1) * -0.2, 0).time(32 + t, 9)
                        .box(Material.SHELL, -0.5, -1, -0.5, 1, 2, 1, 0.3).box(Material.BONE, -0.5, 1, -0.5, 1, 2, 1, 0);
            }
        }
    }

    private static void stalker(Builder b) {
        b.owner(Owner.STALKER);
        // A long flat skull; the head underneath shrinks into it.
        b.piece("skull", Kind.GROWTH, Limb.HEAD, 0, -3, 0).turn(0.05, 0, 0).time(46, 7).box(Material.FLESH, -3, -2, -4, 6, 4, 6, 0.1).box(Material.FLESH, -2, -3, 1, 4, 5, 5, 0)
                .box(Material.SHELL, -2, -3, -5, 4, 1, 11, 0.3).box(Material.SHELL, -1, -4, -2, 2, 1, 9, 0.1);
        b.piece("snout", Kind.GROWTH, Limb.HEAD, 0, -2.2, -4.4).turn(0.2, 0, 0).time(47, 6).box(Material.SHELL, -1.5, -1, -3.4, 3, 2, 4, 0.15).box(Material.SHELL, -1, -0.6, -5.4, 2, 2, 3, 0);
        for (int side = -1; side <= 1; side += 2) {
            String n = side > 0 ? "_left" : "_right";
            b.piece("jaw" + n, Kind.GROWTH, Limb.HEAD, side * 2.6, -0.6, -2).turn(0.1, side * 0.16, 0).time(46.5, 6).box(Material.SHELL, -0.5, -1, -4, 1, 2, 6, 0.1);
            b.piece("feeler" + n, Kind.FEELER, Limb.HEAD, side * 2.2, -5, 3).turn(-1.25, side * -0.35, side * 0.2).time(49.5, 4)
                    .box(Material.SHELL, -0.5, -4, -0.5, 1, 5, 1, 0.25).box(Material.BONE, -0.5, side > 0 ? -11 : -8, -0.5, 1, side > 0 ? 8 : 5, 1, -0.1);
        }
        b.piece("fin", Kind.FEELER, Limb.HEAD, 0, -6.6, 0).turn(-0.75, 0, 0).time(49, 5).box(Material.BONE, -0.5, -4, -1, 1, 4, 2, 0);
        eyes(b, -5.5, new double[][] {{1.8, -4.2, 2, 1, 0.3}, {2.9, -2.9, 1, 1, 0}, {1.4, -2.7, 1, 1, 0.2}, {-1.9, -3.9, 2, 1, -0.32}});

        // Trunk: a deep ribcage over a waist that is hardly there.
        b.piece("cage", Kind.GROWTH, Limb.BODY, 0, 3, 0.3).turn(0.08, 0, 0).time(21, 18).box(Material.FLESH, -3.5, -3, -3, 7, 6, 5, 0.12);
        b.piece("heart", Kind.GROWTH, Limb.BODY, 0.3, 3.4, -2.7).turn(0, 0, -0.1).time(11, 16).box(Material.GLOW, -0.5, -1.5, -0.4, 1, 2, 1, 0.2).box(Material.GLOW, -0.8, 1.2, -0.4, 1, 1, 1, 0.05);
        for (int i = 0; i < 4; i++) {
            for (int side = -1; side <= 1; side += 2) {
                b.piece("rib_" + (side > 0 ? "left_" : "right_") + i, Kind.GROWTH, Limb.BODY, side * 4.2, 1 + i * 1.7, 0).turn(0.25, side * 0.1, 0)
                        .time(13 + i, 17).box(Material.SHELL, -0.5, -0.5, -3, 1, 1, 5, 0.12)
                        .box(Material.SHELL, side > 0 ? -2.6 + i * 0.3 : -0.4 - i * 0.3, -0.5, -3.3, 3, 1, 1, 0.05);
            }
        }
        b.piece("hips", Kind.GROWTH, Limb.BODY, 0, 11, 0).time(22, 16).box(Material.SHELL, -2.5, -1, -1.5, 5, 2, 3, 0.1);
        for (int i = 0; i < 8; i++) {
            b.piece("ridge_" + i, Kind.RIDGE, Limb.BODY, i % 2 == 0 ? 0.2 : -0.2, 0.2 + i * 1.5, i < 5 ? 2.8 : 2.2).turn(-1.0, 0, i % 2 == 0 ? 0.1 : -0.1)
                    .time(15 + i, 20 - i * 0.5).box(Material.BONE, -0.5, -4 + i / 3, -0.5, 1, 4 - i / 3, 1, 0.12);
        }
        for (int side = -1; side <= 1; side += 2) {
            boolean left = side > 0;
            Limb arm = left ? Limb.LEFT_ARM : Limb.RIGHT_ARM, leg = left ? Limb.LEFT_LEG : Limb.RIGHT_LEG;
            String n = left ? "_left" : "_right";
            double t = left ? 0 : 2;
            b.piece("blade" + n, Kind.RIDGE, Limb.BODY, side * 2.4, 1.5, 2).turn(-0.9, side * 0.4, side * 0.5).time(19 + t / 2, 18)
                    .box(Material.SHELL, -1, left ? -6 : -5, -0.5, 2, left ? 6 : 5, 1, 0.1);
            b.piece("shoulder" + n, Kind.GROWTH, arm, side * 0.8, -1.4, 0).turn(0, 0, side * 0.35).time(23 + t, 13).box(Material.SHELL, -1.5, -1, -1.5, 3, 3, 3, 0.1);
            b.piece("fin" + n, Kind.RIDGE, arm, side * 0.8, 5, 1.6).turn(-0.55, 0, 0).time(25 + t, 11).box(Material.BONE, -0.5, -6, -0.5, 1, 6, 1, 0.1)
                    .box(Material.SHELL, -0.5, -3, -0.5, 1, 4, 2, 0.1);
            b.piece("wrist" + n, Kind.GROWTH, arm, side * 0.8, 7.5, 0).time(25.5 + t, 10).box(Material.SHELL, -1, -2, -1, 2, 4, 2, 0.35);
            for (int i = 0; i < 4; i++) {
                boolean thumb = i == 3;
                b.piece("claw" + n + i, Kind.CLAW, arm, side * (thumb ? -0.5 : 1.1), 9.6, thumb ? -1.4 : -1.5 + i * 1.4)
                        .turn(thumb ? -0.35 : -0.16 + i * 0.12, 0, side * (thumb ? 0.3 : -0.1)).time(26 + t, 9)
                        .box(Material.SHELL, -0.5, -0.8, -0.5, 1, 3, 1, 0.08).box(Material.BONE, -0.5, 2, -0.5, 1, thumb ? 3 : 6 - i % 2, 1, -0.12);
            }
            b.piece("knee" + n, Kind.GROWTH, leg, 0, 5.4, -1.6).turn(0.3, 0, 0).time(29 + t, 12).box(Material.SHELL, -1, -3, -1, 2, 4, 1, 0.1);
            b.piece("heel" + n, Kind.RIDGE, leg, 0, 9, 1.4).turn(-0.7, 0, 0).time(31 + t, 11).box(Material.BONE, -0.5, -5, -0.5, 1, 5, 1, 0.05);
            for (int i = 0; i < 2; i++) {
                b.piece("toe" + n + i, Kind.CLAW, leg, i == 0 ? -0.9 : 0.9, 11.3, -1.5).turn(-1.4, i == 0 ? 0.16 : -0.16, 0).time(32 + t, 9)
                        .box(Material.SHELL, -0.5, -1, -0.5, 1, 3, 1, 0.2).box(Material.BONE, -0.5, 2, -0.5, 1, 3, 1, -0.05);
            }
        }
    }

    /** A body that is one big voice: a barrel of ribs that opens down the middle, and a crown of spines. "flap" pieces swing open on their y axis. */
    private static void howler(Builder b) {
        b.owner(Owner.HOWLER);
        b.piece("barrel", Kind.GROWTH, Limb.BODY, 0, 3.6, 0.2).turn(0.06, 0, 0).time(17, 18).box(Material.FLESH, -5, -3.6, -2.2, 10, 8, 5, 0.3).box(Material.FLESH, -4, -3, 2, 8, 6, 2, 0.2);
        b.piece("heart", Kind.GROWTH, Limb.BODY, 0, 3.6, -2.5).time(11, 16).box(Material.GLOW, -2, -2.8, -0.5, 4, 6, 1, 0.1).box(Material.GLOW, -1, -3.6, -0.6, 2, 8, 1, 0);
        for (int i = 0; i < 4; i++) {
            for (int side = -1; side <= 1; side += 2) {
                int w = i == 0 || i == 3 ? 4 : 5;
                b.piece("flap" + (side > 0 ? "_left_" : "_right_") + i, Kind.GROWTH, Limb.BODY, side * 5, 0.9 + i * 1.95, -2.5).turn(0.04, side * -0.06, side * (0.1 - i * 0.05)).time(12 + i, 16)
                        .box(Material.SHELL, side > 0 ? -w : 0, -0.8, -1.1, w, 2, 1, 0.12).box(Material.BONE, side > 0 ? -w - 0.4 : w - 0.6, -0.4, -1.4, 1, 1, 1, 0.1);
            }
        }
        b.piece("belly", Kind.GROWTH, Limb.BODY, 0, 9.4, -2).time(17, 16).box(Material.FLESH, -3, -1, -0.8, 6, 3, 1, 0.1);
        for (int i = 0; i < 6; i++) {
            int size = new int[] {4, 5, 4, 4, 3, 2}[i];
            b.piece("ridge_" + i, Kind.RIDGE, Limb.BODY, i % 2 == 0 ? 0.4 : -0.4, 0.2 + i * 1.7, i < 4 ? 4.4 : 2.6).turn(-1.1, 0, i % 2 == 0 ? 0.14 : -0.14).time(15 + i, 20 - i * 0.5)
                    .box(Material.SHELL, -1, -2, -0.5, 2, 3, 1, 0.1).box(Material.BONE, -0.5, -size, -0.5, 1, size, 1, 0.1);
        }

        // Throat and head: swollen vocal sacs, a jaw that hangs, and the crown.
        for (int side = -1; side <= 1; side += 2) {
            String n = side > 0 ? "_left" : "_right";
            b.piece("sac" + n, Kind.GROWTH, Limb.HEAD, side * 2.8, 0.2, -1.6).time(41, 8).box(Material.FLESH, -1.5, -1.5, -1.5, 3, 3, 3, 0.35);
            b.piece("cheek" + n, Kind.GROWTH, Limb.HEAD, side * 4.3, -3, -0.6).turn(0, side * 0.2, side * -0.1).time(41, 8).box(Material.SHELL, -0.5, -2, -3, 1, 5, 5, 0.1);
        }
        b.piece("scalp", Kind.GROWTH, Limb.HEAD, 0, -7.4, 0).turn(-0.1, 0, 0).time(43.5, 7).box(Material.SHELL, -3, -1.2, -4, 6, 2, 8, 0.2);
        b.piece("muzzle", Kind.GROWTH, Limb.HEAD, 0, -2.2, -4).time(42, 6).box(Material.SHELL, -2, -1, -2, 4, 2, 3, 0.1);
        b.piece("jaw", Kind.GROWTH, Limb.HEAD, 0, -0.2, -2.6).turn(0.2, 0, 0).time(42, 6).box(Material.SHELL, -2, 0, -3.2, 4, 1, 5, 0.15).box(Material.BONE, -1.9, -0.8, -3.2, 1, 1, 1, -0.1).box(Material.BONE, 0.9, -0.8, -3.2, 1, 1, 1, -0.1);
        // A fan from ear to ear, longest above. It grows from the sides to the top, where the skin gets to last, and goes the other way round.
        int[] crown = {5, 7, 9, 10, 8, 7, 4};
        for (int i = 0; i < 7; i++) {
            double a = (i - 3) * 0.46;
            b.piece("crown_" + i, Kind.FEELER, Limb.HEAD, Math.sin(a) * 4, -4.2 - Math.cos(a) * 3.6, 0.8).turn(-0.42, 0, a).time(49.5 - Math.abs(i - 3) * 1.2, 6.5 + Math.abs(i - 3) * 0.8).slow(11)
                    .box(Material.SHELL, -1, -3, -0.5, 2, 4, 1, 0.12).box(Material.BONE, -0.5, -crown[i], -0.5, 1, crown[i] - 2, 1, 0.08);
        }
        eyes(b, -4.9, new double[][] {{2.3, -4.6, 2, 1, 0.24}, {3.6, -5.8, 1, 1, 0}, {1.2, -5.9, 1, 1, 0.1}, {-2.2, -4.7, 2, 1, -0.24}});

        for (int side = -1; side <= 1; side += 2) {
            boolean left = side > 0;
            Limb arm = left ? Limb.LEFT_ARM : Limb.RIGHT_ARM, leg = left ? Limb.LEFT_LEG : Limb.RIGHT_LEG;
            String n = left ? "_left" : "_right";
            double t = left ? 0 : 2;
            b.piece("shoulder" + n, Kind.GROWTH, arm, side * 1, -1, 0).turn(0, 0, side * 0.2).time(23 + t, 13).box(Material.SHELL, -2.5, -1.6, -2.5, 5, 3, 5, 0.2);
            for (int i = 0; i < 3; i++) {
                b.piece("spine" + n + i, Kind.RIDGE, arm, side * (1.6 + i * 0.7), -2 + i * 0.6, -1.2 + i * 1.3).turn(-0.15 - i * 0.2, 0, side * (0.4 + i * 0.3)).time(23 + t + i, 12)
                        .box(Material.BONE, -0.5, -4 - i % 2, -0.5, 1, 4 + i % 2, 1, 0.05);
            }
            // Rings around the forearm, like the ribs.
            for (int i = 0; i < 3; i++) b.piece("ring" + n + i, Kind.GROWTH, arm, side * 1, 3.6 + i * 2.1, 0).time(25 + t + i * 0.5, 11).box(Material.SHELL, -2.5, -0.5, -2.5, 5, 1, 5, 0.15 - i * 0.05);
            for (int i = 0; i < 4; i++) {
                boolean thumb = i == 3;
                b.piece("claw" + n + i, Kind.CLAW, arm, side * (thumb ? -0.6 : 1.6), 9.8, thumb ? -1.3 : -1.6 + i * 1.6).turn(thumb ? -0.3 : -0.12 + i * 0.12, 0, side * (thumb ? 0.35 : -0.08)).time(26 + t, 9)
                        .box(Material.SHELL, -0.5, -0.8, -0.5, 1, 2, 1, 0.2).box(Material.BONE, -0.5, 1, -0.5, 1, 3, 1, 0);
            }
            b.piece("thigh" + n, Kind.GROWTH, leg, side * 0.2, 2, 0).time(27 + t, 14).box(Material.FLESH, -2, -2, -2, 4, 6, 4, 0.55);
            b.piece("knee" + n, Kind.GROWTH, leg, 0, 5.4, -2).turn(0.24, 0, 0).time(29 + t, 12).box(Material.SHELL, -1.5, -2, -1, 3, 4, 1, 0.1);
            for (int i = 0; i < 3; i++) {
                b.piece("toe" + n + i, Kind.CLAW, leg, (i - 1) * 1.6, 11.3, -2).turn(-1.35, (i - 1) * -0.24, 0).time(32 + t, 9)
                        .box(Material.SHELL, -0.5, -1, -0.5, 1, 2, 1, 0.25).box(Material.BONE, -0.5, 1, -0.5, 1, 2, 1, -0.05);
            }
        }
    }

    /** Something that carries its young: a swollen back full of sacs, whose lids ("lid_up", "lid_down") part when it calls. */
    private static void brood(Builder b) {
        b.owner(Owner.BROOD);
        b.piece("swell", Kind.GROWTH, Limb.BODY, 0, 3.6, 2).turn(-0.16, 0, 0).time(16, 19).box(Material.FLESH, -5, -5, -1.4, 10, 9, 5, 0.4).box(Material.FLESH, -4, 3, -1.2, 8, 4, 4, 0.3);
        b.piece("breast", Kind.GROWTH, Limb.BODY, 0, 3, -1.6).time(17, 18).box(Material.FLESH, -4.5, -2.4, -1, 9, 6, 2, 0.2);
        b.piece("heart", Kind.GROWTH, Limb.BODY, -0.6, 4, -3).turn(0, 0, 0.2).time(11, 16).box(Material.GLOW, -0.6, -1.4, -0.4, 1, 3, 1, 0.05).box(Material.GLOW, 0.9, -0.4, -0.4, 1, 2, 1, 0);
        // x, y, z, size, tilt
        double[][] sacs = {{-2.6, 0.2, 5.6, 5, -0.12}, {2.7, 1.4, 5.4, 4, 0.16}, {-0.6, 6.2, 5, 4, 0.05}, {3.4, 6.4, 4, 3, 0.2}};
        for (int i = 0; i < sacs.length; i++) {
            double[] s = sacs[i];
            int w = (int) s[3];
            double h = w / 2.0;
            b.piece("glow_" + i, Kind.GROWTH, Limb.BODY, s[0], s[1], s[2]).turn(0, 0, s[4]).time(18 + i, 17).box(Material.GLOW, -h + 1, -h + 1, -0.4, w - 2, w - 2, 1, 0.3);
            b.piece("pod_" + i, Kind.GROWTH, Limb.BODY, s[0], s[1], s[2]).turn(0, 0, s[4]).time(17 + i, 18).box(Material.FLESH, -h, -h, -2.4, w, w, 2, 0.35);
            for (int k = -1; k <= 1; k += 2) {
                int half = k < 0 ? (w + 1) / 2 : w / 2;
                b.piece((k < 0 ? "lid_up_" : "lid_down_") + i, Kind.GROWTH, Limb.BODY, s[0] + (k < 0 ? h : h) * Math.sin(-s[4]) * k, s[1] + k * h, s[2] + 0.2).turn(0, 0, s[4]).time(19 + i, 17)
                        .box(Material.SHELL, -h, k < 0 ? 0 : -half, 0, w, half, 1, 0.12).box(Material.BONE, -h + 0.6, k < 0 ? half - 1 : -half, 0.4, 1, 1, 1, -0.05).box(Material.BONE, h - 1.6, k < 0 ? half - 1 : -half, 0.4, 1, 1, 1, -0.05);
            }
        }
        for (int i = 0; i < 3; i++) {
            double[] at = new double[][] {{-3.4, 9.6, -2.4}, {-1.9, 10.8, -2.6}, {-4.6, 11, -0.8}}[i];
            b.piece("egg_" + i, Kind.GROWTH, Limb.BODY, at[0], at[1], at[2]).time(20 + i, 15).box(Material.FLESH, -1, -1, -1, 2, 2, 2, 0.15 - i * 0.05);
        }

        // Head: a low dome without a face to speak of, and mandibles.
        b.piece("dome", Kind.GROWTH, Limb.HEAD, 0, -6, 0.4).turn(0.12, 0, 0).time(43, 7).box(Material.SHELL, -4, -2.4, -4, 8, 3, 8, 0.35).box(Material.SHELL, -3, -3.2, -2, 6, 2, 7, 0.1);
        b.piece("nape", Kind.GROWTH, Limb.HEAD, 0, -3, 3.4).time(42.5, 7).box(Material.FLESH, -3, -2, -1, 6, 5, 3, 0.2);
        for (int side = -1; side <= 1; side += 2) {
            String n = side > 0 ? "_left" : "_right";
            b.piece("mandible" + n, Kind.FEELER, Limb.HEAD, side * 2.8, -1, -3.8).turn(-1.9, side * 0.1, side * -0.5).time(47, 6).box(Material.SHELL, -0.5, -3, -1, 1, 4, 2, 0.15).box(Material.BONE, -0.5, -6, -0.5, 1, 4, 1, 0.05);
            b.piece("feeler" + n, Kind.FEELER, Limb.HEAD, side * 2, -8, -2.6).turn(0.5, side * -0.2, side * 0.45).time(49, 4).box(Material.BONE, -0.5, side > 0 ? -7 : -5, -0.5, 1, side > 0 ? 7 : 5, 1, -0.12);
        }
        eyes(b, -5, new double[][] {{1.4, -3.4, 1, 2, 0}, {3.2, -3.9, 1, 1, 0}, {2.6, -2.2, 1, 1, 0}, {-1.6, -3.3, 1, 2, 0}});

        for (int side = -1; side <= 1; side += 2) {
            boolean left = side > 0;
            Limb arm = left ? Limb.LEFT_ARM : Limb.RIGHT_ARM, leg = left ? Limb.LEFT_LEG : Limb.RIGHT_LEG;
            String n = left ? "_left" : "_right";
            double t = left ? 0 : 2;
            b.piece("shoulder" + n, Kind.GROWTH, arm, side * 1, -0.6, 0.4).turn(0.1, 0, side * 0.16).time(23 + t, 13).box(Material.FLESH, -2.5, -2.5, -2.5, 5, 5, 5, 0.25).box(Material.SHELL, side > 0 ? 0.6 : -3.6, -2.2, -2, 3, 3, 4, 0.1);
            b.piece("cuff" + n, Kind.GROWTH, arm, side * 1, 6.5, 0).time(25 + t, 11).box(Material.FLESH, -2, -2, -2, 4, 5, 4, 0.6);
            // Roots that look for something to grow into.
            for (int i = 0; i < 3; i++) {
                b.piece("root" + n + i, Kind.FEELER, arm, side * (2.6 - i * 0.6), 7.4 + i * 0.8, -1.4 + i * 1.6).turn(0.2 - i * 0.2, 0, side * (2.7 + i * 0.1)).time(26 + t + i, 10)
                        .box(Material.SHELL, -0.5, -4 - i, -0.5, 1, 5 + i, 1, 0.1).box(Material.BONE, -0.5, -6 - i, -0.5, 1, 2, 1, -0.15);
            }
            for (int i = 0; i < 4; i++) {
                boolean thumb = i == 3;
                b.piece("claw" + n + i, Kind.CLAW, arm, side * (thumb ? -0.6 : 1.8), 9.9, thumb ? -1.3 : -1.6 + i * 1.6).turn(thumb ? -0.3 : -0.12 + i * 0.12, 0, side * (thumb ? 0.35 : -0.1)).time(26 + t, 9)
                        .box(Material.SHELL, -0.5, -0.8, -0.5, 1, 2, 1, 0.25).box(Material.BONE, -0.5, 1, -0.5, 1, 2, 1, 0.05);
            }
            b.piece("thigh" + n, Kind.GROWTH, leg, side * 0.4, 2, 0.2).time(27 + t, 14).box(Material.FLESH, -2, -2, -2, 4, 7, 4, 0.8);
            b.piece("shin" + n, Kind.GROWTH, leg, 0, 9, 0).time(30 + t, 12).box(Material.FLESH, -2, -1, -2, 4, 4, 4, 0.55);
            for (int i = 0; i < 4; i++) {
                double a = (i - 1.5) * 0.7;
                b.piece("toe" + n + i, Kind.CLAW, leg, Math.sin(a) * 2, 11.4, -Math.cos(a) * 2).turn(-1.4, -a, 0).time(32 + t, 9).box(Material.SHELL, -0.5, -1, -0.5, 1, 3, 1, 0.25).box(Material.BONE, -0.5, 2, -0.5, 1, 1, 1, 0);
            }
        }
    }

    /** All of it is in the back: a ridge with four sockets, out of which the tentacles grow. The rest is drawn tight, the arms are left free for work. */
    private static void grappler(Builder b) {
        b.owner(Owner.GRAPPLER);
        b.piece("saddle", Kind.GROWTH, Limb.BODY, 0, 4.6, 2.2).turn(-0.05, 0, 0).time(16, 19).box(Material.FLESH, -3, -4.6, -0.8, 6, 10, 3, 0.3);
        // Where they come out, as in Tendrils.GRAPPLER.
        double[][] roots = {{3, 1.6, 3.6, 5}, {-3, 1.6, 3.6, 5}, {2.6, 8.4, 2.9, 4}, {-2.6, 8.4, 2.9, 4}};
        for (int i = 0; i < 4; i++) {
            double[] r = roots[i];
            int w = (int) r[3], side = r[0] > 0 ? 1 : -1;
            b.piece("socket_" + i, Kind.GROWTH, Limb.BODY, r[0], r[1], r[2]).turn(i < 2 ? 0.3 : -0.15, side * 0.35, 0).time(17 + i * 0.8, 18).box(Material.FLESH, -w / 2.0, -w / 2.0, -1.6, w, w, 3, 0.1)
                    .box(Material.GLOW, -w / 2.0 + 1, -w / 2.0 + 1, 1, w - 2, w - 2, 1, 0.1);
            // A collar of four plates around it.
            for (int k = 0; k < 4; k++) {
                double a = Math.PI / 2 * k;
                b.piece("collar_" + i + "_" + k, Kind.RIDGE, Limb.BODY, r[0] + Math.sin(a) * w / 2.0, r[1] - Math.cos(a) * w / 2.0, r[2] + 0.6).turn(-0.5 * Math.cos(a), 0.5 * Math.sin(a), a).time(18 + i * 0.8 + k * 0.3, 17)
                        .box(Material.SHELL, -1, -1, -0.6, 2, 2, 2, 0.15);
            }
        }
        for (int i = 0; i < 6; i++) {
            b.piece("ridge_" + i, Kind.RIDGE, Limb.BODY, 0, -0.4 + i * 2, 4.4 - Math.abs(i - 1.5) * 0.3).turn(-0.35, 0, 0).time(15 + i, 20 - i * 0.5).box(Material.SHELL, -1, -1, -1, 2, 2, 2, 0.12)
                    .box(Material.BONE, -0.5, -0.7, 0.8, 1, 1, 2, i % 2 == 0 ? 0.1 : -0.1);
        }
        // Straps of muscle from the back over the shoulders to the breastbone.
        for (int side = -1; side <= 1; side += 2) {
            String n = side > 0 ? "_left" : "_right";
            b.piece("strap" + n, Kind.GROWTH, Limb.BODY, side * 2.6, 2.4, -2.3).turn(0, 0, side * 0.62).time(18, 18).box(Material.SHELL, -1, -3.6, -0.6, 2, 7, 1, 0.15);
            b.piece("yoke" + n, Kind.GROWTH, Limb.BODY, side * 3, -0.1, 0.4).turn(0.1, 0, side * 0.1).time(17, 19).box(Material.SHELL, -1.5, -0.6, -2.4, 3, 1, 6, 0.2);
            b.piece("rib" + n, Kind.GROWTH, Limb.BODY, side * 3.4, 7.6, -2.1).turn(0, 0, side * -0.4).time(19, 17).box(Material.SHELL, -1.5, -0.5, -0.5, 3, 1, 1, 0.12);
        }
        b.piece("heart", Kind.GROWTH, Limb.BODY, 0, 4.6, -2.6).turn(0, 0, Math.PI / 4).time(11, 16).box(Material.GLOW, -1, -1, -0.5, 2, 2, 1, 0.15);
        b.piece("clasp", Kind.GROWTH, Limb.BODY, 0, 4.6, -2.4).turn(0, 0, Math.PI / 4).time(13, 16).box(Material.SHELL, -1.5, -1.5, -0.5, 3, 3, 1, 0.12);

        // Head: a smooth hood drawn to a point behind, and short barbels under the jaw.
        b.piece("hood", Kind.GROWTH, Limb.HEAD, 0, -6.2, 0.2).turn(-0.14, 0, 0).time(43, 7).box(Material.SHELL, -4, -2, -4, 8, 3, 8, 0.32);
        b.piece("hood_back", Kind.GROWTH, Limb.HEAD, 0, -6.6, 4).turn(-0.42, 0, 0).time(43.5, 7).box(Material.SHELL, -3, -1.4, -1, 6, 3, 4, 0.15).box(Material.SHELL, -2, -1, 2.6, 4, 2, 3, 0);
        b.piece("brow", Kind.GROWTH, Limb.HEAD, 0, -5.4, -4.4).turn(0.3, 0, 0).time(42.5, 6).box(Material.SHELL, -1, -1.6, -0.8, 2, 3, 1, 0.15);
        for (int side = -1; side <= 1; side += 2) {
            String n = side > 0 ? "_left" : "_right";
            b.piece("cheek" + n, Kind.GROWTH, Limb.HEAD, side * 4.2, -2.6, -1).turn(0, side * 0.12, side * -0.06).time(41, 8).box(Material.SHELL, -0.5, -2, -2.6, 1, 4, 5, 0.12);
            for (int i = 0; i < 2; i++) {
                b.piece("barbel" + n + i, Kind.FEELER, Limb.HEAD, side * (0.9 + i * 1.5), -0.4, -4.1).turn(2.9 - i * 0.12, 0, side * (-0.1 - i * 0.16)).time(47 + i, 5).box(Material.FLESH, -0.5, i == 0 ? -4 : -3, -0.5, 1, i == 0 ? 4 : 3, 1, 0.05);
            }
        }
        eyes(b, -4.8, new double[][] {{1.7, -4.4, 2, 1, -0.2}, {3.1, -3.1, 1, 1, 0}, {1.9, -2.9, 1, 1, 0}, {-1.8, -4.1, 2, 2, 0.2}});

        for (int side = -1; side <= 1; side += 2) {
            boolean left = side > 0;
            Limb arm = left ? Limb.LEFT_ARM : Limb.RIGHT_ARM, leg = left ? Limb.LEFT_LEG : Limb.RIGHT_LEG;
            String n = left ? "_left" : "_right";
            double t = left ? 0 : 2;
            b.piece("shoulder" + n, Kind.GROWTH, arm, side * 1, -1, 0).turn(0, 0, side * 0.12).time(23 + t, 13).box(Material.SHELL, -2.5, -1.4, -2.5, 5, 3, 5, 0.1);
            b.piece("elbow" + n, Kind.GROWTH, arm, side * 1, 4, 1.8).turn(-0.2, 0, 0).time(25 + t, 11).box(Material.SHELL, -1, -1.5, -0.5, 2, 3, 1, 0.15);
            for (int i = 0; i < 4; i++) {
                boolean thumb = i == 3;
                b.piece("claw" + n + i, Kind.CLAW, arm, side * (thumb ? -0.4 : 1.4), 9.9, thumb ? -1.3 : -1.4 + i * 1.4).turn(thumb ? -0.3 : -0.1 + i * 0.1, 0, side * (thumb ? 0.35 : -0.06)).time(26 + t, 10)
                        .box(Material.BONE, -0.5, -0.4, -0.5, 1, 2, 1, 0);
            }
            b.piece("thigh" + n, Kind.GROWTH, leg, side * 0.2, 2, 0).time(27 + t, 14).box(Material.FLESH, -2, -2, -2, 4, 6, 4, 0.5);
            b.piece("knee" + n, Kind.GROWTH, leg, 0, 5.6, -2).turn(0.18, 0, 0).time(29 + t, 12).box(Material.SHELL, -1.5, -1.5, -1, 3, 3, 1, 0.12);
            b.piece("greave" + n, Kind.GROWTH, leg, 0, 9, -1.8).turn(-0.06, 0, 0).time(30 + t, 11).box(Material.SHELL, -1, -2, -0.8, 2, 4, 1, 0.15);
            // Two broad toes ahead and one behind, to stand on a wall.
            for (int i = 0; i < 3; i++) {
                b.piece("toe" + n + i, Kind.CLAW, leg, i == 2 ? 0 : (i - 0.5) * 2.2, 11.3, i == 2 ? 2 : -2).turn(i == 2 ? 1.35 : -1.35, i == 2 ? 0 : (i - 0.5) * -0.3, 0).time(32 + t, 9)
                        .box(Material.SHELL, -0.5, -1, -0.5, 1, 2, 1, 0.35).box(Material.BONE, -0.5, 1, -0.5, 1, 2, 1, 0);
            }
        }
    }

    /** The creature in the glass. Standing on 0,0,0, about 9 pixels wide when grown. "on" is the growth, 0..1, at which a piece is fully there. */
    private static void culture(Builder b) {
        b.owner(Owner.CULTURE);
        b.piece("blob_core", Kind.GROWTH, Limb.BODY, 0, -4, 0).time(0, 0).box(Material.FLESH, -4, -2.5, -3, 8, 5, 6, 0.3).box(Material.FLESH, -3, -2.5, -4, 6, 5, 8, 0.25).box(Material.FLESH, -3, -3, -3, 6, 6, 6, 0.4);
        b.piece("blob_top", Kind.GROWTH, Limb.BODY, 0.6, -6.8, 0.5).turn(0.08, 0.3, 0.1).time(0.3, 0).box(Material.FLESH, -2.5, -2, -2.5, 5, 4, 5, 0.3);
        b.piece("blob_side", Kind.GROWTH, Limb.BODY, 3.4, -3, -0.6).time(0.55, 0).box(Material.FLESH, -2, -2, -3, 4, 4, 5, 0.1);
        b.piece("blob_foot", Kind.GROWTH, Limb.BODY, -0.6, -1, -0.6).time(0.15, 0).box(Material.GOO, -4, -1, -4, 8, 2, 7, 0.2).box(Material.GOO, -5, 0, -2, 11, 1, 5, 0.1).box(Material.GOO, -2, 0, -5, 5, 1, 9, 0.15);
        b.piece("blob_brow", Kind.GROWTH, Limb.BODY, 0.8, -6.8, -3.6).turn(0.16, 0, 0.1).time(0.5, 0).box(Material.FLESH, -3, -1, -1, 6, 2, 2, 0.2);
        b.piece("blob_lap", Kind.GROWTH, Limb.BODY, -2.6, -2.2, -3.4).turn(0.1, 0.2, 0).time(0.4, 0).box(Material.FLESH, -2, -1.5, -1, 4, 3, 2, 0.25);
        b.piece("blob_back", Kind.GROWTH, Limb.BODY, -2.4, -4.6, 3).time(0.7, 0).box(Material.FLESH, -2, -2, -2, 4, 4, 4, 0.2);
        double[][] eyes = {{1.6, -5.2, 2, 2, 0.1}, {-2.4, -5.0, 2, 1, -0.15}, {3.3, -6.4, 1, 1, 0}, {3.2, -3.7, 1, 1, 0.2}};
        for (int i = 0; i < 4; i++) {
            double[] e = eyes[i];
            b.piece("eye_" + i, Kind.EYE, Limb.BODY, e[0], e[1], -4.4).turn(0, 0, e[4]).time(0.1 + i * 0.25, 0)
                    .box(Material.SHELL, -e[2] / 2, -e[3] / 2, -0.3, (int) e[2], (int) e[3], 1, 0.35)
                    .box(Material.GLOW, -e[2] / 2, -e[3] / 2, -0.7, (int) e[2], (int) e[3], 1, 0.05);
        }
        double[][] spikes = {{0.5, -8.4, 0.6, -0.5, 0.1, 3}, {-2, -7, 2.6, -0.9, -0.4, 3}, {3, -7.6, 1.6, -0.6, 0.5, 2}};
        for (int i = 0; i < 3; i++) {
            double[] s = spikes[i];
            b.piece("spike_" + i, Kind.RIDGE, Limb.BODY, s[0], s[1], s[2]).turn(s[3], 0, s[4]).time(0.6 + i * 0.2, 0)
                    .box(Material.BONE, -0.5, -s[5], -0.5, 1, (int) s[5], 1, 0.1);
        }
    }

    // ---- building ----

    private static final class Builder {
        private final List<Piece> pieces = new ArrayList<>();
        private Owner owner = Owner.ANY;
        private int u, v, rowHeight;

        private String id;
        private Kind kind;
        private Arms arms;
        private Limb limb;
        private final float[] at = new float[6];
        private float on, off, slow;
        private List<Box> boxes;

        void owner(Owner next) {
            flush();
            owner = next;
        }

        Builder piece(String id, Kind kind, Limb limb, double x, double y, double z) {
            flush();
            this.id = id;
            this.kind = kind;
            this.limb = limb;
            arms = Arms.ANY;
            java.util.Arrays.fill(at, 0F);
            at[0] = (float) x;
            at[1] = (float) y;
            at[2] = (float) z;
            on = off = slow = 0F;
            boxes = new ArrayList<>();
            return this;
        }

        Builder turn(double rx, double ry, double rz) {
            at[3] = (float) rx;
            at[4] = (float) ry;
            at[5] = (float) rz;
            return this;
        }

        Builder arms(Arms arms) {
            this.arms = arms;
            return this;
        }

        Builder time(double on, double off) {
            this.on = (float) on;
            this.off = (float) off;
            return this;
        }

        Builder slow(double ticks) {
            slow = (float) ticks;
            return this;
        }

        /** Shelf packing: always the same result for the same table. */
        Builder box(Material material, double x, double y, double z, int w, int h, int d, double grow) {
            int width = 2 * (d + w), height = d + h;
            if (u + width > TEXTURE_SIZE) {
                u = 0;
                v += rowHeight;
                rowHeight = 0;
            }
            boxes.add(new Box(material, (float) x, (float) y, (float) z, w, h, d, (float) grow, u, v));
            u += width;
            rowHeight = Math.max(rowHeight, height);
            if (v + rowHeight > TEXTURE_HEIGHT) throw new IllegalStateException("texture is full");
            return this;
        }

        private void flush() {
            if (id != null) {
                pieces.add(new Piece(id, kind, owner, arms, limb, at[0], at[1], at[2], at[3], at[4], at[5], on, off, slow, List.copyOf(boxes)));
            }
            id = null;
        }

        List<Piece> finish() {
            flush();
            return List.copyOf(pieces);
        }
    }

    private SymbioteShape() {}
}
