import dev.scultech.client.render.silt.SiltBody;
import dev.scultech.client.render.silt.SiltShape;
import dev.scultech.client.render.silt.SiltShape.Box;
import dev.scultech.client.render.silt.SiltShape.Layer;
import dev.scultech.client.render.silt.SiltShape.Use;
import dev.scultech.client.render.silt.SiltShape.Piece;
import java.awt.image.BufferedImage;

/** Paints the skin of the SILT from the table its model is built from. Every pixel asks where it is on the body, so nothing breaks at the edge of a box. Part of tools/silt_art.sh */
final class SiltSuitArt {
    /** Texture pixels per model pixel. */
    static final int S = 2;
    static final int[] BODY = {0x39434B, 0x465159, 0x546068, 0x626F78, 0x73818A, 0x8E9CA5}, BAND = {0x12161A, 0x191F24, 0x21292F, 0x2A333A, 0x35404A, 0x46535E},
            LIGHT_OFF = {0x24380A, 0x35520E, 0x4A7014}, LIGHT = {0x7FBF1A, 0xB8FF3C, 0xEEFFC4}, PAINT = {0x868686, 0xA8A8A8, 0xC2C2C2, 0xD8D8D8, 0xECECEC, 0xFFFFFF};

    static final int SIZE = SiltShape.TEXTURE_SIZE * S;
    static final BufferedImage base = image(), glow = image(), seam = image(), paint = image(), trim = image(), lamp = image(), wire = image(), flash = image(), spread = image(), thin = image();
    /** What wanders over it, one picture after the other. */
    static final BufferedImage[] stir = new BufferedImage[SiltBody.STIR];

    private static BufferedImage image() {
        return new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
    }

