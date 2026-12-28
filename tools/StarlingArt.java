import dev.scultech.client.render.starling.StarlingShape;
import dev.scultech.client.render.starling.StarlingShape.Material;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import javax.imageio.ImageIO;

/** Paints the Starling from the table its model is built from, and its icons. Not part of the mod. Run with: bash tools/starling_art.sh */
public final class StarlingArt {
    /** Texture pixels per model pixel. */
    static final int S = 2;
    static final File ASSETS = new File("src/main/resources/assets/scultech"), OUT = new File(ASSETS, "textures");

    static final int[] SHELL = {0x7B758C, 0x9D97AD, 0xBCB7C9, 0xD3CFDD, 0xE6E3EC, 0xFAF8FC};
    static final int[] FRAME = {0x15151B, 0x20202A, 0x2C2C38, 0x3A3A48, 0x4C4C5C, 0x686879};
    static final int[] DARK = {0x08080C, 0x0D0D13, 0x13131B, 0x1A1A24, 0x242431, 0x343445};
    static final int[] LIGHT_OFF = {0x241A3A, 0x35265A, 0x4A3680};
    static final int[] LIGHT = {0x8A5CF0, 0xB79CFF, 0xE9DDFF};
    static final int[] PAINT = {0x868686, 0xA8A8A8, 0xC2C2C2, 0xD8D8D8, 0xECECEC, 0xFFFFFF};

    public static void main(String[] args) throws Exception {
        suit();
        flame();
        icons();
    }

/** Four tiles of 16 pixels, grey, the game gives them their colour: core, bright, torn (with holes), dim. As Flames counts them. */
static void flame() throws Exception {
    BufferedImage image = new BufferedImage(64, 16, BufferedImage.TYPE_INT_ARGB);
    java.util.Random random = new java.util.Random(7);
    int[] grey = {0xFFFFFF, 0xEDEDED, 0xD6D6D6, 0xBFBFBF};
    for (int tile = 0; tile < 4; tile++) {
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dice = random.nextDouble();
                if (tile == 2 && dice < 0.42) continue;
                int shade = tile == 0 ? dice < 0.85 ? 0 : 1 : dice < 0.45 ? 0 : dice < 0.8 ? 1 : tile == 1 ? 1 : dice < 0.93 ? 2 : 3;
                image.setRGB(tile * 16 + x, y, 0xFF000000 | grey[shade]);
            }
        }
    }
    save(image, "entity/starling/flame");
}

