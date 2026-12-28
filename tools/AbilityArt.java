import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Paints the textures of whip and tendril. Not part of the mod. Run with: bash tools/ability.sh */
public final class AbilityArt {
    static final File OUT = new File("src/main/resources/assets/scultech/textures/entity/ability");
    // From dark to light.
    static final int[] FLESH = {0x05090C, 0x091216, 0x0D1B20, 0x12262C, 0x1B3A40}, BONE = {0x6E6550, 0x8F8567, 0xB0A584, 0xC9BFA3, 0xE4DCC4};

    public static void main(String[] args) throws Exception {
        OUT.mkdirs();
        // 4 sides of 4 pixels, one block of length = 32 pixels, repeats.
        BufferedImage flesh = new BufferedImage(16, 32, BufferedImage.TYPE_INT_ARGB), glow = new BufferedImage(16, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 16; x++) {
                int side = x / 4, across = x % 4, ring = (y + side) % 4;
                // Rings of muscle: a light front edge, a dark groove. The top side is the lightest.
                int shade = (ring == 0 ? 4 : ring == 3 ? 0 : 2) - (across == 0 || across == 3 ? 1 : 0) + (hash(x, y) > 0.8 ? 1 : 0);
                flesh.setRGB(x, y, 0xFF000000 | FLESH[Math.clamp(shade, 0, 4)]);
                // One vein that wanders over two of the sides, and suckers on a third.
                int vein = (int) Math.round(1.5 + 1.4 * Math.sin((y + side * 9) * Math.PI / 8));
                // Its light swells and fades along the way, so it does not look like a row of lamps.
                int light = (int) (0x90 + 0x60 * Math.sin((y + side * 5) * Math.PI / 16)) - (ring == 3 ? 0x28 : 0);
                if (side % 2 == 0 && across == vein) glow.setRGB(x, y, 0xFF000000 | light * 0x010101);
                if (side == 1 && y % 16 < 2 && (across == 1 || across == 2)) glow.setRGB(x, y, 0xFF606060);
            }
        }
        BufferedImage claw = new BufferedImage(16, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 16; x++) {
                int across = x % 4, shade = 1 + y / 7 + (across == 1 ? 1 : across == 3 ? -1 : 0) - (hash(x, y) > 0.82 ? 1 : 0);
                claw.setRGB(x, y, 0xFF000000 | BONE[Math.clamp(shade, 0, 4)]);
            }
        }
        ImageIO.write(flesh, "png", new File(OUT, "tentacle.png"));
        ImageIO.write(glow, "png", new File(OUT, "tentacle_glow.png"));
        ImageIO.write(claw, "png", new File(OUT, "claw.png"));
    }

    static double hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }
}
