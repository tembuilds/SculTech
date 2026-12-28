package dev.scultech.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Lettering of the instruments, 3 x 5 pixels a letter. Texts it has no letters for are written in the normal font, small. */
public final class Tiny {
    private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789%.,:/-+^ ";
    // Five rows of three bits each, top row first.
    private static final int[] GLYPHS = {
            0b010101111101101, 0b110101110101110, 0b011100100100011, 0b110101101101110, 0b111100110100111, 0b111100110100100, 0b011100101101011,
            0b101101111101101, 0b111010010010111, 0b001001001101010, 0b101101110101101, 0b100100100100111, 0b101111111101101, 0b110101101101101,
            0b010101101101010, 0b110101110100100, 0b010101101110011, 0b110101110101101, 0b011100010001110, 0b111010010010010, 0b101101101101111,
            0b101101101101010, 0b101101111111101, 0b101101010101101, 0b101101010010010, 0b111001010100111,
            0b111101101101111, 0b010110010010111, 0b111001111100111, 0b111001011001111, 0b101101111001001, 0b111100111001111, 0b111100111101111,
            0b111001010010010, 0b111101111101111, 0b111101111001111,
            0b101001010100101, 0b000000000000010, 0b000000000010100, 0b000010000010000, 0b001001010100100, 0b000000111000000, 0b000010111010000,
            0b010111010010010, 0};

    private Tiny() {}

    public static int width(String text) {
        String upper = text.toUpperCase(java.util.Locale.ROOT);
        return known(upper) ? Math.max(0, upper.length() * 4 - 1) : Math.round(Minecraft.getInstance().font.width(text) * 0.6F);
    }

    public static void draw(GuiGraphicsExtractor graphics, String text, int x, int y, int colour) {
        String upper = text.toUpperCase(java.util.Locale.ROOT);
        if (!known(upper)) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, y);
            graphics.pose().scale(0.6F, 0.6F);
            graphics.text(Minecraft.getInstance().font, text, 0, 0, colour, false);
            graphics.pose().popMatrix();
            return;
        }
        for (int i = 0; i < upper.length(); i++, x += 4) {
            int glyph = GLYPHS[LETTERS.indexOf(upper.charAt(i))];
            for (int row = 0; row < 5; row++) {
                int bits = glyph >> (4 - row) * 3 & 7;
                for (int from = 0; from < 3; from++) {
                    if ((bits & 4 >> from) == 0) continue;
                    int to = from + 1;
                    while (to < 3 && (bits & 4 >> to) != 0) to++;
                    graphics.fill(x + from, y + row, x + to, y + row + 1, colour);
                    from = to;
                }
            }
        }
    }

    private static boolean known(String upper) {
        for (int i = 0; i < upper.length(); i++) if (LETTERS.indexOf(upper.charAt(i)) < 0) return false;
        return true;
    }
}
