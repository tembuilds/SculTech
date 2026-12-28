import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** Contact sheet: java tools/Sheet.java out.png columns cropWidth cropHeight scalePercent prefix... Crops the middle of each picture in run-visual/screenshots. */
public final class SymbioteSheet {
    public static void main(String[] a) throws Exception {
        int columns = Integer.parseInt(a[1]), cw = Integer.parseInt(a[2]), ch = Integer.parseInt(a[3]);
        double scale = Integer.parseInt(a[4]) / 100.0;
        java.util.List<File> files = new ArrayList<>();
        File[] all = new File(System.getProperty("from", "run-visual/screenshots")).listFiles();
        Arrays.sort(all);
        for (int i = 5; i < a.length; i++) for (File f : all) if (f.getName().startsWith(a[i])) files.add(f);
        int w = (int) (cw * scale), h = (int) (ch * scale) + 14, rows = (files.size() + columns - 1) / columns;
        BufferedImage out = new BufferedImage(w * columns, h * rows, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (int i = 0; i < files.size(); i++) {
            BufferedImage in = ImageIO.read(files.get(i));
            int x = (in.getWidth() - cw) / 2, y = (in.getHeight() - ch) / 2, ox = i % columns * w, oy = i / columns * h;
            g.drawImage(in.getSubimage(Math.max(0, x), Math.max(0, y), Math.min(cw, in.getWidth()), Math.min(ch, in.getHeight())), ox, oy + 14, w - 2, h - 14, null);
            g.setColor(Color.WHITE);
            g.drawString(files.get(i).getName().replace(".png", ""), ox + 4, oy + 11);
        }
        ImageIO.write(out, "png", new File(a[0]));
    }
}
