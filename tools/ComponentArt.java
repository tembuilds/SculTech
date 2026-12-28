import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/** Icons and models of the crafting components, and the palette and slab the other item icons share. Not part of the mod. Run with: bash tools/component_art.sh */
public class ComponentArt {
    private static final Map<Character, Integer> PALETTE = new HashMap<>();
    /** Outline, right edge, left edge, face, shine. */
    static final int[] IRON = tones("12345", 0x23272D, 0x474F59, 0x6F7B86, 0x9AA6AF, 0xD3DADE);
    static final int[] COPPER = tones("abcde", 0x4A2417, 0x7E3F25, 0xB0603A, 0xDB8454, 0xF7C299);
    static final int[] CLAY = tones("hijkl", 0x3B1712, 0x5E2A22, 0x86443A, 0xA85F50, 0xCB8876);
    static final int[] BOARD = tones("GHIJK", 0x0A2117, 0x164530, 0x20633F, 0x2F8552, 0x62B87C);
    /** Nearly black, with embers in its veins. */
    static final int[] CINDER = tones("67890", 0x120E14, 0x231D26, 0x352D38, 0x4A404D, 0x7D7082);
    static final int[] EMBER = tones("CDEFT", 0x5E1608, 0xA3290C, 0xD94A14, 0xF7801E, 0xFFC46A);

    static {
        tones("oABW", 0xA34A0C, 0xF08A1E, 0xFFC14A, 0xFFF3C4); // amber
        tones("pqrst", 0x04141A, 0x0A303A, 0x0F4C58, 0x1A7885, 0x29DFEB); // sculk
        tones("uvwxy", 0x33205A, 0x5F3C94, 0x8D5FC4, 0xC79BF0, 0xFBE4FF); // amethyst
        tones("MR", 0x5E0A08, 0xD0241A); // redstone
        tones("mnO", 0x5E8A1C, 0xB8FF3C, 0xEEFFC8); // lights of the SILT
        tones("NQ", 0xA79C92, 0xF3EDE6); // quartz
        tones("YZ", 0xB26411, 0xFDD835); // gold
        tones("fgLP", 0x0E5A66, 0x2BA8AC, 0x6FE8DC, 0xE0FFFA); // diamond
    }

    private static int[] tones(String letters, int... colours) {
        for (int i = 0; i < colours.length; i++) PALETTE.put(letters.charAt(i), 0xFF000000 | colours[i]);
        return colours;
    }

