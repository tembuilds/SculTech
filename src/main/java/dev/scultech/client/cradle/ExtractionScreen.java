package dev.scultech.client.cradle;

import com.mojang.blaze3d.platform.InputConstants;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.gui.BoneButton;
import dev.scultech.cradle.ExtractionPayloads.Cut;
import dev.scultech.cradle.ExtractionPayloads.End;
import dev.scultech.cradle.ExtractionPayloads.Offer;
import dev.scultech.cradle.ExtractionPayloads.Outcome;
import dev.scultech.cradle.ExtractionPayloads.Round;
import dev.scultech.form.Genome;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/** Cutting a spawner loose: first the warning, then the ring: a vein of sculk, a pulse that runs along it, and the node it has to be stopped on. Shows at once what a cut did, but only the server decides. */
public final class ExtractionScreen extends Screen {
    // The same places as in tools/ExtractionArt.java.
    private static final int W = 196, H = 208, MIDDLE_X = 98, MIDDLE_Y = 110, RING_IN = 60, RING_OUT = 71, ICON = 33, ICON_X = 2 * W + 4;
    /** So far in and out the light around the ring is drawn, and the way of the vein in the middle between. */
    private static final int NEAR = RING_IN - 3, FAR = RING_OUT + 3;
    private static final float VEIN = 65.5F;
    private static final int BONE = 0xFFD8CEB2, WARNING = 0xFFE0826A, RIGHT = 0xFF9BFF2E, GLOW = 0xFF000000 | Genome.DEFAULT_COLOUR, ROOT = 0xFF0C1C22, SKIN = 0xFF1F5660, DARK = 0xFF05090C;
    /** Of the pulse: warm and pale, so that nobody takes it for the node. */
    private static final int SPARK = 0xFFFFF0B8;
    private static final Identifier BACK = SculTech.id("textures/gui/container/spawner_extraction.png"), BUTTON = SculTech.id("container/incubation_cradle_wide");
    /** ms the end stays in sight. */
    private static final int REST = 1_100;

    private final Offer offer;
    private BoneButton start, cancel;
    private int left, top;
    private boolean asked;
    private @Nullable Round round;
    private long since;
    /** Where the pulse was stopped, in ms. -1 = it runs. */
    private int stopped = -1;
    private @Nullable Outcome outcome;
    private long flash;
    private boolean hit;
    /** The round the last cut belongs to, and where the pulse was: it stays in sight a little longer than the round. */
    private @Nullable Round judged;
    private float judgedAt;

    public ExtractionScreen(Offer offer) {
        super(text("title"));
        this.offer = offer;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.scultech.extraction." + key, args);
    }

    static void handlers(RegisterClientPayloadHandlersEvent event) {
        event.register(Offer.TYPE, (offer, context) -> Minecraft.getInstance().gui.setScreen(new ExtractionScreen(offer)));
        event.register(Round.TYPE, (round, context) -> {
            if (Minecraft.getInstance().gui.screen() instanceof ExtractionScreen screen) screen.next(round);
        });
        event.register(End.TYPE, (end, context) -> {
            if (Minecraft.getInstance().gui.screen() instanceof ExtractionScreen screen) screen.end(end.outcome());
        });
    }

    public @Nullable Round round() {
        return round;
    }

    /** For picture tests: the pulse is well inside the node. */
    public boolean onLight() {
        return running() && now() >= 0 && round.hits(now()) && round.hits(now() + 50) && round.hits(now() - 40);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        start = addWidget(new BoneButton(left + 22, top + 176, 72, 16, BUTTON, text("start"), this::begin));
        cancel = addWidget(new BoneButton(left + 102, top + 176, 72, 16, BUTTON, text("cancel"), this::onClose));
        start.glow = cancel.glow = GLOW;
        buttons();
    }

    private void buttons() {
        start.set(round == null, !asked, null);
        cancel.set(round == null, !asked, null);
    }

