import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Textures and models of the sculk researcher. Not part of the mod. Run with: bash tools/research_art.sh */
public final class ResearcherArt {
    static final int W = 300, H = 232;
    /** The same places as in ResearcherScreen and ResearcherMenu. */
    static final int DISH_X = 94, DISH_Y = 20, DISH = 112, VIAL_X = 40, VIAL_Y = 20, INVENTORY_X = 69, INVENTORY_Y = 150, MODEL_W = 84, ABOUT_X = 186, ABOUT_W = 104;

    public static void main(String[] args) throws Exception {
        CradleArt.save(back(false), "gui/container/sculk_researcher");
        CradleArt.save(back(true), "gui/container/sculk_researcher_browse");
        CradleArt.save(cells(), "gui/container/sculk_researcher_cells");
        for (String state : new String[] {"", "_hover", "_off"}) CradleArt.save(CradleGuiArt.button(state, 76, 16), "gui/sprites/container/sculk_researcher_button" + state);
        for (String state : new String[] {"", "_hover", "_off"}) CradleArt.save(CradleGuiArt.button(state, 68, 16), "gui/sprites/container/sculk_researcher_choice" + state);
        for (String state : new String[] {"", "_hover", "_off", "_chosen"}) CradleArt.save(part(state), "gui/sprites/container/sculk_researcher_part" + state);
        CradleArt.save(sampleOutline(), "gui/sprites/container/incubation_cradle_sample");
        block();
        items();
    }

    // ---- the screen

    /** A bone button with a dark pit for the picture of a part. The chosen one is flesh. */
    static BufferedImage part(String state) {
        BufferedImage image = CradleGuiArt.button(state.equals("_chosen") ? "" : state, 76, 20);
        if (state.equals("_chosen")) for (int y = 1; y < 19; y++) for (int x = 1; x < 75; x++) image.setRGB(x, y, CradleArt.mix(0xFF1F7680, 0xFF124A52, y / 19.0 + (CradleArt.hash(x, y, 79) - 0.5) * 0.3));
        for (int y = 1; y < 19; y++) for (int x = 2; x < 20; x++) image.setRGB(x, y, x == 2 || y == 1 ? 0xFF020405 : x == 19 || y == 18 ? 0xFF2A5258 : 0xFF0D2329);
        return image;
    }