static BufferedImage image(int size) {
        return new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    }

    static void save(BufferedImage image, String name) throws Exception {
        File file = new File(OUT, name + ".png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println(file);
    }

    static int pick(int[] palette, double value) {
        return 0xFF000000 | palette[Math.clamp((int) Math.floor(value * palette.length), 0, palette.length - 1)];
    }

    // ---- the suit ----

    static BufferedImage base = image(StarlingShape.TEXTURE_SIZE * S), glow = image(base.getWidth()), seam = image(base.getWidth()), paint = image(base.getWidth()),
            trim = image(base.getWidth()), lamp = image(base.getWidth()), wire = image(base.getWidth()), flash = image(base.getWidth());

    static void suit() throws Exception {
        for (StarlingShape.Box b : java.util.stream.Stream.concat(StarlingShape.BOXES.stream(), StarlingShape.FIN.stream()).toList()) {
            int u = b.u(), v = b.v(), w = b.w(), h = b.h(), d = b.d();
            // x, y, width, height, and what it is: 1 top, -1 underside, 0 front or back, 2 side
            int[][] faces = {{u + d, v, w, d, 1}, {u + d + w, v, w, d, -1}, {u, v + d, d, h, 2}, {u + d, v + d, w, h, 0}, {u + d + w, v + d, d, h, 2}, {u + 2 * d + w, v + d, w, h, 0}};
            for (int[] f : faces) face(b.material(), f[0] * S, f[1] * S, f[2] * S, f[3] * S, f[4], w == 1 && h >= 4 && d >= 2 && b.tilt() != null);
        }
        save(base, "entity/starling/suit");
        save(glow, "entity/starling/suit_glow");
        save(seam, "entity/starling/suit_seam");
        save(paint, "entity/starling/suit_paint");
        save(trim, "entity/starling/suit_trim");
        save(lamp, "entity/starling/suit_lamp");
        save(wire, "entity/starling/suit_wire");
        save(flash, "entity/starling/suit_flash");
    }

    /** Smooth where the Rivet is hammered: no noise and no rivets, only light from above, a bright upper edge and one fine joint on a large shell. */
    static void face(Material material, int x0, int y0, int w, int h, int side, boolean feather) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean top = y == 0, left = x == 0, bottom = y == h - 1, right = x == w - 1, edge = top || left || bottom || right;
                double down = (y + 0.5) / h, value;
                int colour;
                int px = x0 + x, py = y0 + y;
                if (material == Material.GLOW) {
                    colour = pick(LIGHT_OFF, edge && w > 2 && h > 2 ? 0.4 : 0.9);
                    glow.setRGB(px, py, pick(LIGHT, edge && w > 2 && h > 2 ? 0.4 : 0.9));
                    lamp.setRGB(px, py, pick(PAINT, edge && w > 2 && h > 2 ? 0.55 : 0.95));
                } else {
                    if (material == Material.SHELL) {
                        value = 0.80 - 0.34 * down + (side == 1 ? 0.12 : side == -1 ? -0.3 : side == 2 ? -0.08 : 0);
                        if (w > 3 && h > 3) {
                            if (top) value = 0.95;
                            else if (bottom) value = 0.2;
                            else if (right) value -= 0.15;
                            if (!feather && side != 1 && w >= 14 && h >= 10 && y == h - 3 && x > 0 && x < w - 1) value = 0.1; // the joint
                        }
                        if (feather && side == 2 && y > 1 && x == w / 2) value -= 0.3; // the quill
                    } else {
                        value = 0.52 - 0.26 * down + 0.1 * (side == 2 ? -1 : side);
                        if (w > 3 && h > 3) {
                            if (top) value = 0.75;
                            else if (bottom) value = 0.05;
                        }
                        // Ribs across the tall parts of the frame: they bend.
                        if (material == Material.FRAME && !feather && h >= 10 && side != 1 && side != -1) value = y % 4 == 3 ? 0.02 : y % 4 == 0 ? value + 0.2 : value;
                    }
                    colour = pick(material == Material.SHELL ? SHELL : material == Material.FRAME ? FRAME : DARK, value);
                    if (material == Material.SHELL) paint.setRGB(px, py, pick(PAINT, value));
                    if (material == Material.FRAME) trim.setRGB(px, py, pick(PAINT, value));
                }
                base.setRGB(px, py, colour);
                flash.setRGB(px, py, -1);
                if (edge) {
                    seam.setRGB(px, py, 0xFFCDB8FF);
                    wire.setRGB(px, py, -1);
                }
            }
        }
    }

    // ---- icons ----

    static final String[] SUIT = {
            ".......oo.......",
            "......oSSo......",
            "o....oSSsso....o",
            "So...ogoogo...os",
            "SSo..oSooso..oss",
            "oSSo.ooffoo.osso",
            ".oSSoSSffssosso.",
            "..oSofSSssfoso..",
            "...ofogSsgofo...",
            "...oSofffFoso...",
            "...oSo.ff.oso...",
            "...ogoSoosogo...",
            "....oSSoosso....",
            "....ofFoofFo....",
            "....oSgoogso....",
            "....SSSoosss...."};

    static int section(int x, int y) {
        if (y <= 4 && x >= 5 && x <= 10) return 4;
        if (y <= 11 && (x <= 4 || x >= 11 || y >= 8 && (x == 5 || x == 10))) return 3;
        return y <= 10 ? 2 : 1;
    }

    static int colour(char c) {
        return 0xFF000000 | switch (c) {
            case 'o' -> FRAME[0];
            case 'f' -> FRAME[2];
            case 'F' -> FRAME[4];
            case 's' -> SHELL[2];
            case 'S' -> SHELL[4];
            default -> LIGHT[1];
        };
    }

    /** A star held by a broken ring. */
    static BufferedImage core() {
        BufferedImage icon = image(16);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = Math.abs(x - 7.5), dy = Math.abs(y - 7.5), star = Math.sqrt(dx) + Math.sqrt(dy), far = Math.hypot(dx, dy);
                if (star < 1.9) icon.setRGB(x, y, 0xFFFBF7FF);
                else if (star < 2.5) icon.setRGB(x, y, 0xFF000000 | LIGHT[2]);
                else if (star < 3.05) icon.setRGB(x, y, 0xFF000000 | LIGHT[1]);
                else if (star < 3.4 && far > 2) icon.setRGB(x, y, 0xFF000000 | LIGHT[0]);
                else if (far > 4 && far < 6.8 && dx > 1.6 && dy > 1.6) icon.setRGB(x, y, far > 5.9 || far < 4.7 ? 0xFF000000 | FRAME[0] : 0xFF000000 | (x + y < 15 ? SHELL[4] : SHELL[1]));
            }
        }
        return icon;
    }

    static void icons() throws Exception {
        save(core(), "item/starling_suit_0");
        model("starling_suit_0", "\"layer0\": \"scultech:item/starling_suit_0\"");
        for (int built = 1; built <= 4; built++) {
            BufferedImage icon = image(16), paint = image(16), trim = image(16), lamp = image(16);
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    char c = SUIT[y].charAt(x);
                    if (c == '.') continue;
                    boolean there = section(x, y) <= built;
                    // What is missing is a drawing: only its outline.
                    if (there) icon.setRGB(x, y, colour(c));
                    else if (c == 'o') icon.setRGB(x, y, 0xFF7462A8);
                    if (!there) continue;
                    switch (c) {
                        case 's', 'S' -> paint.setRGB(x, y, c == 'S' ? 0xFFECECEC : 0xFFC0C0C0);
                        case 'g' -> lamp.setRGB(x, y, -1);
                        default -> trim.setRGB(x, y, c == 'F' ? 0xFFECECEC : c == 'f' ? 0xFFB0B0B0 : 0xFF484848); // the outline stays dark
                    }
                }
            }
            String name = "starling_suit_" + built;
            save(icon, "item/" + name);
            save(paint, "item/" + name + "_paint");
            save(trim, "item/" + name + "_trim");
            save(lamp, "item/" + name + "_lamp");
            model(name, "\"layer0\": \"scultech:item/%1$s\", \"layer1\": \"scultech:item/%1$s_paint\", \"layer2\": \"scultech:item/%1$s_trim\", \"layer3\": \"scultech:item/%1$s_lamp\"".formatted(name));
        }
        definition();
    }

    static void model(String name, String layers) throws Exception {
        Files.writeString(new File(ASSETS, "models/item/" + name + ".json").toPath(), "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": {" + layers + "}\n}\n");
    }

    /** From how many of the eight sections on which picture is shown: legs, chest and back, arms, all of it. */
    static final int[] FROM = {1, 4, 6, 8};

    static void definition() throws Exception {
        StringBuilder json = new StringBuilder("""
                {
                  "model": {
                    "type": "minecraft:range_dispatch",
                    "property": "scultech:suit_sections",
                    "fallback": {"type": "minecraft:model", "model": "scultech:item/starling_suit_0"},
                    "entries": [
                """);
        for (int i = 1; i <= FROM.length; i++) {
            json.append("""
                          {"threshold": %d, "model": {"type": "minecraft:model", "model": "scultech:item/starling_suit_%2$d",
                            "tints": [{"type": "minecraft:constant", "value": -1}, {"type": "scultech:paint", "channel": "primary", "built": "#F9F6FF"},
                              {"type": "scultech:paint", "channel": "secondary", "built": "#525263"}, {"type": "scultech:paint", "channel": "glow", "built": "#B79CFF"}]}}%3$s
                    """.formatted(FROM[i - 1], i, i < FROM.length ? "," : ""));
        }
        Files.writeString(new File(ASSETS, "items/starling_suit.json").toPath(), json + "    ]\n  }\n}\n");
    }
}