    public static void main(String[] args) throws Exception {
        sprite("copper_coil",
                "................",
                "....11111111....",
                "..115555554411..",
                ".15554111144321.",
                ".13444444433321.",
                "..113333332211..",
                "..aaa111111aaa..",
                "..aeeeddddccba..",
                "..abcccccbbbaa..",
                "..aeeeddddccba..",
                "..abcccccbbbaaa.",
                "..aeeeddddccbada",
                ".11abcccbbbaaaba",
                "155444444333211.",
                "133333222222221.",
                ".1111111111111..");
        BufferedImage board = slab(3.5, 6.4, BOARD, BOARD);
        overlay(board,
                "................",
                "................",
                "................",
                "................",
                ".......Z........",
                ".....Z....R.....",
                "...Z...1111M....",
                ".....1155431....",
                "...Q.1544321.Z..",
                "...N.1332211....",
                "......1111.Z....",
                ".......Z........",
                ".........Z......");
        save(board, "logic_board");
        BufferedImage layers = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        layers.getGraphics().drawImage(slab(5.8, 6.4, COPPER), 0, 0, null);
        layers.getGraphics().drawImage(slab(3, 6.4, CLAY), 0, 0, null);
        layers.getGraphics().drawImage(slab(0.2, 6.4, IRON), 0, 0, null);
        save(layers, "layered_plate");
        BufferedImage composite = slab(1.5, 6.4, IRON, IRON, COPPER, CLAY, IRON);
        overlay(composite,
                "................",
                "................",
                "................",
                "................",
                ".......1........",
                "................",
                "................",
                "...1........1...",
                "................",
                "................",
                "........1.......");
        save(composite, "composite_plate");
        sprite("flux_core",
                ".....111111.....",
                "....15544321....",
                "...1555444321...",
                "...1333222221...",
                "...aeddddccba...",
                "...1abbbbbba1...",
                "..151oABBAo121..",
                "..141ABWWBA121..",
                "..141ABWWBA121..",
                "..131ABBBAA121..",
                "..121oAAAAo121..",
                "...1abbbbbba1...",
                "...aeddddccba...",
                "...1544433321...",
                "....13322221....",
                ".....111111.....");
        sprite("sculk_fibre",
                "...........pp...",
                "..p.....p.psrp..",
                ".pspp..psppsrp..",
                ".prsp.ptrpsrp.p.",
                "..prsppsrstrppsp",
                "...psrssrsrpprsp",
                "...prsrsrrqpsrp.",
                "....ptssrrssrp..",
                "....puxwwvsrp...",
                "...psruxwvupp...",
                "..psrsruvup.p...",
                ".ptrpsrqrtqp....",
                ".prppsrpqrpqp...",
                ".pp.psrp.prpqp..",
                "....prp...prqp..",
                ".....p.....pp...");
        sprite("resonant_membrane",
                "................",
                ".....uuuuuu.....",
                "...uuxyxxwwuu...",
                "..uxypppppqwvu..",
                ".uxpqrrrrrrqpvu.",
                ".uxprrsssssrrpvu",
                "uxpqrsqqqqsrrpvu",
                "uwpqrsqttqsrrpvu",
                "uwpqrsqqqqsrqpvu",
                ".uvpqrsssssrqpvu",
                ".uvpqqrrrrrqpvu.",
                "..uvvpqqqqppvu..",
                "...uuvvvvvvuu...",
                "...rpuuuuuupr...",
                "...p.r.pr..pp...",
                ".....p..p.......");
        starling();
    }

    /** What the Starling is made of: cindersteel everywhere, and violet where it is alive. */
    private static void starling() throws Exception {
        BufferedImage sheets = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        sheets.getGraphics().drawImage(slab(5.8, 6.4, IRON, COPPER), 0, 0, null);
        sheets.getGraphics().drawImage(slab(3, 6.4, EMBER), 0, 0, null);
        sheets.getGraphics().drawImage(slab(0.2, 6.4, CINDER), 0, 0, null);
        save(sheets, "layered_cindersteel");
        BufferedImage plate = slab(2.5, 6.4, CINDER, CINDER, CINDER, CINDER);
        overlay(plate,
                "................",
                "................",
                "................",
                "................",
                "......E.........",
                "......FE........",
                ".......TF.E.....",
                "...EE...FTE.....",
                ".....FE..E......",
                "......TFE.......",
                ".......E........",
                "....D.....D.....",
                ".....DE..E......");
        save(plate, "cindersteel_plate");
        sprite("homing_chip",
                "................",
                "....Z..ZZ..Z....",
                "..666666666666..",
                "..600000000096..",
                ".Z609999999976Z.",
                "..699999999976..",
                "..6999uuuu9976..",
                ".Z699uwyywu976Z.",
                ".Z699uvxxvu976Z.",
                "..6999uuuu9976..",
                "..699999999876..",
                ".Z699999998876Z.",
                "..677777777776..",
                "..666666666666..",
                "....Y..YY..Y....",
                "................");
        sprite("thruster",
                ".....111111.....",
                "....15554321....",
                "....14433221....",
                "...aeeddccbba...",
                "...abbbbbbbba...",
                "....69998876....",
                "....69998876....",
                "...6999988776...",
                "...6999988776...",
                "..609999888776..",
                "..609999888776..",
                ".60999998887776.",
                ".66666666666666.",
                "..6uvwxyyxwvu6..",
                "...uuvwxxwvuu...",
                "................");
        sprite("cutter_emitter",
                "................",
                "................",
                ".......666666...",
                "..gg..60000096..",
                ".gLPg.69999976..",
                ".gPLf66999997766",
                ".uxwvDD888887776",
                "uxyyxDE999997C76",
                "uxyyxDE999997C76",
                ".uxwvDD888887776",
                ".gLLf66999997766",
                ".gLLf.69999976..",
                "..ff..69888776..",
                ".......666666...",
                "................",
                "................");
        sprite("star_core",
                ".......ww.......",
                "......vxxv......",
                ".666..wyyw..666.",
                ".6F96.wyyw.69F6.",
                ".69F6vxyyxv6F96.",
                "..66vxyWWyxv66..",
                ".vvwxyWWWWyxwvv.",
                "wxyyyWWWWWWyyyxw",
                "wxyyyWWWWWWyyyxw",
                ".vvwxyWWWWyxwvv.",
                "..66vxyWWyxv66..",
                ".69E6vxyyxv6E96.",
                ".6E96.wyyw.69E6.",
                ".666..wyyw..666.",
                "......vxxv......",
                ".......ww.......");
    }

