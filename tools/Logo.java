import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Paints the logo: one helmet, half Rivet, half symbiote. Run in the project folder: java tools/Logo.java */
public final class Logo {
    static final int[] IRON = {0x23272D, 0x343A42, 0x474F59, 0x5C6671, 0x76828D, 0x9AA6AF};
    static final int[] COPPER = {0x4A2417, 0x6E3621, 0x8F4A2C, 0xB0603A, 0xCF7D4E, 0xEBA673};
    static final int[] SCULK = {0x05090C, 0x0A1418, 0x0F2025, 0x142D32, 0x1B3A40};
    static final int GLOW = 0x29DFEB, GLOW_DIM = 0x14808A, AMBER = 0xFFB23E, AMBER_HOT = 0xFFE08A, DARK = 0x101216;

    /** Outline of the left half, first filled column per row; the right half mirrors it. */
    static final int[] LEFT = {99, 99, 11, 8, 6, 5, 4, 4, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 4, 4, 5, 5, 6, 7, 8, 9, 11, 99, 99};
    /** Where the two halves meet, per row: torn, not cut. */
    static final int[] SEAM = {16, 16, 16, 17, 17, 16, 15, 15, 16, 17, 17, 16, 15, 14, 15, 16, 17, 17, 16, 15, 15, 16, 17, 16, 15, 15, 16, 17, 16, 16, 16, 16};
    static final String[] FONT = { // S C U L T E C H, 5x7
            "01111 10000 10000 01110 00001 00001 11110", "01111 10000 10000 10000 10000 10000 01111", "10001 10001 10001 10001 10001 10001 01110",
            "10000 10000 10000 10000 10000 10000 11111", "11111 00100 00100 00100 00100 00100 00100", "11111 10000 10000 11110 10000 10000 11111",
            "01111 10000 10000 10000 10000 10000 01111", "10001 10001 10001 11111 10001 10001 10001"};

    public static void main(String[] args) throws Exception {
        BufferedImage emblem = emblem();
        save(emblem, 1, "src/main/resources/assets/scultech/textures/item/logo.png"); // icon of the creative tab
        save(emblem, 8, "src/main/resources/icon.png");
        BufferedImage logo = new BufferedImage(136, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = logo.createGraphics();
        g.drawImage(emblem, 0, 0, null);
        g.dispose();
        for (int i = 0; i < 8; i++) letter(logo, FONT[i].split(" "), 38 + i * 12, 9, i < 4);
        save(logo, 4, "src/main/resources/logo.png");
    }

    static BufferedImage emblem() {
        BufferedImage im = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 32; y++) for (int x = LEFT[y]; x <= 31 - LEFT[y]; x++) {
            boolean edge = x == LEFT[y] || x == 31 - LEFT[y] || LEFT[y - 1] > Math.min(x, 31 - x) || LEFT[y + 1] > Math.min(x, 31 - x);
            if (x < SEAM[y]) set(im, x, y, edge ? DARK : IRON[Math.clamp(4 - y / 8 - (x < 6 ? 1 : 0) + (x + y * 3) % 11 / 10, 0, 5)]);
            else set(im, x, y, edge ? SCULK[0] : SCULK[Math.clamp(3 - y / 11 + ((x * 7 + y * 5) % 13 == 0 ? 1 : 0), 0, 4)]);
        }
        // Rivet half: copper crest and cheek, plate edges, rivets, eye slit, grille.
        fill(im, 13, 2, 3, 8, COPPER[3]); fill(im, 13, 2, 1, 8, COPPER[5]); fill(im, 15, 3, 1, 6, COPPER[1]);
        fill(im, 4, 10, 11, 1, IRON[5]); fill(im, 4, 11, 11, 1, IRON[0]);
        fill(im, 5, 13, 9, 5, DARK); fill(im, 6, 14, 7, 3, AMBER); fill(im, 7, 14, 5, 1, AMBER_HOT); fill(im, 6, 16, 1, 1, 0xF08A1E);
        fill(im, 4, 20, 6, 5, COPPER[3]); fill(im, 4, 20, 6, 1, COPPER[5]); fill(im, 5, 24, 5, 1, COPPER[1]); fill(im, 9, 21, 1, 3, COPPER[2]);
        for (int y = 21; y < 28; y += 2) fill(im, 11, y, 4, 1, DARK);
        for (int[] r : new int[][] {{6, 8}, {11, 8}, {5, 22}, {8, 22}}) { set(im, r[0], r[1], IRON[5]); set(im, r[0], r[1] + 1, IRON[0]); }
        // Living half: three uneven eyes, veins running back from them, the torn edge glowing.
        fill(im, 19, 13, 5, 3, GLOW_DIM); fill(im, 20, 13, 3, 3, GLOW); set(im, 21, 14, 0xE8FFFF);
        fill(im, 25, 10, 2, 2, GLOW); set(im, 26, 10, 0xE8FFFF); fill(im, 24, 18, 2, 2, GLOW); set(im, 24, 18, 0xE8FFFF);
        int[][] veins = {{18, 7}, {19, 6}, {20, 6}, {21, 5}, {22, 5}, {23, 6}, {24, 7}, {24, 8}, {19, 19}, {20, 20}, {20, 21}, {21, 22}, {22, 22}, {23, 23}, {23, 24},
                {19, 24}, {19, 25}, {20, 26}, {27, 14}, {27, 15}, {28, 16}, {27, 21}, {26, 22}};
        for (int[] v : veins) set(im, v[0], v[1], GLOW_DIM);
        for (int y = 2; y < 30; y++) set(im, SEAM[y], y, y % 5 == 0 ? GLOW : GLOW_DIM);
        // Two feelers over the head.
        for (int[] t : new int[][] {{22, 2}, {23, 1}, {24, 1}, {25, 2}, {27, 6}, {28, 5}, {29, 4}, {29, 3}}) set(im, t[0], t[1], SCULK[3]);
        set(im, 26, 2, GLOW); set(im, 29, 2, GLOW);
        return im;
    }

    static void letter(BufferedImage im, String[] rows, int x0, int y0, boolean alive) {
        for (int pass = 0; pass < 2; pass++) for (int y = 0; y < 7; y++) for (int x = 0; x < 5; x++) {
            if (rows[y].charAt(x) == '0') continue;
            if (pass == 0) { fill(im, x0 + x * 2 - 1, y0 + y * 2 - 1, 4, 4, alive ? SCULK[0] : DARK); continue; }
            int[] p = alive ? new int[] {0x14808A, 0x1BB0BC, GLOW, 0xA6F6FB} : new int[] {COPPER[2], COPPER[3], COPPER[4], COPPER[5]};
            for (int i = 0; i < 4; i++) {
                int py = y * 2 + i / 2;
                set(im, x0 + x * 2 + i % 2, y0 + py, p[py == 0 ? 3 : py < 5 ? 2 : py < 10 ? 1 : 0]);
            }
        }
    }

    static void set(BufferedImage im, int x, int y, int rgb) {
        im.setRGB(x, y, 0xFF000000 | rgb);
    }

    static void fill(BufferedImage im, int x, int y, int w, int h, int rgb) {
        for (int i = 0; i < w * h; i++) set(im, x + i % w, y + i / w, rgb);
    }

    static void save(BufferedImage im, int scale, String name) throws Exception {
        BufferedImage out = new BufferedImage(im.getWidth() * scale, im.getHeight() * scale, BufferedImage.TYPE_INT_ARGB);
        out.createGraphics().drawImage(im, 0, 0, out.getWidth(), out.getHeight(), null);
        ImageIO.write(out, "png", new File(name));
    }
}