    static void make() throws Exception {
        for (int i = 0; i < stir.length; i++) stir[i] = image();
        for (Box b : SiltShape.PAINTED) faces(b, (px, py, x, y, z, nx, ny, nz, edge) -> pixel(b, px, py, x, y, z, nx, ny, nz, edge));
        String[] names = {"", "_glow", "_seam", "_paint", "_trim", "_lamp", "_wire", "_flash", "_spread", "_thin"};
        BufferedImage[] all = {base, glow, seam, paint, trim, lamp, wire, flash, spread, thin};
        for (int i = 0; i < all.length; i++) ArtMaker.save(all[i], "entity/silt/suit" + names[i]);
        for (int i = 0; i < stir.length; i++) ArtMaker.save(stir[i], "entity/silt/suit_stir" + i);
        // Instead of the skin of whoever wears it: whatever still draws that, no face and no sleeve shows.
        BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) skin.setRGB(x, y, ArtMaker.pick(BAND, 0.2 + 0.4 * ArtMaker.hash(x, y, 430)));
        ArtMaker.save(skin, "entity/silt/skin");
    }

    /** A pixel of the texture, and where that is on the limb. edge: at the rim of its face. */
    interface Texel {
        void at(int px, int py, double x, double y, double z, int nx, int ny, int nz, boolean edge);
    }

    static void faces(dev.scultech.client.render.suit.SuitBox b, Texel out) {
        int w = b.w() * S, h = b.h() * S, d = b.d() * S, u = b.u() * S, v = b.v() * S;
        // As ModelPart unfolds a box: the side at -x, the front (-z), the side at +x, the back; above them the top (-y) and the underside.
        for (int j = 0; j < h; j++) {
            double y = b.y() + (j + 0.5) / S;
            for (int i = 0; i < d; i++) {
                out.at(u + i, v + d + j, b.x(), y, b.z() + b.d() - (i + 0.5) / S, -1, 0, 0, i == 0 || i == d - 1 || j == 0 || j == h - 1);
                out.at(u + d + w + i, v + d + j, b.x() + b.w(), y, b.z() + (i + 0.5) / S, 1, 0, 0, i == 0 || i == d - 1 || j == 0 || j == h - 1);
            }
            for (int i = 0; i < w; i++) {
                out.at(u + d + i, v + d + j, b.x() + (i + 0.5) / S, y, b.z(), 0, 0, -1, i == 0 || i == w - 1 || j == 0 || j == h - 1);
                out.at(u + 2 * d + w + i, v + d + j, b.x() + b.w() - (i + 0.5) / S, y, b.z() + b.d(), 0, 0, 1, i == 0 || i == w - 1 || j == 0 || j == h - 1);
            }
        }
        for (int j = 0; j < d; j++) for (int i = 0; i < w; i++) {
            double x = b.x() + (i + 0.5) / S, z = b.z() + b.d() - (j + 0.5) / S;
            boolean edge = i == 0 || i == w - 1 || j == 0 || j == d - 1;
            out.at(u + d + i, v + j, x, b.y(), z, 0, -1, 0, edge);
            out.at(u + d + w + i, v + j, x, b.y() + b.h(), z, 0, 1, 0, edge);
        }
    }

    /** How far from a line, in model pixels, below which the second colour or the light shows. */
    private static void pixel(Box box, int px, int py, double x, double y, double z, int nx, int ny, int nz, boolean edge) {
        Piece piece = box.piece();
        boolean under = box.layer() == Layer.UNDER;
        boolean limb = piece == Piece.LEFT_ARM || piece == Piece.RIGHT_ARM || piece == Piece.LEFT_LEG || piece == Piece.RIGHT_LEG;
        double side = piece == Piece.RIGHT_ARM || piece == Piece.RIGHT_LEG ? -1 : 1, ax = Math.abs(x);
        int cx = (int) Math.floor(x * 2), cy = (int) Math.floor(y * 2), cz = (int) Math.floor(z * 2);
        double dice = ArtMaker.hash(cx + 31 * cz, cy, 400 + piece.ordinal()), other = ArtMaker.hash(cy, cx - 17 * cz, 410 + piece.ordinal());

        // The bands follow the muscles, in long lines without an end: down the flanks and the middle of the back, once around every limb.
        double band;
        if (piece == Piece.HEAD) {
            // Two lines run from the faceplate over the skull to the neck.
            band = nz < 0 ? face(ax, y) : ny != 0 || nz > 0 ? 0.7 - Math.abs(ax - 2) : Math.max(0.6 - Math.abs(y + 1.6 + 0.45 * z), 0.55 - Math.abs(y + 6.2 - 0.1 * z));
        } else if (piece == Piece.CHEST || piece == Piece.PELVIS) {
            double flank = 1.15 - Math.abs(ax - 4.6 + 1.5 * Math.sin((y + 1.2) * 0.32)); // narrows the waist
            if (nx != 0) band = Math.max(0.9 - Math.abs(z), y > 3 && y < 9 ? 1.4 - Math.abs(z) : -1);
            else if (nz > 0) band = Math.max(0.55 - ax, flank);
            else band = Math.max(flank, y > 5.2 && ax < 2.6 ? 0.28 - Math.abs((y + 0.12 * ax * ax) % 2.2 - 1.3) : -1);
            if (piece == Piece.PELVIS && y > 9.4) band = Math.max(band, 0.75 - Math.abs(ax - (12.6 - y) * 1.5));
        } else {
            // Once around from the outside to the inside, on the way down.
            double turn = nx != 0 ? (nx * side > 0 ? 0 : 8) + z * (nx * side > 0 ? 1 : -1) : (nz < 0 ? 4 : -4) - (x * side - (piece.ordinal() <= Piece.RIGHT_ARM.ordinal() ? 1 : 0)) * (nz < 0 ? 1 : -1);
            band = 0.95 - Math.abs(Math.floorMod((long) Math.floor((y * 1.05 - turn * 0.62 + 40) * 100), 740L) / 100.0 - 3.7) * 0.8;
            if (ny != 0) band = -0.2;
            if (piece == Piece.LEFT_ARM || piece == Piece.RIGHT_ARM) band = Math.max(band, y - 8.4); // hands
            else band = Math.max(band, y - 9.6); // feet
        }
        boolean dark = band + (dice - 0.5) * 0.12 > 0;

        // Light: a lamp in the breast with a forked seam, two thin ends of it on the back, the slits of the visor, and a few sparks.
        double line = 9;
        if (piece == Piece.CHEST && nz < 0) line = y > 2.7 ? ax + (y > 6.2 ? 9 : 0) : Math.abs(ax - (2.7 - y) * 1.35);
        if (piece == Piece.CHEST && ny < 0) line = Math.abs(ax - 3.4) + 0.05;
        if (piece == Piece.CHEST && nz > 0) line = Math.abs(ax - 3.4 + y * 0.8) + (y > 3.4 ? 9 : 0);
        if ((piece == Piece.LEFT_ARM || piece == Piece.RIGHT_ARM) && nx * side > 0) line = Math.abs(z) + (y < -1.5 || y > 1.2 ? 9 : 0);
        if (piece == Piece.CHEST && nz < 0) { // six corners in a dark frame
            double high = Math.abs(y - 3), lamp = Math.max(high, ax * 0.87 + high * 0.5);
            if (lamp < 1.95) {
                line = lamp < 1.3 ? lamp * 0.35 : 9;
                dark = true;
                band = 0.9;
            }
        }
        boolean lit = line < 0.5 || piece == Piece.HEAD && nz < 0 && slit(ax, y) == 0;
        if (limb && !dark && band > -0.55 && dice > 0.95) lit = true; // sparks along the bands

        // A step in the skin is no edge of a plate: its upper side stays as dark as what is around it.
        boolean ledge = ny < 0 && (box.layer() == SiltShape.Layer.RELIEF && y > 1 || piece == Piece.PELVIS);
        double value = 0.6 - 0.032 * (limb ? y : y * 0.6) + (ledge ? -0.06 : ny < 0 ? 0.2 : ny > 0 ? -0.3 : nx != 0 ? -0.1 : 0) + (dice - 0.5) * 0.05;
        if (piece == Piece.HEAD) value = 0.5 - 0.04 * (y + 4) + (ny < 0 ? 0.1 : 0) + (dice - 0.5) * 0.05;
        if (!dark && !ledge) value += band > -0.55 ? 0.17 : Math.max(-0.12, band * 0.05); // a soft edge of light along each band
        else value -= Math.min(0.3, band * 0.3); // deeper towards its middle
        if (other > 0.993 && !(piece == Piece.HEAD && nz < 0)) dark = !dark; // single ones that are somewhere else
        if (under) { // what is left without a reserve: all of it dark, and a little coarser
            value = 0.62 * value + (ArtMaker.hash(Math.floorDiv(cx, 2) + 31 * Math.floorDiv(cz, 2), Math.floorDiv(cy, 2), 440 + piece.ordinal()) - 0.5) * 0.3 + (dark ? -0.08 : 0.12);
            dark = true;
        }
        if (lit) {
            base.setRGB(px, py, ArtMaker.pick(LIGHT_OFF, 0.35 + 0.6 * other));
            boolean calm = piece == Piece.HEAD || piece == Piece.CHEST && nz < 0; // visor and lamp: even, brightest in the middle
            double bright = piece == Piece.HEAD ? 0.8 : calm ? (line < 0.27 ? 0.95 : 0.5) : line < 0.3 ? 0.6 + 0.35 * other : 0.45;
            glow.setRGB(px, py, ArtMaker.pick(LIGHT, bright));
            lamp.setRGB(px, py, ArtMaker.pick(PAINT, calm ? bright : 0.55 + 0.4 * other));
        } else {
            base.setRGB(px, py, ArtMaker.pick(dark ? BAND : BODY, value));
            (dark ? trim : paint).setRGB(px, py, ArtMaker.pick(PAINT, value));
        }
        // When it gets here, in sixths of a tick, one pixel of the body at a time. Then what falls out first as the reserve runs low: never a light, never the skin below.
        double step = 6 * (SiltShape.reach(piece, (float) (Math.floor(x) + 0.5), (float) (Math.floor(y) + 0.5), (float) z) + 2.2 * (ArtMaker.hash((int) Math.floor(x) + 31 * (int) Math.floor(z), (int) Math.floor(y), 450) - 0.5));
        spread.setRGB(px, py, Math.clamp((int) Math.round(step), 1, 255) << 24);
        double loose = 0.55 * ArtMaker.hash((int) Math.floor(x) + 31 * (int) Math.floor(z), (int) Math.floor(y), 460) + 0.45 * ArtMaker.hash((int) Math.floor(x / 2) + 31 * (int) Math.floor(z / 2), (int) Math.floor(y / 2), 461);
        if (!under && !lit) thin.setRGB(px, py, Math.clamp((int) Math.round(255 * loose), 1, 255) << 24);
        // Down along the bands, each in its own lane, over and over.
        if (ny == 0 && !lit && band > (piece == Piece.HEAD && nz < 0 ? 9 : 0.05)) for (int k = 0; k < stir.length; k++) {
            int lane = nx != 0 ? cz + 40 * nx : cx + 80 * nz, row = Math.floorMod(cy - 2 * k, 2 * stir.length);
            double chance = ArtMaker.hash(lane, row, 470 + piece.ordinal());
            if (chance > 0.93) stir[k].setRGB(px, py, ArtMaker.pick(PAINT, 8 * (chance - 0.93)));
        }
        flash.setRGB(px, py, -1);
        if (edge) {
            seam.setRGB(px, py, 0xFFD6FF8A);
            wire.setRGB(px, py, -1);
        }
    }

    /** Half a pixel high, rising outwards. 0: the light of the visor, 1: the dark around it, 2: neither. */
    private static int slit(double ax, double y) {
        int row = (int) Math.floor((-y - 3.5) * 2); // 0..2, each begins under the end of the one before
        if (row >= 0 && row < 3 && ax > 0.5 + row && ax < Math.min(3.5, 2 + row)) return 0;
        double middle = ax < 1.5 ? -3.75 : ax < 2.5 ? -4.25 : -4.75;
        return ax < 3.5 && Math.abs(y - middle) < 0.6 ? 1 : 2;
    }

    /** The faceplate: over 0 its seams, the visor and the frame around it. Below, plate. */
    private static double face(double ax, double y) {
        if (slit(ax, y) < 2) return 0.9;
        double wide = y < -5 ? 3.5 + (y + 5) * 0.35 : y < -2.5 ? 3.5 : 3.5 + (y + 2.5) * -0.75; // where the plate ends: narrow brow, wide cheeks, pointed chin
        double frame = 0.35 - Math.abs(ax - wide - 0.1);
        double cheek = y > -3 ? 0.3 - Math.abs(ax - 2.1 + (y + 3) * 0.3) : -1; // the jaw is a piece of its own
        double mouth = y > -1.5 && y < -1 && ax < 1 ? 0.3 : -1;
        return Math.max(Math.max(frame, cheek), mouth);
    }

    private SiltSuitArt() {}
}
