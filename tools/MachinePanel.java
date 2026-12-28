import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Paints GUI panels in the look of the machines: dark iron plate, copper edge, rivets, sunken slots, amber lamps.
 * <pre>
 *   MachinePanel p = new MachinePanel(176, 176);
 *   p.workspace(7, 17, 162, 66);
 *   p.slot(48, 41);                 // the same x and y as in the menu
 *   p.playerSlots(8, 94);
 *   p.gauge(153, 20, 10, 58);       // empty tube, fill it from code between x+1..x+w-1
 *   p.save("gui/container/my_machine");  // 256 x 256, panel top left; the space from x = 176 on is free for moving parts
 * </pre>
 * Text colours for the screen class: title EBA673, text 9AA6AF, numbers FFB23E. Vanilla's dark grey labels cannot be read on it.
 * Another program in tools/ can simply use this class: "java tools/Other.java" finds it.
 */
public final class MachinePanel {
    public static final int[] IRON = {0x14171B, 0x1C2025, 0x23272D, 0x2B3037, 0x343A42, 0x474F59, 0x5C6671, 0x76828D, 0x9AA6AF};
    public static final int[] COPPER = {0x4A2417, 0x6E3621, 0x8F4A2C, 0xB0603A, 0xCF7D4E, 0xEBA673};
    public static final int[] AMBER = {0x2E1A0C, 0x63401D, 0xA85A14, 0xF08A1E, 0xFFB23E, 0xFFE08A};

    public final BufferedImage image = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);

    public MachinePanel(int width, int height) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int edge = Math.min(Math.min(x, width - 1 - x), Math.min(y, height - 1 - y));
                int corner = Math.min(x, width - 1 - x) + Math.min(y, height - 1 - y);
                if (corner < 2) continue; // cut corners
                boolean light = x == edge || y == edge; // light from the top left
                int colour = switch (edge) {
                    case 0 -> 0x0A0B0E;
                    case 1 -> light ? IRON[7] : IRON[3];
                    case 2 -> light ? IRON[5] : IRON[2];
                    case 3 -> COPPER[light ? 4 : 2];
                    case 4 -> 0x0F1114;
                    default -> {
                        double n = hash(x / 7, y, 3) * 0.6 + hash(x / 23, y, 5) * 0.4; // brushed
                        yield n > 0.78 ? 0x393F48 : n < 0.2 ? 0x2D3239 : 0x333941;
                    }
                };
                if (corner == 2) colour = 0x0A0B0E;
                set(x, y, colour);
            }
        }
        for (int[] at : new int[][] {{6, 6}, {width - 9, 6}}) rivet(at[0], at[1]);
    }

    public static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }

    public void set(int x, int y, int rgb) {
        image.setRGB(x, y, 0xFF000000 | rgb);
    }

    public void fill(int x, int y, int w, int h, int rgb) {
        for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) set(i, j, rgb);
    }

    /** 3 x 3 dome. */
    public void rivet(int x, int y) {
        int[][] dome = {{7, 7, 5}, {7, 6, 4}, {5, 4, 0}};
        for (int j = 0; j < 3; j++) for (int i = 0; i < 3; i++) set(x + i, y + j, IRON[dome[j][i]]);
    }

    /** A sunken area: dark edge above and left, light one below and right. */
    public void sunken(int x, int y, int w, int h, int rgb) {
        fill(x, y, w, h, rgb);
        fill(x, y, w, 1, 0x0A0B0E);
        fill(x, y, 1, h, 0x0A0B0E);
        fill(x + 1, y + h - 1, w - 1, 1, IRON[6]);
        fill(x + w - 1, y + 1, 1, h - 1, IRON[6]);
        set(x + w - 1, y, IRON[4]);
        set(x, y + h - 1, IRON[4]);
    }

    /** The darker field where the machine's own things are. */
    public void workspace(int x, int y, int w, int h) {
        sunken(x, y, w, h, IRON[1]);
        for (int j = y + 1; j < y + h - 1; j++) {
            for (int i = x + 1; i < x + w - 1; i++) if (hash(i / 5, j, 9) > 0.8) set(i, j, 0x20242A);
        }
    }

    /** x and y as in the menu, so the frame starts one pixel earlier. */
    public void slot(int x, int y) {
        sunken(x - 1, y - 1, 18, 18, 0x4A525C);
        fill(x, y, 16, 1, 0x343A42);
        fill(x, y, 1, 16, 0x3C434B);
    }

    /** A slot that matters: with a copper frame. */
    public void framedSlot(int x, int y) {
        for (int i = -4; i < 20; i++) {
            for (int j = -4; j < 20; j++) {
                int edge = Math.min(Math.min(i + 4, 19 - i), Math.min(j + 4, 19 - j));
                boolean light = i + 4 == edge || j + 4 == edge;
                if (edge < 3) set(x + i, y + j, edge == 0 ? 0x0A0B0E : COPPER[edge == 1 ? light ? 5 : 2 : light ? 3 : 1]);
            }
        }
        slot(x, y);
    }

    /** 27 + 9 slots, placed like addStandardInventorySlots(inventory, x, y). */
    public void playerSlots(int x, int y) {
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++) slot(x + column * 18, y + row * 18);
        for (int column = 0; column < 9; column++) slot(x + column * 18, y + 58);
    }

    /** An empty tube with copper ends and marks at every quarter. w and h are the outside. */
    public void gauge(int x, int y, int w, int h) {
        sunken(x, y, w, h, 0x0C0E11);
        for (int i = 1; i < 4; i++) fill(x + w - 3, y + h * i / 4, 2, 1, IRON[4]);
        for (int end : new int[] {y - 2, y + h}) {
            fill(x - 1, end, w + 2, 2, COPPER[3]);
            fill(x - 1, end, w + 2, 1, COPPER[5]);
            fill(x + w, end, 1, 2, COPPER[1]);
        }
    }

    /** 5 x 5 lamp in a dark ring. */
    public void lamp(int x, int y, boolean on) {
        fill(x, y, 5, 5, 0x0A0B0E);
        int[] c = on ? new int[] {AMBER[5], AMBER[4], AMBER[3]} : new int[] {AMBER[1], AMBER[0], 0x1E120A};
        for (int j = 0; j < 3; j++) for (int i = 0; i < 3; i++) set(x + 1 + i, y + 1 + j, c[Math.min(2, (i + j + 1) / 2)]);
    }

    /** name without folder and ending, for example "gui/container/die_press". */
    public void save(String name) throws Exception {
        File file = new File("src/main/resources/assets/scultech/textures/" + name + ".png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println(file);
    }
}