    /**
     * A flat square sheet
 from the usual icon angle, 14 pixels wide without its outline, which is drawn around it. top: where the face starts.
     * face: its colours; edges: one pixel of thickness each, from above, with the colours of its material.
     */
    static BufferedImage slab(double top, double half, int[] face, int[]... edges) {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        if (edges.length == 0) edges = new int[][] {face};
        double middle = top + 1 + half / 2;
        for (int x = 1; x < 15; x++) {
            double reach = (half + 0.6 - Math.abs(x - 7.5)) / 2;
            int first = (int) Math.round(middle - reach), last = (int) Math.round(middle + reach);
            for (int y = first; y <= last; y++) {
                int shine = x + 2 * y - (int) (2 * middle);
                int tone = y == first && x < 9 ? 4 : shine == 4 || shine == 5 ? 4 : shine > 11 ? 2 : 3;
                put(image, x, y, face[tone]);
            }
            for (int i = 0; i < edges.length; i++) put(image, x, last + 1 + i, edges[i][x < 8 ? 2 : 1]);
        }
        BufferedImage out = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean around = image.getRGB(x, y) == 0 && (x > 0 && image.getRGB(x - 1, y) != 0 || x < 15 && image.getRGB(x + 1, y) != 0
                        || y > 0 && image.getRGB(x, y - 1) != 0 || y < 15 && image.getRGB(x, y + 1) != 0);
                out.setRGB(x, y, around ? 0xFF000000 | face[0] : image.getRGB(x, y));
            }
        }
        return out;
    }

    private static void put(BufferedImage image, int x, int y, int rgb) {
        if (y >= 0 && y < 16) image.setRGB(x, y, 0xFF000000 | rgb);
    }

    static void overlay(BufferedImage image, String... rows) {
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < 16; x++) if (rows[y].charAt(x) != '.') image.setRGB(x, y, PALETTE.get(rows[y].charAt(x)));
        }
    }

    static BufferedImage image(String... rows) {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        overlay(image, rows);
        return image;
    }

    static void sprite(String name, String... rows) throws Exception {
        save(image(rows), name);
    }

    static void save(BufferedImage image, String name) throws Exception {
        String assets = "src/main/resources/assets/scultech/";
        ImageIO.write(image, "png", new File(assets + "textures/item/" + name + ".png"));
        Files.writeString(Path.of(assets + "models/item/" + name + ".json"),
                "{ \"parent\": \"minecraft:item/generated\", \"textures\": { \"layer0\": \"scultech:item/" + name + "\" } }\n");
        Files.writeString(Path.of(assets + "items/" + name + ".json"), "{ \"model\": { \"type\": \"minecraft:model\", \"model\": \"scultech:item/" + name + "\" } }\n");
    }
}
