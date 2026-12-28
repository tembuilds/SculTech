import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** Counts what is left to see of the bright magenta skin that the bodies in some pictures wear under a suit. Not part of the mod. Run with: bash tools/skin_check.sh */
public class SkinCheck {
    public static void main(String[] args) throws Exception {
        File[] files = new File(args[0]).listFiles((dir, name) -> name.endsWith(".png"));
        Arrays.sort(files);
        boolean bad = false;
        for (File file : files) {
            BufferedImage image = ImageIO.read(file);
            int count = 0, atX = 0, atY = 0;
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                if (r < 40 || b < 40 || g * 3 > Math.min(r, b) || Math.abs(r - b) > 40) continue;
                count++;
                atX = x;
                atY = y;
            }
            boolean bare = file.getName().startsWith("bare"); // the control: there it has to be seen
            if (bare ? count < 500 : count > 0) bad = true;
            if (count > 0 || bare) System.out.println(file.getName() + ": " + count + " pixels of skin, one at " + atX + ", " + atY);
        }
        System.out.println(files.length + " pictures, " + (bad ? "SKIN SHOWS" : "no skin"));
        System.exit(bad ? 1 : 0);
    }
}
