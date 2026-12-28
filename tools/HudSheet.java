import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** Contact sheet of one corner of the pictures, pixels kept sharp: java tools/HudSheet.java out.png columns x y width height FACTOR prefix... Negative y counts from below. */
public final class HudSheet {
    public static void main(String[] a) throws Exception {
        int columns = Integer.parseInt(a[1]), x = Integer.parseInt(a[2]), y = Integer.parseInt(a[3]), cw = Integer.parseInt(a[4]), ch = Integer.parseInt(a[5]), k = Integer.parseInt(a[6]);
        java.util.List<File> files = new ArrayList<>();
        File[] all = new File(System.getProperty("dir", "run-visual/screenshots")).listFiles();
        Arrays.sort(all);
        for (int i = 7; i < a.length; i++) for (File f : all) if (f.getName().startsWith(a[i])) files.add(f);
        int w = cw * k + 4, h = ch * k + 16;
        BufferedImage out = new BufferedImage(w * columns, h * ((files.size() + columns - 1) / columns), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        for (int i = 0; i < files.size(); i++) {
            BufferedImage in = ImageIO.read(files.get(i));
            int ox = i % columns * w, oy = i / columns * h, top = y < 0 ? in.getHeight() + y : y;
            g.drawImage(in.getSubimage(x, top, Math.min(cw, in.getWidth() - x), Math.min(ch, in.getHeight() - top)), ox, oy + 14, Math.min(cw, in.getWidth() - x) * k, Math.min(ch, in.getHeight() - top) * k, null);
            g.setColor(Color.WHITE);
            g.drawString(files.get(i).getName().replace(".png", ""), ox + 4, oy + 11);
        }
        ImageIO.write(out, "png", new File(a[0]));
    }
}
