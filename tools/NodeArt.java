import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import javax.imageio.ImageIO;

/** Sculk node, Resonator and Spawner Harvester. Not part of the mod. Run with: bash tools/node_art.sh */
public final class NodeArt {
    private static final String ASSETS = "src/main/resources/assets/scultech/";

    public static void main(String[] args) throws Exception {
        item("sculk_node", "generated", ComponentArt.image(
                "................",
                "................",
                "......y..y......",
                ".....NtttsN.....",
                ".....NtWttN.....",
                ".....NttttN.....",
                "...pppsttsppp...",
                "..prsrqrrqrsrp..",
                ".prsrssrrsrqrrp.",
                ".prrqrrsrrrsrqp.",
                "..pqrrqrrqrrqp..",
                ".pspqqppppqqpsp.",
                "ps.psp.ps.psp.sp",
                "p...ps..sp.ps..p",
                "....p....p..p...",
                "................"));
        // A tuning fork with jaws: copper, wrapped in sculk where the hand holds it, something living between the prongs.
        item("resonator", "handheld", ComponentArt.image(
                "..........aaa...",
                ".........aeda...",
                "........aedca...",
                "........adcat...",
                "........adbtttaa",
                "........adcttaea",
                "........aedcbdda",
                ".......paaedddca",
                "......ptqadccba.",
                ".....pstqpaaaa..",
                "....psrqtp......",
                "...ptrqsp.......",
                "..pstqrp........",
                ".arrqsp.........",
                "adcaqp..........",
                "aaaap..........."));
        // An empty cage of sculk and bone with a bulb of ichor on top.
        item("spawner_harvester", "generated", ComponentArt.image(
                "......pttp......",
                ".....ptLLtp.....",
                ".....ptPLtp.....",
                "...N.pttttp.N...",
                "...QN.pttp.NQ...",
                "..pNNqpqqpqNNp..",
                ".prsqsrssrsqsrp.",
                ".pqspppppppprqp.",
                ".psqpN....Npqsp.",
                ".prpp......pprp.",
                ".tqp........pqt.",
                ".psp........psp.",
                ".pqrp..NN..prqp.",
                ".psrqpsrqspqrsp.",
                "ppqrsrqrsrqsrqpp",
                ".pp.ppp..ppp.pp."));
        world();
        harvester();
    }

    /** One side of the cage around a spawner: the middle stays open. The same signs as below. */
    private static void harvester() throws Exception {
        int[] dark = {0x05090C, 0x081418, 0x0A1D23, 0x0F2A31, 0x123A42};
        Random random = new Random(11);
        String[] growth = {
                "#######++#######",
                "##o+####o####+##",
                "##+##..#+..##o##",
                "#+##....o...+###",
                "##o#.........##+",
                "###...........##",
                "+##............#",
                "#o#...........+#",
                "##............##",
                "##+..........#o#",
                "#o##.........+##",
                "##+#....#...###+",
                "####o..#+..#o+##",
                "#+######o##+####",
                "##o##+####o##+##",
                "################"};
        BufferedImage flesh = blank(), veins = blank();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                char c = growth[y].charAt(x);
                if (c == 0x2E) continue;
                flesh.setRGB(x, y, 0xFF000000 | (c == 0x23 ? dark[1 + random.nextInt(3)] : dark[4]));
                veins.setRGB(x, y, c == 0x6F ? 0xFFFFFFFF : c == 0x2B ? 0x90FFFFFF : 0x28FFFFFF);
            }
        }
        for (var part : java.util.Map.of("growth", flesh, "veins", veins).entrySet()) {
            File file = new File(ASSETS + "textures/entity/harvester/" + part.getKey() + ".png");
            file.getParentFile().mkdirs();
            ImageIO.write(part.getValue(), "png", file);
        }
    }

    private static void world() throws Exception {
        Random random = new Random(7);
        int[] dark = {0x05090C, 0x081418, 0x0A1D23, 0x0F2A31, 0x123A42};
        BufferedImage skin = blank(), bulb = blank();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int tone = 1 + random.nextInt(3);
                if (random.nextInt(11) == 0) tone = 4;
                skin.setRGB(x, y, 0xFF000000 | dark[tone]);
                int white = 0xE0 + random.nextInt(32);
                bulb.setRGB(x, y, 0xFF000000 | white << 16 | white << 8 | white);
            }
        }
        skin.setRGB(5, 3, 0xFF1A7885);
        skin.setRGB(12, 9, 0xFF1A7885);
        save(skin, "skin");
        save(bulb, "bulb");
        // Tendrils over the face. # flesh, + its lighter edge, o where it glows
        String[] roots = {
                "................",
                "..#........#....",
                "..+#......#+....",
                "...o#....#o.....",
                "....#+..#+...#..",
                ".#...######.#+..",
                ".+##+######+o...",
                "....o######.....",
                "....+######o#...",
                "...o#######.+##.",
                "..#+.######...#.",
                ".#...+#.#o......",
                ".....o#..#+.....",
                "....#+....o#....",
                "....#......#....",
                "................"};
        BufferedImage flesh = blank(), veins = blank();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                char c = roots[y].charAt(x);
                if (c == '.') continue;
                flesh.setRGB(x, y, 0xFF000000 | (c == '#' ? dark[1 + random.nextInt(2)] : dark[4]));
                boolean middle = x > 4 && x < 11 && y > 4 && y < 11;
                if (!middle) veins.setRGB(x, y, c == 'o' ? 0xFFFFFFFF : c == '+' ? 0x90FFFFFF : 0x30FFFFFF);
            }
        }
        save(flesh, "roots");
        save(veins, "veins");
    }

    private static BufferedImage blank() {
        return new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
    }

    private static void save(BufferedImage image, String name) throws Exception {
        File file = new File(ASSETS + "textures/entity/node/" + name + ".png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
    }

    private static void item(String name, String parent, BufferedImage image) throws Exception {
        ImageIO.write(image, "png", new File(ASSETS + "textures/item/" + name + ".png"));
        Files.writeString(Path.of(ASSETS + "models/item/" + name + ".json"),
                "{ \"parent\": \"minecraft:item/" + parent + "\", \"textures\": { \"layer0\": \"scultech:item/" + name + "\" } }\n");
        Files.writeString(Path.of(ASSETS + "items/" + name + ".json"), "{ \"model\": { \"type\": \"minecraft:model\", \"model\": \"scultech:item/" + name + "\" } }\n");
    }
}