    /** Also for picture tests. */
    public void begin() {
        asked = true;
        buttons();
        ClientPacketDistributor.sendToServer(new Cut(Cut.BEGIN, 0));
    }

    private void next(Round next) {
        round = next;
        since = Util.getMillis();
        stopped = -1;
        buttons();
        setFocused(null);
    }

    private void end(Outcome end) {
        if (end == Outcome.OVER) {
            minecraft.gui.setScreen(null);
            return;
        }
        outcome = end;
        since = Util.getMillis();
        if (stopped < 0) stopped = 0;
        if (end == Outcome.WON) sound(SoundEvents.SCULK_CATALYST_BLOOM, 1.2F, 1F);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        minecraft.player.playSound(sound, volume, pitch);
    }

    /** ms since the pulse started. Below 0 it still waits. */
    private float now() {
        return Util.getMillis() - since - round.lead();
    }

    private boolean running() {
        return round != null && outcome == null && stopped < 0;
    }

    private void cut() {
        if (running() && now() >= 0) stop((int) now());
    }

    /** Whole ms, the very number the server gets: else it could see a miss where the player saw a hit. */
    private void stop(int at) {
        stopped = Math.min(at, round.limit());
        hit = at <= round.limit() && round.hits(at);
        flash = Util.getMillis();
        judged = round;
        judgedAt = round.angle(stopped);
        if (hit) {
            sound(SoundEvents.SCULK_BLOCK_CHARGE, 1F, 0.9F + round.cut() * 0.1F);
            sound(SoundEvents.SLIME_SQUISH, 0.8F, 1.1F + round.cut() * 0.1F); // the root snaps
        } else {
            sound(SoundEvents.SCULK_CLICKING_STOP, 1F, 0.6F);
            sound(SoundEvents.SLIME_SQUISH, 0.7F, 0.5F);
        }
        ClientPacketDistributor.sendToServer(new Cut(round.number(), at > round.limit() ? round.limit() + 1 : at));
    }

