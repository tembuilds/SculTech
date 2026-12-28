import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Enlarges small textures to look at them: java tools/MachineZoom.java out.png FACTOR files... */
public final class MachineZoom {
    public static void main(String[] a) throws Exception {
        int f = Integer.parseInt(a[1]), w = 0, h = 0;
        BufferedImage[] in = new BufferedImage[a.length - 2];
        for (int i = 0; i < in.length; i++) {
            in[i] = ImageIO.read(new File(a[i + 2]));
            w += in[i].getWidth() * f + 8;
            h = Math.max(h, in[i].getHeight() * f);
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new java.awt.Color(0x8B8B8B));
        g.fillRect(0, 0, w, h);
        int x = 0;
        for (BufferedImage image : in) {
            g.drawImage(image, x, 0, image.getWidth() * f, image.getHeight() * f, null);
            x += image.getWidth() * f + 8;
        }
        ImageIO.write(out, "png", new File(a[0]));
    }
}