    /** @param browse with windows for a strand and its description instead of the dish */
    static BufferedImage back(boolean browse) {
        BufferedImage image = CradleArt.image(512, 256);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            double d = CradleGuiArt.edge(x, y, W, H);
            if (d < 0) continue;
            boolean light = x + y * W / H < W;
            image.setRGB(x, y, d < 1 ? 0xFF2A251B : d < 5 ? CradleGuiArt.bone(x, y, d < 2 ? light ? 0.92 : 0.5 : d < 4 ? 0.7 : light ? 0.42 : 0.62) : d < 6 ? 0xFF030607 : CradleGuiArt.flesh(x, y, 0.5));
        }
        for (int x = 14; x < W - 14; x += 9) {
            int length = 2 + (int) (CradleArt.hash(x, 0, 75) * 3);
            if (x < 98 || x > 202) CradleGuiArt.tooth(image, x, 5, length, 1);
            CradleGuiArt.tooth(image, x + 4, H - 6, length, -1);
        }
        int wide = browse ? MODEL_W : DISH;
        CradleGuiArt.hole(image, DISH_X, DISH_Y, wide, DISH, (x, y) -> {
            double r = Math.hypot(x - wide / 2.0, y - DISH / 2.0) / DISH * 1.5;
            return CradleArt.mix(browse ? 0xFF1D4F58 : 0xFF12333A, 0xFF060B0E, Math.clamp(r + (CradleArt.hash(x / 2, y / 2, 76) - 0.5) * 0.1, 0, 1));
        });
        if (browse) CradleGuiArt.hole(image, ABOUT_X, DISH_Y, ABOUT_W, DISH, (x, y) -> x == 0 || y == 0 ? 0xFF020405 : CradleArt.mix(0xFF0A171B, 0xFF0D1D22, CradleArt.hash(x, y, 78)));
        CradleGuiArt.slot(image, VIAL_X, VIAL_Y);
        for (int row = 0; row < 4; row++) for (int column = 0; column < 9; column++) CradleGuiArt.slot(image, INVENTORY_X + column * 18, INVENTORY_Y + row * 18 + (row == 3 ? 4 : 0));
        return image;
    }

    private static final Map<Character, Integer> COLOURS = Map.ofEntries(
            Map.entry('k', 0xFF05090C), Map.entry('d', 0xFF0C1C22), Map.entry('m', 0xFF1B3A40), Map.entry('l', 0xFF3E7C80), Map.entry('g', 0xFF29DFEB), Map.entry('G', 0xFFB8FBFF),
            Map.entry('1', 0xFF5B513F), Map.entry('2', 0xFF7E735A), Map.entry('3', 0xFFA3987B), Map.entry('4', 0xFFD8CEB2), Map.entry('5', 0xFFEEE7D2),
            Map.entry('r', 0xFF8E2F3A), Map.entry('R', 0xFFD9576A), Map.entry('a', 0xFF6B6B6B), Map.entry('b', 0xFFA8A8A8), Map.entry('c', 0xFFE8E8E8));

    /** 32 pictures of 16 x 16 in a row, in the order of the numbers in ResearcherScreen. */
    static BufferedImage cells() {
        BufferedImage image = CradleArt.image(32 * 16, 16);
        for (int i = 0; i < 2; i++) {
            int seed = i * 16;
            put(image, i, CradleArt.paint(16, 16, (x, y) -> {
                if (x == 0 || y == 0) return 0xFF0A171B;
                double fold = Math.abs(CradleArt.noise(x + seed, y, 4, 101 + seed) - 0.5) * 2;
                return x == 15 || y == 15 ? 0xFF1F464D : CradleArt.pick(CradleArt.FLESH, 0.72 - fold * 0.35 + (CradleArt.hash(x + seed, y, 102) - 0.5) * 0.12);
            }));
        }
        put(image, 2, CradleArt.paint(16, 16, (x, y) -> { // stone: deepslate that stands out of the skin
            boolean dark = x == 15 || y == 15 || x == 0 || y == 0;
            int g = dark ? 26 : x == 1 || y == 1 ? 104 : 62 + (int) (CradleArt.noise(x, y, 4, 103) * 26 + CradleArt.hash(x, y, 104) * 10);
            return 0xFF000000 | g << 16 | g << 8 | g + 6;
        }));
        String[][] rows = {{ // catalyst
                "................", "..3344444433....", "..34555555443...", ".345kkkkkk5432..", ".345kddddk5432..", ".45kdggggdk542..", ".45kdgGGgdk542..", ".45kdgGGgdk542..",
                ".45kdggggdk542..", ".345kddddk5432..", ".345kkkkkk5432..", "..34555555432...", "..2333333322....", "...22222222.....", "................", "................"}, { // hollow
                "kkkkkkkkkkkkkkkk", "kkkkkkkkkkkkkkkk", "kkdkkkkkkkkdkkkk", "kkkkkkkkkkkkkkkk", "kkkkkkkkkkkkkkkk", "kkkkkdkkkkkkkkkk", "kkkkkkkkkkkkkdkk", "kkkkkkkkkkkkkkkk",
                "kkkkkkkkkkkkkkkk", "kdkkkkkkkkkkkkkk", "kkkkkkkkdkkkkkkk", "kkkkkkkkkkkkkkkk", "kkkkkkkkkkkkkdkk", "kkkkdkkkkkkkkkkk", "kkkkkkkkkkkkkkkk", "kkkkkkkkkkkkkkkk"}, { // claw
                "................", "...5.....5....5.", "..54....54...54.", "..54....54...54.", ".544...544..544.", ".543...543..543.", ".543...543..543.", ".443..5443..443.",
                ".4433.4433.4432.", "..44334443443 2.", "..3444444444332.", "...34444444332..", "...2333333322...", "....22222222....", "................", "................"}, { // prey: a small skull
                "................", "................", "....4555554.....", "...455555543....", "...455555543....", "...4kk55kk43....", "...4kk55kk43....", "...455kk5543....",
                "...3455554 3....", "....4545454.....", "....3434343.....", "................", "................", "................", "................", "................"}, { // ear: feelers of a sensor
                "................", ".GG..........GG.", ".Gg..........gG.", "..gg........gg..", "..lg........gl..", "...lg......gl...", "...ll......ll...", "....ll....ll....",
                "....mll..llm....", ".....mllllm.....", "....33444433....", "...3kGgkkgGk2...", "...3kkkkkkkk2...", "...2222222222...", "................", "................"}, { // bell
                "................", "................", "......2332......", ".......44.......", ".....445543.....", "....44555443....", "....45554443....", "....45544443....",
                "...4455444433...", "...4554444433...", "..445544444333..", "..333333333322..", "......3kk2......", ".......33.......", "................", "................"}, { // host: a heart, grey
                "................", "................", "...aaa...aaa....", "..abbba.abbba...", ".abccbbabbbbba..", ".abcbbbbbbbbba..", ".abcbbkkkbbbba..", ".abbbkccckbbba..",
                "..abbkcckkbba...", "..aabbkkkbbaa...", "...aabbbbbaa....", "....aabbbaa.....", ".....aabaa......", "......aaa.......", "................", "................"}, { // corpse: ribs, grey
                "................", "................", ".......cb.......", "...ccccbbbbbb...", "..cb...cb...ba..", ".......cb.......", "..cccccbbbbbb...", "..b....cb....a..",
                ".......cb.......", "...ccccbbbbb....", "...b...cb...a...", ".......cb.......", "......cbba......", "......baaa......", "................", "................"}, { // bone
                "................", "................", "...55......55...", "..5554....5554..", "..5444....4443..", "...544444444 3..", "....45555444....", "....45554443....",
                "....44444433....", "....34444433....", "...4433333443...", "..4443....4432..", "..4433....3332..", "...33......22...", "................", "................"}, { // cyst
                "................", "................", ".....rrrrrr.....", "...rrRRRRRRrr...", "..rRRccRRRRRRr..", "..rRccRRRRRRRr..", ".rRRcRRRRrRRRRr.", ".rRRRRRRRRRRRRr.",
                ".rRRRRrRRRRRrRr.", ".rRRRRRRRRRRRRr.", "..rRRRRRRrRRRr..", "..rrRRRRRRRRrr..", "...rrrRRRRrrr...", ".....rrrrrr.....", "................", "................"}, { // throat, facing up
                ".......gg.......", "......gGGg......", ".....g.gg.g.....", "................", "..45........54..", "..4544444444 4..", "...4kkkkkkkk4...", "...43kdddkk34...",
                "...343kddk343...", "....343kk343....", "....m3433 4m....", "....mm3333mm....", "...mmdmmmmdmm...", "...mddmmmmddm...", "....mmmmmmmm....", "................"}};
        for (int i = 0; i < rows.length; i++) put(image, 3 + i, CradleArt.sprite(rows[i], COLOURS));
        BufferedImage throat = CradleArt.sprite(rows[rows.length - 1], COLOURS);
        for (int way = 1; way < 4; way++) {
            BufferedImage before = throat;
            throat = CradleArt.paint(16, 16, (x, y) -> before.getRGB(y, 15 - x)); // a quarter turn clockwise
            put(image, 13 + way, throat);
        }
        put(image, 17, CradleArt.paint(16, 16, (x, y) -> { // growth, white: threads over a veil
            double d = Math.abs(CradleArt.noise(x, y, 4, 105) - 0.5) + Math.abs(CradleArt.noise(x, y, 8, 106) - 0.5) * 0.4;
            return d < 0.07 ? 0xFFFFFFFF : d < 0.13 ? 0xD0FFFFFF : 0x78FFFFFF;
        }));
        put(image, 18, CradleArt.paint(16, 16, (x, y) -> { // scar
            boolean cut = Math.abs(x - y) < 2 || Math.abs(x + y - 15) < 2;
            return cut ? 0xF0D9576A : 0xB03A1118;
        }));
        // anchor: a bone ring that is open on one side, with an arrow that shows the way in; up, right, down, left
        BufferedImage anchor = CradleArt.sprite(new String[] {
                "................", "...GGGGGGGGGG...", "....GggggggG....", ".....GggggG.....", ".44...GggG...43.", ".454...GG...443.", ".4543......4432.", ".4543..rr..4432.",
                ".4543.rRRr.4432.", ".4543.rRRr.4432.", ".45443.rr.44332.", "..45444444443 2.", "...444444443 2..", "....33333332....", "................", "................"}, COLOURS);
        for (int way = 0; way < 4; way++) {
            put(image, 19 + way, anchor);
            BufferedImage before = anchor;
            anchor = CradleArt.paint(16, 16, (x, y) -> before.getRGB(y, 15 - x));
        }
        return image;
    }

    static void put(BufferedImage sheet, int index, BufferedImage picture) {
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) sheet.setRGB(index * 16 + x, y, picture.getRGB(x, y));
    }

    // ---- the block

    static CradleArt.Element box(double x0, double y0, double z0, double x1, double y1, double z1, String side, String end) {
        return CradleArt.box(x0, y0, z0, x1, y1, z1, side, end);
    }

    /** A dish on a leg of bone and sculk, with an eye on an arm over it. The screen side is north. */
    static List<CradleArt.Element> table() {
        List<CradleArt.Element> e = new ArrayList<>();
        e.add(box(2, 0, 2, 14, 2, 14, "rim", "rim"));
        e.add(box(4.5, 2, 4.5, 11.5, 9, 11.5, "flesh", "flesh"));
        e.addAll(CradleArt.around(box(3, 2, 3, 5, 9, 5, "bone", "rim")));
        for (int turn = 0; turn < 4; turn++) e.add(CradleArt.around(box(7, 2, 3.5, 9, 9, 5, "bone", "rim")).get(turn));
        e.add(box(0.5, 9, 0.5, 15.5, 12, 15.5, "rim", "flesh"));
        e.addAll(CradleArt.around(box(0, 11, 0, 14, 13.5, 2, "rim", "rim")));
        e.add(new CradleArt.Element(new double[] {2, 12, 2}, new double[] {14, 12.1, 14}, "dish", "dish", "up", null));
        e.add(box(6.5, 13.5, 14.1, 9.5, 19, 15.9, "bone", "rim"));
        e.add(box(7, 17.5, 7, 9, 18.9, 14.1, "bone", "rim"));
        e.add(box(6.5, 16, 6, 9.5, 19.1, 9, "flesh", "flesh"));
        e.add(box(7.25, 15.2, 6.75, 8.75, 16, 8.25, "eye", "eye"));
        return e;
    }

    static void block() throws Exception {
        CradleArt.noFlicker("table", table());
        for (boolean lit : new boolean[] {false, true}) {
            CradleArt.save(CradleArt.paint(16, 16, (x, y) -> {
                double r = Math.hypot(x - 7.5, y - 7.5), d = Math.abs(CradleArt.noise(x, y, 4, 111) - 0.5) + Math.abs(CradleArt.noise(x, y, 8, 112) - 0.5) * 0.35;
                if (r < 1.6) return lit ? 0xFFB8FBFF : 0xFF2A5258;
                if (lit && d < 0.09 && r < 7.5) return r < 5 ? 0xFF29DFEB : 0xFF1F8D96;
                if ((x + 1) % 4 == 0 || (y + 1) % 4 == 0) return 0xFF05090C;
                return CradleArt.pick(CradleArt.FLESH, 0.5 + (CradleArt.hash(x, y, 113) - 0.5) * 0.3);
            }), "block/sculk_researcher_dish" + (lit ? "_lit" : ""));
            int shine = lit ? 0xFFB8FBFF : 0xFF1F8D96;
            CradleArt.save(CradleArt.paint(16, 16, (x, y) -> CradleArt.hash(x, y, 114) > 0.8 ? 0xFF29DFEB : shine), "block/sculk_researcher_eye" + (lit ? "_lit" : ""));
            String end = lit ? "_lit" : "";
            StringBuilder model = new StringBuilder("{\n" + (lit ? "" : DISPLAY) + "  \"textures\": {\n    \"particle\": \"scultech:block/incubation_cradle_bone\",\n    \"bone\": \"scultech:block/incubation_cradle_bone\",\n"
                    + "    \"rim\": \"scultech:block/incubation_cradle_rim\",\n    \"flesh\": \"scultech:block/incubation_cradle_flesh\",\n    \"dish\": \"scultech:block/sculk_researcher_dish" + end
                    + "\",\n    \"eye\": \"scultech:block/sculk_researcher_eye" + end + "\"\n  },\n  \"elements\": [\n");
            List<CradleArt.Element> all = table();
            for (int i = 0; i < all.size(); i++) {
                String json = all.get(i).json();
                if (lit && (all.get(i).side().equals("dish") || all.get(i).side().equals("eye"))) json = json.replaceFirst("\\{ ", "{ \"light_emission\": 12, ");
                model.append(json).append(i < all.size() - 1 ? ",\n" : "\n");
            }
            CradleArt.write("models/block/sculk_researcher" + end + ".json", model.append("  ]\n}\n").toString());
        }
        StringBuilder variants = new StringBuilder("{\n  \"variants\": {\n");
        String[] facings = {"north", "east", "south", "west"};
        for (int i = 0; i < 8; i++) {
            variants.append("    \"facing=").append(facings[i / 2]).append(",lit=").append(i % 2 == 1).append("\": { \"model\": \"scultech:block/sculk_researcher").append(i % 2 == 1 ? "_lit" : "").append('"')
                    .append(i < 2 ? "" : ", \"y\": " + i / 2 * 90).append(i < 7 ? " },\n" : " }\n");
        }
        CradleArt.write("blockstates/sculk_researcher.json", variants.append("  }\n}\n").toString());
        CradleArt.write("items/sculk_researcher.json", "{ \"model\": { \"type\": \"minecraft:model\", \"model\": \"scultech:block/sculk_researcher\" } }\n");
    }

    private static final String DISPLAY = """
              "gui_light": "side",
              "display": {
                "gui": { "rotation": [30, 225, 0], "translation": [0, -0.6, 0], "scale": [0.58, 0.58, 0.58] },
                "ground": { "rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.25, 0.25, 0.25] },
                "fixed": { "rotation": [0, 180, 0], "translation": [0, -1, 0], "scale": [0.5, 0.5, 0.5] },
                "thirdperson_righthand": { "rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375] },
                "firstperson_righthand": { "rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.38, 0.38, 0.38] },
                "firstperson_lefthand": { "rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.38, 0.38, 0.38] }
              },
            """;

    // ---- the items

    private static final String[] VIAL = {
            "................", ".....12221......", ".....24431......", ".....23331......", "......gFh.......", ".....gF.Th......", ".....gF..h......", ".....gF..h......",
            ".....gF..h......", ".....gF..h......", ".....gF..h......", ".....gsssh......", ".....gssSh......", ".....gqssh......", "......ggh.......", "................"};
    /** A thread of DNA that turns twice on its way up, drawn into the vial. */
    private static final String[] HELIX = {
            "................", "................", "................", "................", "................", ".......G........", "......G.G.......", ".......G........",
            "......G.G.......", "......GGG.......", "......G.G.......", ".......G........", "......G.G.......", ".......G........", "................", "................"};

    static BufferedImage vial() {
        return CradleArt.sprite(VIAL, Map.ofEntries(Map.entry('1', 0xFF4A412F), Map.entry('2', 0xFFD8CEB2), Map.entry('3', 0xFFB0A586), Map.entry('4', 0xFFEEE7D2), Map.entry('g', 0xFF2F5C61),
                Map.entry('h', 0xFF6FA5A8), Map.entry('F', 0xFFEAFBFA), Map.entry('T', 0xFFA9D3D2), Map.entry('s', 0xFF0F4C58), Map.entry('S', 0xFF1A7885), Map.entry('q', 0xFF0A303A)));
    }

    static BufferedImage sampleOutline() {
        BufferedImage vial = vial(), helix = CradleArt.sprite(HELIX, Map.of('G', -1));
        return CradleArt.paint(16, 16, (x, y) -> {
            if (helix.getRGB(x, y) != 0) return 0xFFFFFFFF;
            if (vial.getRGB(x, y) == 0) return 0;
            boolean edge = false;
            for (int[] d : new int[][] {{0, 1}, {1, 0}, {0, -1}, {-1, 0}}) edge |= vial.getRGB(x + d[0], y + d[1]) == 0;
            return edge ? 0xC0FFFFFF : 0;
        });
    }

    static void items() throws Exception {
        CradleArt.save(vial(), "item/gene_vial");
        CradleArt.save(CradleArt.sprite(HELIX, Map.of('G', 0xFFFFFFFF)), "item/gene_vial_helix");
        // While research is going on the lower half of the thread is there.
        String[] half = HELIX.clone();
        for (int i = 0; i < 10; i++) half[i] = ".".repeat(16);
        CradleArt.save(CradleArt.sprite(half, Map.of('G', 0xFFFFFFFF)), "item/gene_vial_helix_half");
        model("gene_vial", null);
        model("gene_vial_begun", "gene_vial_helix_half");
        model("dna_sample", "gene_vial_helix");
        CradleArt.write("items/gene_vial.json", "{\n  \"model\": {\n    \"type\": \"minecraft:condition\", \"property\": \"minecraft:has_component\", \"component\": \"scultech:research\",\n"
                + "    \"on_false\": { \"type\": \"minecraft:model\", \"model\": \"scultech:item/gene_vial\" },\n    \"on_true\": " + tinted("gene_vial_begun", 0x29DFEB) + "\n  }\n}\n");
        CradleArt.write("items/dna_sample.json", "{\n  \"model\": {\n    \"type\": \"minecraft:select\", \"property\": \"minecraft:component\", \"component\": \"scultech:strand\",\n    \"cases\": [\n"
                + "      { \"when\": \"reaver\", \"model\": " + tinted("dna_sample", 0xFF8A1F) + " },\n      { \"when\": \"stalker\", \"model\": " + tinted("dna_sample", 0x29DFEB) + " },\n"
                + "      { \"when\": \"grappler\", \"model\": " + tinted("dna_sample", 0xFF6FA0) + " },\n"
                + "      { \"when\": \"howler\", \"model\": " + tinted("dna_sample", 0xB06CFF) + " },\n      { \"when\": \"brood\", \"model\": " + tinted("dna_sample", 0x9BE03C) + " }\n    ],\n"
                + "    \"fallback\": " + tinted("dna_sample", 0xFFFFFF) + "\n  }\n}\n");
    }

    static void model(String id, String second) throws Exception {
        CradleArt.write("models/item/" + id + ".json", "{ \"parent\": \"minecraft:item/generated\", \"textures\": { \"layer0\": \"scultech:item/gene_vial\"" + (second == null ? "" : ", \"layer1\": \"scultech:item/" + second + "\"") + " } }\n");
    }

    static String tinted(String model, int colour) {
        return "{ \"type\": \"minecraft:model\", \"model\": \"scultech:item/" + model + "\", \"tints\": [ { \"type\": \"minecraft:constant\", \"value\": -1 }, { \"type\": \"minecraft:constant\", \"value\": "
                + colour + " } ] }";
    }

    private ResearcherArt() {}
}