    @Override
    public void tick() {
        if (running() && now() > round.limit()) stop((int) now());
        if (outcome != null && Util.getMillis() - since > REST) minecraft.gui.setScreen(null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (round == null) return super.mouseClicked(event, doubleClick);
        if (event.isLeftMouse()) cut();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (round != null && (event.key() == InputConstants.KEY_SPACE || event.key() == InputConstants.KEY_RETURN)) {
            cut();
            return true;
        }
        return super.keyPressed(event);
    }

    /** Only for leaving on purpose. When the game closes the screen itself, the server knows better what that means. */
    @Override
    public void onClose() {
        if (outcome == null) ClientPacketDistributor.sendToServer(new Cut(Cut.LEAVE, 0));
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    // ---- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, BACK, left, top, round == null ? W : 0, 0, W, H, 512, 256);
        graphics.text(font, title, left + (W - font.width(title)) / 2, top + 11, BONE, true);
        if (round == null) warning(graphics);
        else ring(graphics);
    }

    private void warning(GuiGraphicsExtractor graphics) {
        icon(graphics, left + MIDDLE_X, top + 48, false);
        int y = top + 72;
        for (Component part : new Component[] {text("how", offer.roots()).copy().withColor(BONE), text("misses", offer.misses()).copy().withColor(GLOW), text("warning").copy().withColor(WARNING)}) {
            for (var line : font.split(part, W - 44)) {
                graphics.text(font, line, left + (W - font.width(line)) / 2, y, -1, true);
                y += 10;
            }
            y += 5;
        }
        start.draw(graphics);
        cancel.draw(graphics);
    }

    private static boolean calm() {
        return ModConfig.CLIENT_SPEC.isLoaded() && ModConfig.CLIENT.lessFlashing.getAsBoolean();
    }

    /** Only ever whole pixels, or it would be blurred at some sizes of the screen. */
    private static void icon(GuiGraphicsExtractor graphics, int middleX, int middleY, boolean lit) {
        graphics.blit(GuiPipeline.TEXTURED, BACK, middleX - ICON / 2, middleY - ICON / 2, ICON_X, lit ? ICON : 0, ICON, ICON, 512, 256);
    }

    private void ring(GuiGraphicsExtractor graphics) {
        long time = Util.getMillis();
        float at = stopped >= 0 ? stopped : Math.max(0F, now()), fresh = Math.clamp(1F - (time - flash) / 450F, 0F, 1F);
        boolean stood = stopped >= 0, echo = !stood && round.number() > 0 && now() < 0; // the last cut stays in sight until the pulse runs again
        int x = left + MIDDLE_X, y = top + MIDDLE_Y;
        for (int i = 0; i < round.roots(); i++) {
            boolean cutNow = stood && hit && i == round.cut(), gone = i < round.cut() || cutNow || outcome == Outcome.WON;
            root(graphics, i, x, y, !gone ? 1F : i == round.cut() || echo && hit && i == round.cut() - 1 || outcome == Outcome.WON ? Math.max(0.16F, fresh) : 0.16F, time);
        }
        light(graphics, x, y, round.angle(at), fresh, time);
        if (judged != null && fresh > 0F) splinters(graphics, x, y, 1F - fresh);

        float shake = (stood || echo) && !hit && !calm() ? fresh * 3F : 0F, size = outcome == null ? 1F : Math.clamp((time - since) / 500F, 0F, 1F);
        if (outcome != Outcome.LOST) {
            icon(graphics, x + Math.round(Mth.sin(time * 0.09F) * shake), y, outcome == Outcome.WON || (stood || echo) && hit && fresh > 0.3F);
            // Loose at last: a ring of light runs away from it.
            if (outcome == Outcome.WON && size < 1F) for (int i = 0; i < 40; i++) {
                float way = i * Mth.TWO_PI / 40F, far = 20F + size * 34F;
                int px = x + Math.round(Mth.cos(way) * far), py = y + Math.round(Mth.sin(way) * far);
                graphics.fill(px, py, px + 2, py + 2, ARGB.color(1F - size, i % 2 == 0 ? RIGHT : GLOW));
            }
        } else for (int i = 0; i < 26; i++) {
            // It bursts, and the sculk swallows the pieces.
            float way = i * 2.4F, far = 4F + (i * 7 % 11) * size * 4F;
            int px = x + Math.round(Mth.cos(way) * far), py = y + Math.round(Mth.sin(way) * far), wide = Math.max(0, Math.round((2 + i % 3) * (1F - size * 0.8F)));
            graphics.fill(px, py, px + wide, py + wide, i % 4 == 0 ? GLOW : 0xFF2B3A44);
        }

        Component status = outcome != null ? text(outcome == Outcome.WON ? "won" : "lost") : stood || echo ? text(hit ? "hit" : "miss") : now() < 0 && round.number() == 0 ? text("ready") : text("press");
        int colour = outcome == Outcome.WON || outcome == null && (stood || echo) && hit ? RIGHT : outcome == Outcome.LOST || stood || echo ? WARNING : ARGB.srgbLerp(0.35F, GLOW, -1);
        graphics.text(font, status, left + (W - font.width(status)) / 2, top + 25, colour, true);
        int misses = round.misses() + (stood && !hit ? 1 : 0), lives = round.allowed() + 1;
        Component roots = text("roots", Math.min(round.roots(), round.cut() + (stood && hit ? 1 : 0)), round.roots());
        graphics.text(font, roots, left + 14, top + 189, BONE, true);
        for (int i = 0; i < lives; i++) heart(graphics, left + W - 14 - (lives - i) * 10, top + 189, i < lives - misses);
    }

    /** From the rim to the spawner, or only as far as {@code part}. */
    private void root(GuiGraphicsExtractor graphics, int number, int x, int y, float part, long time) {
        float turn = Mth.TWO_PI * (number + 0.5F) / round.roots() - Mth.HALF_PI, cos = Mth.cos(turn), sin = Mth.sin(turn);
        int length = RING_IN - 12, end = Math.round(length * part);
        for (int pass = 0; pass < 3; pass++) for (int i = 0; i < end; i++) {
            float along = i / (float) length, bend = Mth.sin(along * 7F + number * 1.9F + time * 0.0012F) * 4F * Mth.sin(along * Mth.PI), out = RING_IN - i;
            int px = x + Math.round(cos * out - sin * bend), py = y + Math.round(sin * out + cos * bend), wide = (int) Mth.lerp(part < 1F ? along / Math.max(0.1F, part) : along, 7F, 4F);
            if (pass == 0) graphics.fill(px - wide / 2 - 1, py - wide / 2 - 1, px - wide / 2 + wide + 1, py - wide / 2 + wide + 1, 0xFF05090C);
            else if (pass == 1) graphics.fill(px - wide / 2, py - wide / 2, px - wide / 2 + wide, py - wide / 2 + wide, (i & 7) < 4 ? SKIN : 0xFF184650);
            // A pulse that runs to the spawner.
            else if ((i & 3) == 0) graphics.fill(px, py, px + 2, py + 2, ARGB.srgbLerp(Math.clamp(1F - Math.abs(((time * 0.0009F + number * 0.3F) % 1F) - along) * 6F, 0F, 1F), 0xFF2A7F8A, 0xFFB8FBFF));
        }
    }

    /** How far from the middle the vein runs. The same as in tools/ExtractionArt.java. */
    private static float vein(float degrees) {
        float a = degrees * Mth.DEG_TO_RAD;
        return VEIN + 1.5F * Mth.sin(5F * a + 0.7F) + 0.8F * Mth.sin(11F * a);
    }

    /** One pixel around the ring. Degrees clockwise from the top, far: from the middle, off: from the vein. */
    private record Spot(int x, int y, float degrees, float far, float off) {}

    /** Row by row, from left to right. */
    private static final List<Spot> SPOTS = spots();

    private static List<Spot> spots() {
        List<Spot> spots = new ArrayList<>();
        for (int y = -FAR; y <= FAR; y++) for (int x = -FAR; x <= FAR; x++) {
            float far = Mth.sqrt(x * x + y * y), degrees = (float) Math.toDegrees(Math.atan2(x, -y));
            if (far >= NEAR && far < FAR) spots.add(new Spot(x, y, degrees, far, far - vein(degrees)));
        }
        return List.copyOf(spots);
    }

    /** Everything on the ring that shines. Each pixel asks {@link #shine} once, and neighbours of one colour become one stroke. */
    private void light(GuiGraphicsExtractor graphics, int x, int y, float angle, float fresh, long time) {
        int row = 0, from = 0, to = 0, colour = 0;
        for (Spot spot : SPOTS) {
            int next = shine(spot, angle, fresh, time);
            if (next == colour && spot.y == row && spot.x == to) {
                to++;
                continue;
            }
            if (colour != 0) graphics.fill(x + from, y + row, x + to, y + row + 1, colour);
            row = spot.y;
            from = spot.x;
            to = from + 1;
            colour = next;
        }
        if (colour != 0) graphics.fill(x + from, y + row, x + to, y + row + 1, colour);
    }

    /** @param angle where the pulse is. Its white middle line is what counts, and the node is exactly as wide as {@link Round#hits} says. */
    private int shine(Spot spot, float angle, float fresh, long time) {
        // Pixels along the ring, and ahead is where the pulse runs to.
        float ahead = along(spot, angle) * Math.signum(round.speed()), off = Math.abs(spot.off);
        boolean track = spot.far >= RING_IN && spot.far < RING_OUT, stood = stopped >= 0;
        int spark = judged == null ? SPARK : ARGB.srgbLerp(stood ? 1F : fresh, SPARK, hit ? RIGHT : WARNING);
        if (outcome == null) {
            if (Math.abs(ahead) < 0.8F) return stood || fresh > 0.5F ? spark : -1;
            float body = Mth.square(ahead / 4.5F) + Mth.square((spot.far - VEIN) / 7F);
            if (body < 0.7F) return spark;
            if (body < 1.35F || Math.abs(ahead) < 2F) return DARK;
        }
        if (judged != null && hit && fresh > 0F && track && Math.abs(Mth.wrapDegrees(spot.degrees - judged.light())) <= judged.width() / 2F) return ARGB.color(fresh, RIGHT); // the node bursts
        if (outcome == null && !(stood && hit)) {
            float side = Math.abs(Mth.wrapDegrees(spot.degrees - round.light())), half = round.width() / 2F;
            if (track && side <= half) return node(spot, (half - side) * Mth.DEG_TO_RAD * spot.far, side / half, stood, time);
        }
        if (off > 2.6F) return 0;
        if (judged != null && fresh > 0F) {
            // It runs through the vein both ways, from where the pulse was stopped.
            float wave = 1F - Math.abs(Math.abs(along(spot, judgedAt)) - (1F - fresh) * 150F) / 14F;
            if (wave > 0F) return ARGB.color(wave * fresh * (calm() ? 0.5F : 1F), hit ? RIGHT : WARNING);
        }
        float tail = 1F + ahead / 60F;
        return outcome == null && ahead < 0F && tail > 0F ? ARGB.color(tail * (now() < 0F && !stood ? 0.35F : 0.9F), GLOW) : 0;
    }

    /** A swollen, glowing piece of the vein between two rims of bone. edge: pixels to its end, side: 0 in the middle .. 1 */
    private int node(Spot spot, float edge, float side, boolean stood, long time) {
        if (edge < 1.6F) return BONE;
        if (edge < 2.6F) return DARK;
        float depth = 5.2F * Mth.sqrt(1F - 0.55F * side * side) - Math.abs(spot.far - VEIN);
        if (depth < 0F) return DARK;
        if (stood) return depth < 1.4F ? SKIN : 0xFF2A7F8A; // missed: it goes dark
        float beat = calm() ? 0.5F : 0.5F + 0.5F * Mth.sin(time * 0.008F);
        return depth < 1.4F ? 0xFF1797A2 : depth < 3.4F ? GLOW : ARGB.srgbLerp(0.35F + 0.3F * Math.round(beat * 4F) / 4F, GLOW, -1);
    }

    private static float along(Spot spot, float degrees) {
        return Mth.wrapDegrees(spot.degrees - degrees) * Mth.DEG_TO_RAD * spot.far;
    }

    /** From where the pulse was stopped. Hit: spores fly off to all sides. Missed: it drips down. */
    private void splinters(GuiGraphicsExtractor graphics, int x, int y, float age) {
        float turn = judgedAt * Mth.DEG_TO_RAD, fromX = x + Mth.sin(turn) * VEIN, fromY = y - Mth.cos(turn) * VEIN;
        for (int i = 0; i < 16; i++) {
            float way = i * 2.4F, far = (6F + i * 7 % 13) * (hit ? 1.6F : 0.7F) * (1F - Mth.square(1F - age));
            int px = Math.round(fromX + Mth.cos(way) * far), py = Math.round(fromY + Mth.sin(way) * far + (hit ? 0F : age * age * 26F)), size = age < 0.6F ? 2 : 1;
            graphics.fill(px, py, px + size, py + size, ARGB.color(1F - age * age, i % 3 == 0 ? hit ? -1 : SPARK : hit ? RIGHT : WARNING));
        }
    }

    private static void heart(GuiGraphicsExtractor graphics, int x, int y, boolean full) {
        graphics.fill(x, y, x + 8, y + 8, 0xFF05090C);
        graphics.fill(x + 1, y + 1, x + 7, y + 7, full ? 0xFFD9576A : 0xFF24161A);
        if (full) graphics.fill(x + 2, y + 2, x + 4, y + 4, 0xFFFFC4CC);
    }
}
