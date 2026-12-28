import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Paints the texture of the repulsor blast: four tiles of 16x16, white, amber, torn amber shell, ember. Not part of the mod. Run from the project folder: java tools/RepulsorArt.java */
public final class RepulsorArt {
    static final int[][] TILES = {{0xFFF6DC, 0xFFF6DC, 0xFFE9A8}, {0xFFC04A, 0xF08A1E, 0xFFA02E}, {0xFFA02E, 0xF08A1E, 0xC85A14}, {0xC85A14, 0x8A3410, 0x5A2210}};

    public static void main(String[] args) throws Exception {
        BufferedImage image = new BufferedImage(64, 16, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 64; x++) {
            for (int y = 0; y < 16; y++) {
                int[] colours = TILES[x / 16];
                // Patches of two pixels with a few single ones, not noise.
                double patch = hash(x / 2, y / 2) * 0.7 + hash(x + 99, y) * 0.3;
                if (x / 16 == 2 && patch > 0.5) continue;
                double shade = x / 16 == 2 ? patch * 2 : patch;
                image.setRGB(x, y, 0xFF000000 | colours[shade < 0.45 ? 0 : shade < 0.72 ? 1 : 2]);
            }
        }
        ImageIO.write(image, "png", new File("src/main/resources/assets/scultech/textures/entity/ability/repulsor.png"));
    }

    static double hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }
}
