/** The fluid: dark teal with slow bright threads. Both films close, both tile. Run with: bash tools/ichor_art.sh */
public final class IchorArt {
    static final int[] TEAL = {0x072A31, 0x0A3A43, 0x0D4C57, 0x11626E, 0x1A93A0, 0x29DFEB, 0x8CF6FB};
    static final int ALPHA = 0xEB000000, STILL = 32, FLOW = 16;

    public static void main(String[] args) throws Exception {
        CradleArt.save(CradleArt.paint(16, 16 * STILL, (x, y) -> still(x, y % 16, y / 16)), "block/ichor_still");
        // Vanilla uses 16 of these 32 pixels on the sides and turns the middle on top.
        CradleArt.save(CradleArt.paint(32, 32 * FLOW, (x, y) -> flow(x % 16, Math.floorMod(y % 32 - y / 32, 16))), "block/ichor_flow");
        CradleArt.write("textures/block/ichor_still.png.mcmeta", "{ \"animation\": { \"frametime\": 4, \"interpolate\": true } }\n");
        CradleArt.write("textures/block/ichor_flow.png.mcmeta", "{ \"animation\": { \"frametime\": 4 } }\n");
    }

    /** Two layers of noise that go round in small circles against each other; where they meet runs a thread. */
    static int still(int x, int y, int frame) {
        double turn = 2 * Math.PI * frame / STILL, dx = 2.5 * Math.cos(turn), dy = 2.5 * Math.sin(turn);
        double a = CradleArt.noise(x + dx, y + dy, 8, 501), b = CradleArt.noise(x - dx, y - dy, 4, 502);
        return shade(a, b);
    }

    static int flow(int x, int y) {
        return shade(CradleArt.noise(x * 2, y, 8, 501), CradleArt.noise(x, y, 4, 502));
    }

    static int shade(double a, double b) {
        double thread = 1 - Math.min(1, Math.abs(a - b) * 7), body = a * 0.6 + b * 0.4;
        int tone = body > 0.66 ? 3 : body > 0.5 ? 2 : body > 0.34 ? 1 : 0;
        if (thread > 0.55) tone += thread > 0.85 ? 2 : 1;
        if (thread > 0.9 && body > 0.62) tone = 6;
        return ALPHA | TEAL[Math.min(tone, 6)];
    }
}
