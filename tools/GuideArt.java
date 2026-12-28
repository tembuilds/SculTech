import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.Map;
import java.util.Random;
import javax.imageio.ImageIO;

/** The guide book: one half riveted iron (as MachinePanel paints it), the other half sculk. Run tools/guide_art.sh. */
public final class GuideArt {
    private static final String TEXTURES = "src/main/resources/assets/scultech/textures/";
    private static final int[] SCULK = {0x05090C, 0x0A1216, 0x0E1A1F, 0x12262C, 0x12303A, 0x1B4A57, 0x0A8C96, 0x29DFEB};

    public static void main(String[] args) throws Exception {
        item();
        BufferedImage tech = new MachinePanel(96, 96).image.getSubimage(0, 0, 96, 96);
        save("gui/sprites/guide/tech", tech, "\"type\": \"nine_slice\", \"width\": 96, \"height\": 96, \"border\": 12");
        save("gui/sprites/guide/sculk", sculk(), "\"type\": \"nine_slice\", \"width\": 96, \"height\": 96, \"border\": 12");
        save("gui/sprites/guide/spine", spine(), "\"type\": \"tile\", \"width\": 14, \"height\": 46");
        save("gui/sprites/guide/veins_top", veins(64, 48, true), null);
        save("gui/sprites/guide/veins_bottom", veins(96, 64, false), null);
    }

    private static void item() throws Exception {
        String[] rows = {
                "................",
                "..kkkkkkkkkkkk..",
                ".kpqaaabbbctsk..",
                ".kqrabbbbctssxk.",
                ".kpqabzbbctvsxk.",
                ".kqrabbbctsssyk.",
                ".kpqabbctssuwxk.",
                ".kqrbbctsuvssxk.",
                ".kpqbbctssussyk.",
                ".kqrbctsvssstxk.",
                ".kpqbctssswssxk.",
                ".kqrctsssssusyk.",
                ".kqkkkkkkkkkkxk.",
                ".kkxxyxxxyxxxyk.",
                "..kkkkkkkkkkkk..",
                "................"};
        Map<Character, Integer> colours = Map.ofEntries(Map.entry('k', 0x14171B), Map.entry('a', 0x9AA6AF), Map.entry('b', 0x76828D), Map.entry('c', 0x474F59),
                Map.entry('p', 0xEBA673), Map.entry('q', 0xB0603A), Map.entry('r', 0x6E3621), Map.entry('s', 0x0D181D), Map.entry('t', 0x12303A), Map.entry('u', 0x1B4A57),
                Map.entry('v', 0x29DFEB), Map.entry('w', 0x0A8C96), Map.entry('x', 0xE4DCC2), Map.entry('y', 0xB5AB8E), Map.entry('z', 0xFFB23E));
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (rows[y].charAt(x) != '.') image.setRGB(x, y, 0xFF000000 | colours.get(rows[y].charAt(x)));
        save("item/guide_book", image, null);
    }

    /** Nearly even in the middle, so that text can be read; the growth is on the edge. */
    private static BufferedImage sculk() {
        BufferedImage image = new BufferedImage(96, 96, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 96; y++) {
            for (int x = 0; x < 96; x++) {
                int edge = Math.min(Math.min(x, 95 - x), Math.min(y, 95 - y)), corner = Math.min(x, 95 - x) + Math.min(y, 95 - y);
                double blob = MachinePanel.hash(x / 3, y / 3, 11) * 0.7 + MachinePanel.hash(x, y, 12) * 0.3, dot = MachinePanel.hash(x, y, 13);
                if (corner < 2 || edge == 0 && blob > 0.8) continue; // frayed
                int colour;
                if (edge < 1 || corner == 2) colour = SCULK[0];
                else if (edge < 4 + (int) (blob * 4)) colour = dot > 0.985 ? SCULK[7] : dot > 0.94 ? SCULK[6] : blob > 0.6 ? SCULK[5] : blob > 0.35 ? SCULK[4] : SCULK[2];
                else colour = dot > 0.97 ? SCULK[3] : blob > 0.62 ? SCULK[2] : SCULK[1];
                image.setRGB(x, y, 0xFF000000 | colour);
            }
        }
        return image;
    }

    /** Copper hinge on dark iron. The other side has begun to eat it. */
    private static BufferedImage spine() {
        BufferedImage image = new BufferedImage(14, 46, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 46; y++) {
            int front = 9 + (int) Math.round(1.6 * Math.sin(y * 2 * Math.PI / 23) + 1.2 * Math.sin(y * 2 * Math.PI / 46 * 5));
            for (int x = 0; x < 14; x++) {
                boolean band = y >= 14 && y < 26;
                int colour;
                if (x == 0 || x == 13) colour = 0x05070A;
                else if (x < front) {
                    int light = x == 1 ? 6 : x < 4 ? 5 : x < 7 ? 3 : 2;
                    colour = band ? MachinePanel.COPPER[y == 14 ? 5 : y == 25 ? 0 : Math.max(0, light - 2)] : MachinePanel.IRON[light];
                    if (band && x == 4 && (y == 17 || y == 22)) colour = MachinePanel.IRON[8];
                    if (band && x == 5 && (y == 18 || y == 23)) colour = MachinePanel.IRON[2];
                } else {
                    double dot = MachinePanel.hash(x, y, 21);
                    colour = x == front ? SCULK[5] : dot > 0.95 ? SCULK[7] : dot > 0.85 ? SCULK[6] : dot > 0.5 ? SCULK[4] : SCULK[2];
                }
                image.setRGB(x, y, 0xFF000000 | colour);
            }
        }
        return image;
    }

    /** Branches out of the right corner, fainter towards the tips. */
    private static BufferedImage veins(int width, int height, boolean fromTop) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(fromTop ? 5 : 8);
        for (int i = 0; i < 5; i++) {
            double angle = Math.PI + (fromTop ? 1 : -1) * (0.15 + i * 0.3);
            branch(image, random, width - 1, fromTop ? 0 : height - 1, angle, (int) (Math.min(width, height) * (0.7 + random.nextDouble() * 0.5)), 1.0);
        }
        return image;
    }

    private static void branch(BufferedImage image, Random random, double x, double y, double angle, int length, double strength) {
        for (int i = 0; i < length; i++) {
            double left = strength * (1 - (double) i / length);
            int px = (int) x, py = (int) y;
            if (px < 0 || py < 0 || px >= image.getWidth() || py >= image.getHeight()) return;
            int alpha = (int) (150 * left);
            if (alpha > image.getRGB(px, py) >>> 24) image.setRGB(px, py, alpha << 24 | (left > 0.75 ? 0x1FA9B2 : 0x14707A));
            angle += (random.nextDouble() - 0.5) * 0.7;
            x += Math.cos(angle);
            y -= Math.sin(angle);
            if (i > 4 && random.nextInt(11) == 0) branch(image, random, x, y, angle + (random.nextBoolean() ? 0.8 : -0.8), (length - i) * 2 / 3, left);
        }
    }

    /** scaling: how the game stretches a piece of the screen. */
    private static void save(String name, BufferedImage image, String scaling) throws Exception {
        File file = new File(TEXTURES + name + ".png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        if (scaling != null) Files.writeString(file.toPath().resolveSibling(file.getName() + ".mcmeta"), "{\"gui\": {\"scaling\": {" + scaling + "}}}\n");
        System.out.println(file);
    }
}
