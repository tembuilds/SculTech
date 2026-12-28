import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Paints the texture of the laser: four tiles of 16x16, white-violet, light violet, torn shell, deep violet, and below them the same in grey for painted suits. Not part of the mod. Run from the project folder: java tools/CutterArt.java */
public final class CutterArt {
    static final int[][] VIOLET = {{0xFFFFFF, 0xF4ECFF, 0xE2D0FF}, {0xC9A6FF, 0xB487FA, 0xD8BEFF}, {0xA678F0, 0x8A55DE, 0x7040C4}, {0x7040C4, 0x5A2FA6, 0x432084}};
    static final int[][] GREY = {{0xFFFFFF, 0xFFFFFF, 0xEFEFEF}, {0xF0F0F0, 0xDEDEDE, 0xFFFFFF}, {0xCCCCCC, 0xB4B4B4, 0x9A9A9A}, {0x9A9A9A, 0x828282, 0x6A6A6A}};

    public static void main(String[] args) throws Exception {
        BufferedImage image = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 64; x++) {
            for (int y = 0; y < 16; y++) {
                // Drawn out along the beam: runs of three pixels in one of three colours.
                double patch = hash(x / 3 + x / 16 * 7, y) * 0.75 + hash(x + 99, y) * 0.25;
                if (x / 16 == 2 && patch > 0.46) continue;
                double shade = x / 16 == 2 ? patch * 2.1 : patch;
                int at = shade < 0.45 ? 0 : shade < 0.72 ? 1 : 2;
                image.setRGB(x, y, 0xFF000000 | VIOLET[x / 16][at]);
                image.setRGB(x, y + 16, 0xFF000000 | GREY[x / 16][at]);
            }
        }
        ImageIO.write(image, "png", new File("src/main/resources/assets/scultech/textures/entity/ability/cutter.png"));
    }

    static double hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }
}
