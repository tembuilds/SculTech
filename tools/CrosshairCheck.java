import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.function.IntPredicate;
import javax.imageio.ImageIO;

/** Measures the pictures of the script crosshair: the middle of the marks must be the middle of the game's own crosshair, to the pixel. */
public class CrosshairCheck {
    public static void main(String[] args) throws Exception {
        File[] files = new File(args[0]).listFiles((dir, name) -> name.contains("_range_") && name.endsWith(".png"));
        Arrays.sort(files);
        int bad = 0;
        for (File file : files) {
            boolean howler = file.getName().startsWith("howler");
            int colour = howler ? 0xB06CFF : 0xFF6FA0;
            BufferedImage range = ImageIO.read(file), charge = ImageIO.read(new File(file.getParentFile(), file.getName().replace("_range_", howler ? "_charge_" : "_throw_")));
            int scale = file.getName().charAt(file.getName().length() - 5) - '0';
            // The crosshair is 9 pixels wide and white here; the corners are 6 out, the ring 9.
            int[] cross = box(range, 5 * scale + scale, rgb -> Math.min(rgb >> 16 & 255, Math.min(rgb >> 8 & 255, rgb & 255)) > 190);
            int[] corners = box(range, 12 * scale, rgb -> near(rgb, colour, 0.85));
            int[] ring = box(charge, 12 * scale, rgb -> near(rgb, 0xFFFFFF, 1));
            int[] arc = howler ? ring : box(charge, 12 * scale, rgb -> near(rgb, colour, 1));
            boolean good = cross != null && corners != null && ring != null && arc != null && same(cross, corners) && same(cross, ring) && (howler || same(cross, arc));
            if (!good) bad++;
            System.out.println((good ? "ok   " : "WRONG ") + file.getName() + " " + range.getWidth() + "x" + range.getHeight() + " crosshair " + Arrays.toString(cross) + " corners " + Arrays.toString(corners) + " corners charging " + Arrays.toString(ring) + (howler ? "" : " ring " + Arrays.toString(arc)));
        }
        System.out.println(files.length + " pairs, " + bad + " wrong");
        if (bad > 0 || files.length == 0) System.exit(1);
    }

    private static boolean same(int[] a, int[] b) {
        return a[0] + a[2] == b[0] + b[2] && a[1] + a[3] == b[1] + b[3];
    }

    private static boolean near(int rgb, int colour, double share) {
        for (int shift = 0; shift <= 16; shift += 8) if (Math.abs((rgb >> shift & 255) - (colour >> shift & 255) * share) > 12) return false;
        return true;
    }

    /** Left, top, right, bottom of the pixels like that, around the middle of the picture. */
    private static int[] box(BufferedImage image, int reach, IntPredicate like) {
        int[] box = null;
        for (int y = image.getHeight() / 2 - reach; y <= image.getHeight() / 2 + reach; y++) for (int x = image.getWidth() / 2 - reach; x <= image.getWidth() / 2 + reach; x++) {
            if (!like.test(image.getRGB(x, y))) continue;
            if (box == null) box = new int[] {x, y, x, y};
            box = new int[] {Math.min(box[0], x), Math.min(box[1], y), Math.max(box[2], x), Math.max(box[3], y)};
        }
        return box;
    }
}
