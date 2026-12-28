package dev.scultech.client.cradle;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.gui.BoneButton;
import dev.scultech.client.gui.ModContainerScreen;
import dev.scultech.client.gui.StrandPreview;
import java.util.Arrays;
import net.minecraft.sounds.SoundEvents;
import dev.scultech.client.hud.UpgradeScreen;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.cradle.CradleMenu;
import dev.scultech.cradle.CradleMenu.Content;
import dev.scultech.cradle.Culture;
import dev.scultech.cradle.SymbioteItem;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.Strain;
import dev.scultech.registry.ModAttachments;
import dev.scultech.research.Researcher;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;

/** Bone, sculk and the glow of whoever sits in the glass. Everything is decided on the server; this only shows it and asks. */
public final class CradleScreen extends ModContainerScreen<CradleMenu> {
    private static final int W = 248, H = 223;
    private static final int GAUGE_X = 10, GAUGE_Y = 20, GAUGE_W = 12, GAUGE_H = 106;
    private static final int GLASS_X = 28, GLASS_Y = 20, GLASS_W = 50, GLASS_H = 78;
    private static final int GROWTH_Y = 102, BUTTON_Y = 111, STATUS_Y = 130;
    private static final int SHOW_X = 86, SHOW_Y = 20, SHOW_W = 152, SHOW_H = 84, PIXEL = 4;
    private static final int ASKING_W = 36, ASKING_H = 52;
    private static final int ASK_X = 40, ASK_Y = 26, ASK_W = 168, ASK_H = 88;

    private static final int BONE = 0xFFD8CEB2;

    private static final Identifier BACK = texture("incubation_cradle"), VEINS = texture("incubation_cradle_veins");
    private static final Identifier CULTURE = texture("incubation_cradle_culture"), CULTURE_GLOW = texture("incubation_cradle_culture_glow");
    private static final Identifier ICHOR = sprite("ichor"), EYE = sprite("eye"), UNKNOWN = sprite("unknown");
    private static final Identifier BUTTON = sprite("button"), WIDE = sprite("wide"), TAB = sprite("tab");
    private static final Identifier SAMPLE = sprite("sample");
    private static final int WIDE_W = 72;
    private static final int TAB_W = 56, TAB_H = 13;


    /** What the player still has to say yes to. */
    private enum Question { BOND, TAKE, LET_GO }


    private final List<BoneButton> buttons = new ArrayList<>();
    private BoneButton bond, take, letGo, feed, upgrades, yes, no;
    private @Nullable Strain chosen;
    private @Nullable Question question;
    private float ichor = -1F, size, flinch;
    /** Bits of the strands that were awake a moment ago, -1 = just opened. */
    private int wasAwake = -1;
    private long lastFrame;
    /** What the sample in the slot holds, as of the last tick. */
    private @Nullable Strain sampled;
    /** In the display, or on its way out of it. */
    private @Nullable Strain shown;
    /** 0 a question mark .. LIT the display is alight .. 1 the strand is there. And how much of all that has not faded again. */
    private float revealed, kept = 1F;
    private int ticksOpen;
    private static final float LIT = 0.5F;
    private static final int REVEAL = 1_500, FADE = 500;

    public CradleScreen(CradleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
    }

    private static Identifier texture(String name) {
        return SculTech.id("textures/gui/container/" + name + ".png");
    }

    private static Identifier sprite(String name) {
        return SculTech.id("container/incubation_cradle_" + name);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.scultech.cradle." + key, args);
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (W - font.width(title)) / 2;
        buttons.clear();

        bond = button(SHOW_X, BUTTON_Y, WIDE_W, 16, WIDE, "bond", () -> question = Question.BOND);
        letGo = button(SHOW_X + SHOW_W - WIDE_W, BUTTON_Y, WIDE_W, 16, WIDE, "let_go", () -> question = Question.LET_GO);
        // The symbiote itself. Never drawn as a button, see culture().
        take = button(GLASS_X, GLASS_Y, GLASS_W, GLASS_H, BUTTON, "take", this::take);
        feed = tab(12, "feed", () -> press(CradleMenu.FEED));
        upgrades = tab(W - 12 - TAB_W, "upgrades", () -> {
            minecraft.player.closeContainer();
            UpgradeScreen.open();
        });
        yes = button(ASK_X + 28, ASK_Y + ASK_H - 22, "confirm.yes", this::confirm);
        no = button(ASK_X + ASK_W - 78, ASK_Y + ASK_H - 22, "confirm.no", () -> question = null);
        refresh();
    }

    private BoneButton button(int x, int y, String key, Runnable action) {
        return button(x, y, 50, 16, BUTTON, key, action);
    }

    private BoneButton button(int x, int y, int width, int height, Identifier sprite, String key, Runnable action) {
        BoneButton button = addWidget(new BoneButton(leftPos + x, topPos + y, width, height, sprite, text(key), () -> {
            action.run();
            refresh();
        }));
        buttons.add(button);
        return button;
    }

    /** In the frame, beside the title. */
    private BoneButton tab(int x, String key, Runnable action) {
        return button(x, 4, TAB_W, TAB_H, TAB, key, action);
    }

    private void press(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    /** Of a culture it becomes a strand for good and uses the sample up: that needs a yes. */
    private void take() {
        if (!menu.getCarried().isEmpty()) return;
        if (menu.content() == Content.SYMBIOTE) press(CradleMenu.TAKE + chosen.ordinal());
        else question = Question.TAKE;
    }

    private boolean overSymbiote(GuiGraphicsExtractor graphics) {
        return question == null && menu.content() != Content.NOTHING && take.active && menu.getCarried().isEmpty() && (inside(graphics.mouseX(), graphics.mouseY(), GLASS_X, GLASS_Y, GLASS_W, GLASS_H)
                || take.isFocused() && minecraft.getLastInputType().isKeyboard());
    }

    private void confirm() {
        Question asked = question;
        question = null;
        if (asked == Question.LET_GO) press(CradleMenu.LET_GO);
        else if (chosen != null) press((asked == Question.BOND ? CradleMenu.BOND : CradleMenu.TAKE) + chosen.ordinal());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        int now = 0;
        for (Strain strain : Strain.values()) if (menu.awake(strain)) now |= 1 << strain.ordinal();
        if (wasAwake >= 0 && (now & ~wasAwake) != 0) flinch = 1F;
        wasAwake = now;
        refresh();
        ticksOpen++;
    }

    /** The strand the display is about, or null for the question mark. */
    private @Nullable Strain wanted() {
        if (menu.content() == Content.SYMBIOTE) for (Strain strain : Strain.values()) if (menu.decided(strain)) return strain;
        if (chosen != null) return chosen;
        if (sampled != null) return sampled;
        // A culture of an older world may have woken without a sample.
        for (Strain strain : Strain.values()) if (menu.awake(strain)) return strain;
        return null;
    }

    private List<Strain> offered() {
        return Arrays.stream(Strain.values()).filter(menu::offers).toList();
    }

    /** Buttons follow what the server says, never the other way round. */
    private void refresh() {
        Strain sample = menu.getSlot(CradleMenu.SAMPLE).getItem().get(Researcher.STRAND);
        if (chosen != null && !menu.offers(chosen) || sample != sampled) {
            chosen = null;
            if (question != Question.LET_GO) question = null; // it was about that strand, not about the one chosen next
        }
        sampled = sample;
        List<Strain> offered = offered();
        if (chosen == null && !offered.isEmpty()) chosen = offered.contains(sampled) ? sampled : offered.getFirst();
        if (question == Question.LET_GO ? whyNotLetGo() != null : question != null && chosen == null) question = null;

        for (BoneButton button : buttons) button.glow = 0xFF000000 | menu.colour();
        // The others stay in sight behind the question, they just cannot be used.
        boolean asking = question != null;
        Component notReady = whyNotReady();
        bond.set(!asking, notReady == null, notReady != null ? notReady : text("bond.hint"));
        take.set(!asking && menu.content() != Content.NOTHING, notReady == null, notReady);
        Component notLetGo = whyNotLetGo();
        letGo.set(!asking, notLetGo == null, notLetGo != null ? notLetGo : text("let_go.hint"));

        Optional<Genome> host = host();
        Component noHost = host.isEmpty() ? text("why.no_host") : null, notFeed = noHost != null ? noHost : menu.ichor() == 0 ? text("why.no_ichor") : null;
        feed.set(!asking, notFeed == null, notFeed != null ? notFeed : text("feed.hint", number(CradleBlockEntity.FEED), number(host.get().growth().reserve())));
        upgrades.set(!asking, noHost == null, noHost != null ? noHost : text("upgrades.hint"));
        yes.set(asking, true, null);
        no.set(asking, true, null);
    }

    private @Nullable Component whyNotReady() {
        if (chosen != null) return null;
        if (menu.content() == Content.NOTHING) return text("why.empty");
        return text(menu.growth() < Culture.GROWN ? "why.growing" : "why.asleep");
    }

    private @Nullable Component whyNotLetGo() {
        if (host().isEmpty()) return text("why.no_host");
        if (menu.content() != Content.NOTHING) return text("why.occupied");
        return null;
    }

    /** The symbiote that lives in the player who is looking. */
    private Optional<Genome> host() {
        FormState form = ModAttachments.form(minecraft.player);
        return form.host() == Host.SYMBIOTE ? form.genome() : Optional.empty();
    }

    /** One line that says what to do next. */
    private Component status() {
        if (menu.content() == Content.NOTHING) return text(whyNotLetGo() == null ? "why.homesick" : "insert");
        if (menu.growth() < Culture.GROWN) return menu.ichor() == 0 ? text("growth.hungry") : text("why.growing");
        Component why = whyNotReady();
        return why == null ? text("why.ready") : why;
    }

    private static String number(int value) {
        return String.format(java.util.Locale.ROOT, "%,d", value);
    }

    // ---- input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (question != null) {
            if (yes.mouseClicked(event, doubleClick) || no.mouseClicked(event, doubleClick)) return true;
            if (!inside(event.x(), event.y(), ASK_X, ASK_Y, ASK_W, ASK_H)) question = null;
            refresh();
            return true;
        }
        List<Strain> offered = offered();
        if (event.isLeftMouse() && offered.size() > 1 && inside(event.x(), event.y(), SHOW_X, SHOW_Y, SHOW_W, SHOW_H)) {
            chosen = offered.get((offered.indexOf(chosen) + 1) % offered.size());
            refresh();
            minecraft.player.playSound(SoundEvents.SCULK_CLICKING, 0.4F, 1.4F);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (question != null && event.isEscape()) {
            question = null;
            refresh();
            return true;
        }
        return super.keyPressed(event);
    }

    private boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        double dx = mouseX - leftPos - x, dy = mouseY - topPos - y;
        return dx >= 0 && dy >= 0 && dx < w && dy < h;
    }

    // ---- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        float time = Util.getMillis() % 3_600_000 / 50F;
        long now = Util.getMillis();
        long passed = Math.min(200, now - lastFrame);
        float step = 1F - (float) Math.exp(-passed / 120F);
        lastFrame = now;
        float full = (float) menu.ichor() / CradleBlockEntity.CAPACITY;
        ichor = ichor < 0F ? full : Mth.lerp(step, ichor, full);
        size = Mth.lerp(step, size, menu.content() == Content.NOTHING ? 0F : Math.max(0.05F, (float) menu.growth() / Culture.GROWN));
        flinch *= 1F - step * 0.6F;

        int glow = 0xFF000000 | menu.colour();
        graphics.blit(GuiPipeline.TEXTURED, BACK, leftPos, topPos, 0, 0, W, H, 256, 256);
        float beat = 0.35F + 0.25F * Math.max(0F, Mth.sin(time * 0.14F)) + 0.4F * flinch;
        graphics.blit(GuiPipeline.TEXTURED, VEINS, leftPos, topPos, 0, 0, W, H, 256, 256, ARGB.color(beat, glow));
        gauge(graphics, time, glow);
        glass(graphics, time, glow);
        growth(graphics, time, glow);
        sample(graphics, time, glow);
        reveal(passed);
        display(graphics, time, glow);
        for (BoneButton button : buttons) {
            if (button != yes && button != no && button != take) button.draw(graphics);
        }
    }

    private void gauge(GuiGraphicsExtractor graphics, float time, int glow) {
        int x = leftPos + GAUGE_X, bottom = topPos + GAUGE_Y + GAUGE_H;
        int height = Math.round(GAUGE_H * ichor);
        if (menu.ichor() > 0) height = Math.max(1, height);
        graphics.enableScissor(x, bottom - height, x + GAUGE_W, bottom);
        int slide = (int) (time * 0.25F) % 32;
        for (int y = -slide; y < GAUGE_H; y += 32) graphics.blitSprite(GuiPipeline.TEXTURED, ICHOR, x, topPos + GAUGE_Y + y, GAUGE_W, 32, glow);
        for (int i = 0; i < 4; i++) {
            float rise = (time * (0.5F + i * 0.13F) + i * 37) % (GAUGE_H + 6);
            int bx = x + 2 + (i * 5 + (int) (Mth.sin(time * 0.1F + i) * 1.5F + 1.5F)) % 8;
            graphics.fill(bx, bottom - (int) rise, bx + 1 + i % 2, bottom - (int) rise + 1 + i % 2, ARGB.color(170, 0xFFFFFF));
        }
        graphics.disableScissor();
        if (height > 0) graphics.fill(x, bottom - height, x + GAUGE_W, bottom - height + 1, ARGB.srgbLerp(0.6F, glow, -1));
    }

    private void glass(GuiGraphicsExtractor graphics, float time, int glow) {
        int x0 = leftPos + GLASS_X, y0 = topPos + GLASS_Y;
        graphics.enableScissor(x0, y0, x0 + GLASS_W, y0 + GLASS_H);
        for (int i = 0; i < 7; i++) {
            float rise = (time * (0.35F + i * 0.06F) + i * 23) % (GLASS_H + 4);
            int bx = x0 + 3 + (i * 17 + (int) (Mth.sin(time * 0.06F + i * 2) * 2F)) % (GLASS_W - 6), by = y0 + GLASS_H - (int) rise, s = 1 + i % 3 / 2;
            graphics.fill(bx, by, bx + s, by + s, ARGB.color(110, ARGB.srgbLerp(0.4F, glow, -1)));
        }
        if (size > 0.01F) culture(graphics, x0 + GLASS_W / 2F, y0 + GLASS_H / 2F, time, glow);
        else if (menu.slots.getFirst().getItem().isEmpty()) {
            // An empty place that asks for something: a dim ring, breathing.
            int dim = ARGB.color(0.35F + 0.25F * Mth.sin(time * 0.1F), glow);
            int sx = leftPos + CradleMenu.SLOT_X, sy = topPos + CradleMenu.SLOT_Y;
            graphics.fill(sx, sy, sx + 16, sy + 16, 0x60000000);
            graphics.outline(sx - 1, sy - 1, 18, 18, dim);
        }
        // Reflections of the glass.
        for (int i = 0; i < 26; i++) graphics.fill(x0 + 4 + i / 2, y0 + 30 - i, x0 + 7 + i / 2, y0 + 31 - i, 0x18FFFFFF);
        graphics.fill(x0 + GLASS_W - 4, y0 + 10, x0 + GLASS_W - 3, y0 + GLASS_H - 12, 0x28FFFFFF);
        graphics.disableScissor();
        if (overSymbiote(graphics)) {
            graphics.outline(x0, y0, GLASS_W, GLASS_H, BONE);
            graphics.outline(x0 + 1, y0 + 1, GLASS_W - 2, GLASS_H - 2, ARGB.color(0.6F, glow));
            graphics.requestCursor(CursorTypes.POINTING_HAND);
        }
    }

    /** Row by row, so that it can wobble. The eyes follow the mouse. */
    private void culture(GuiGraphicsExtractor graphics, float cx, float cy, float time, int glow) {
        int stage = Math.clamp((int) (size * 4F), 0, 3);
        float inStage = size * 4F - stage, scale = stage == 3 ? 1F + Math.min(0F, inStage - 1F) * 0.12F : 0.88F + inStage * 0.2F;
        scale *= 1F - flinch * 0.18F;
        boolean over = overSymbiote(graphics);
        if (over) scale *= 1.06F;
        float beat = Math.max(0F, Mth.sin(time * 0.14F));
        var pose = graphics.pose();
        for (int layer = 0; layer < 2; layer++) {
            for (int row = 0; row < 48; row++) {
                float wobble = Mth.sin(time * 0.11F + row * 0.22F) * (0.6F + 0.3F * stage) + flinch * Mth.sin(time * 1.9F + row) * 1.5F;
                pose.pushMatrix();
                pose.translate(cx + wobble, cy + Mth.sin(time * 0.05F) * 1.5F);
                pose.scale(scale * (1F + beat * 0.03F), scale);
                graphics.blit(GuiPipeline.TEXTURED, layer == 0 ? CULTURE : CULTURE_GLOW, -24, row - 24, stage * 48, row, 48, 1, 256, 64,
                        layer == 0 ? -1 : over ? ARGB.srgbLerp(0.45F, glow, -1) : ARGB.color(0.3F + 0.6F * beat, glow));
                pose.popMatrix();
            }
        }
        float[][] eyes = {{4, -4, 1F}, {-6, -2, 0.85F}, {8, 5, 0.6F}, {2, -11, 0.5F}};
        float[] spread = {0.35F, 0.6F, 0.85F, 1.05F};
        float lookX = Math.clamp((graphics.mouseX() - cx) / 60F, -1F, 1F), lookY = Math.clamp((graphics.mouseY() - cy) / 60F, -1F, 1F);
        for (int i = 0; i <= stage; i++) {
            float blink = (time + i * 31) % (88 + i * 19), open = blink < 4F ? Math.abs(blink - 2F) / 2F : 1F;
            open *= 1F - flinch * 0.7F;
            float s = eyes[i][2] * (0.65F + 0.12F * stage) * scale;
            pose.pushMatrix();
            pose.translate(cx + eyes[i][0] * spread[stage] + lookX * 1.6F, cy + Mth.sin(time * 0.05F) * 1.5F + eyes[i][1] * spread[stage] + lookY * 1.6F);
            pose.scale(s, s * Math.max(0.12F, open));
            graphics.blitSprite(GuiPipeline.TEXTURED, EYE, -4, -3, 9, 7, ARGB.srgbLerp(0.2F, glow, -1));
            pose.translate(lookX * 2F, lookY * 1F);
            graphics.fill(0, -2, 1, 3, 0xFF05090C);
            pose.popMatrix();
        }
    }

    private void growth(GuiGraphicsExtractor graphics, float time, int glow) {
        for (int i = 0; i < 4; i++) {
            float part = Math.clamp((float) (menu.growth() - i * Culture.PER_STAGE) / Culture.PER_STAGE, 0F, 1F);
            int x = leftPos + GLASS_X + i * 13, y = topPos + GROWTH_Y;
            if (part <= 0F) continue;
            boolean eating = part < 1F && menu.ichor() > 0;
            graphics.fill(x, y, x + Math.max(1, Math.round(11 * part)), y + 4, eating ? ARGB.srgbLerp(0.25F + 0.25F * Mth.sin(time * 0.4F), glow, -1) : glow);
            graphics.fill(x, y + 3, x + Math.max(1, Math.round(11 * part)), y + 4, 0x50000000);
        }
    }

    /** The outline of a sample where one is missing. */
    private void sample(GuiGraphicsExtractor graphics, float time, int glow) {
        if (menu.getSlot(CradleMenu.SAMPLE).hasItem()) return;
        boolean wanted = menu.content() == Content.CULTURE && shown == null;
        graphics.blitSprite(GuiPipeline.TEXTURED, SAMPLE, leftPos + CradleMenu.SAMPLE_X, topPos + CradleMenu.SAMPLE_Y, 16, 16,
                wanted ? ARGB.color(0.55F + 0.35F * Mth.sin(time * 0.15F), glow) : 0x50D8CEB2);
    }

    /** One strand has to fade before the next one shows. */
    private void reveal(long passed) {
        Strain wanted = wanted();
        if (ticksOpen < 3) { // what was there already is simply there
            shown = wanted;
            revealed = wanted == null ? 0F : 1F;
            kept = 1F;
        } else if (shown != wanted) {
            kept -= (float) passed / FADE;
            if (kept > 0F && revealed > 0F) return;
            shown = wanted;
            revealed = 0F;
            kept = 1F;
            if (wanted != null) minecraft.player.playSound(SoundEvents.SCULK_CLICKING, 0.6F, 0.7F);
        } else if (shown != null && revealed < 1F) {
            float before = revealed;
            kept = Math.min(1F, kept + (float) passed / FADE);
            revealed = Math.min(1F, revealed + (float) passed / REVEAL);
            if (before < LIT && revealed >= LIT) minecraft.player.playSound(SoundEvents.SCULK_CATALYST_BLOOM, 0.7F, 1.3F);
        } else {
            kept = Math.min(1F, kept + (float) passed / FADE);
        }
    }

    /** Lights up cell by cell from the middle. Then the strand comes out of the light, from the middle again. */
    private void display(GuiGraphicsExtractor graphics, float time, int glow) {
        int x0 = leftPos + SHOW_X, y0 = topPos + SHOW_Y;
        float alight = Math.min(1F, revealed / LIT), out = Math.max(0F, (revealed - LIT) / (1F - LIT));
        if (shown != null && out > 0F) {
            StrandPreview.draw(graphics, shown, menu.colour(), x0, y0 + 10, x0 + SHOW_W, y0 + SHOW_H, 34F);
        }
        float far = Mth.sqrt(SHOW_W * SHOW_W + SHOW_H * SHOW_H) / 2F;
        for (int y = 0; y < SHOW_H; y += PIXEL) for (int x = 0; x < SHOW_W; x += PIXEL) {
            float dx = x + PIXEL / 2F - SHOW_W / 2F, dy = y + PIXEL / 2F - SHOW_H / 2F, away = Mth.sqrt(dx * dx + dy * dy) / far;
            int grain = (x * 7 + y * 13) / PIXEL % 5;
            away += (grain - 2) * 0.025F;
            float light = Math.clamp((alight * 1.3F - away) / 0.12F, 0F, 1F) * kept, clear = Math.clamp((out * 1.3F - away) / 0.12F, 0F, 1F) * kept;
            // The front of the light burns brightest.
            float front = shown == null || alight >= 1F ? 0F : Math.max(0F, 1F - Math.abs(alight * 1.3F - away) / 0.14F) * kept;
            int colour = ARGB.srgbLerp(Math.min(1F, light * (0.34F - 0.2F * away) + front * 0.6F), 0xFF081419 + grain * 0x010101, 0xFF000000 | glow);
            float alpha = 1F - clear;
            if (alpha > 0.01F) graphics.fill(x0 + x, y0 + y, x0 + x + PIXEL, y0 + y + PIXEL, ARGB.color(alpha, colour));
        }
        float unknown = 1F - Math.clamp(out * 4F, 0F, 1F) * kept;
        if (unknown > 0.01F) {
            float breath = 0.7F + 0.12F * Mth.sin(time * 0.08F) + 0.3F * alight * kept;
            graphics.blitSprite(GuiPipeline.TEXTURED, UNKNOWN, x0 + (SHOW_W - ASKING_W) / 2, y0 + (SHOW_H - ASKING_H) / 2, ASKING_W, ASKING_H, ARGB.color(unknown * Math.min(1F, breath), glow));
        }
        float words = Math.clamp(out * 2F - 1F, 0F, 1F) * kept;
        if (shown != null && words > 0.05F) {
            Component name = SymbioteItem.name(shown);
            graphics.text(font, name, x0 + (SHOW_W - font.width(name)) / 2, y0 + 3, ARGB.color(words, glow), true);
        }
        if (offered().size() > 1 && question == null && inside(graphics.mouseX(), graphics.mouseY(), SHOW_X, SHOW_Y, SHOW_W, SHOW_H)) graphics.outline(x0, y0, SHOW_W, SHOW_H, BONE);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, title, titleLabelX, titleLabelY, BONE, true);
        Component status = status();
        graphics.text(font, status, (W - font.width(status)) / 2, STATUS_Y, 0xFF000000 | ARGB.srgbLerp(0.25F, 0xFF000000 | menu.colour(), -1), true);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (question != null) {
            graphics.nextStratum();
            question(graphics);
        } else if (menu.getCarried().isEmpty()) {
            tooltips(graphics);
        }
    }

    private void question(GuiGraphicsExtractor graphics) {
        graphics.fill(leftPos + 7, topPos + 15, leftPos + W - 7, topPos + 129, 0xB0020506);
        int x = leftPos + ASK_X, y = topPos + ASK_Y, glow = 0xFF000000 | menu.colour();
        graphics.fill(x, y, x + ASK_W, y + ASK_H, 0xFF0A171B);
        graphics.outline(x, y, ASK_W, ASK_H, 0xFFA3987B);
        graphics.outline(x + 1, y + 1, ASK_W - 2, ASK_H - 2, 0xFF5B513F);
        graphics.outline(x + 2, y + 2, ASK_W - 4, ASK_H - 4, ARGB.color(120, glow));
        Strain about = question == Question.LET_GO ? host().map(Genome::strain).orElse(Strain.REAVER) : chosen;
        Component name = SymbioteItem.name(about);
        Component head = text("confirm." + question.name().toLowerCase(java.util.Locale.ROOT), name);
        graphics.text(font, head, x + (ASK_W - font.width(head)) / 2, y + 7, glow, true);
        Component body = switch (question) {
            case BOND -> text("confirm.bond.text");
            case TAKE -> text("confirm.take.text");
            case LET_GO -> text("confirm.let_go.text");
        };
        if (question != Question.LET_GO && menu.content() == Content.CULTURE) {
            boolean usesSample = menu.getSlot(CradleMenu.SAMPLE).getItem().get(Researcher.STRAND) == chosen;
            body = Component.empty().append(text(usesSample ? "confirm.bond.sample" : "confirm.bond.new", name)).append(" ").append(body);
        }
        graphics.textWithWordWrap(font, body, x + 8, y + 19, ASK_W - 14, BONE);
        yes.draw(graphics);
        no.draw(graphics);
    }

    private void tooltips(GuiGraphicsExtractor graphics) {
        int mx = graphics.mouseX(), my = graphics.mouseY();
        for (BoneButton button : buttons) {
            if (button.hint != null && inside(mx, my, button.getX() - leftPos, button.getY() - topPos, button.getWidth(), button.getHeight())) {
                wrapped(graphics, button.hint, mx, my);
                return;
            }
        }
        if (inside(mx, my, GAUGE_X, GAUGE_Y, GAUGE_W, GAUGE_H)) {
            tooltip(graphics, mx, my, text("ichor", number(menu.ichor()), number(CradleBlockEntity.CAPACITY)), text("ichor.hint", dev.scultech.form.FormStat.plain(dev.scultech.ModConfig.SYNCED.killRange.get())));
        } else if (overSymbiote(graphics)) {
            List<Component> lines = new ArrayList<>(List.of(SymbioteItem.name(chosen).copy().withColor(menu.colour()), text("take.hint")));
            if (menu.content() == Content.SYMBIOTE && ModConfig.SYNCED.wornIchorCost.getAsDouble() > 0)
                lines.add(text("ichor", number(menu.held()), number(FormType.REAVER.capacity)).copy().withStyle(ChatFormatting.GRAY));
            graphics.setComponentTooltipForNextFrame(font, lines, mx, my);
        } else if (menu.content() != Content.NOTHING && inside(mx, my, GLASS_X, GROWTH_Y - 2, GLASS_W, 8)) {
            tooltip(graphics, mx, my, text("growth", 100 * menu.growth() / Culture.GROWN),
                    menu.growth() < Culture.GROWN && menu.ichor() == 0 ? text("growth.hungry") : null);
        } else if (!menu.getSlot(CradleMenu.SAMPLE).hasItem() && inside(mx, my, CradleMenu.SAMPLE_X - 1, CradleMenu.SAMPLE_Y - 1, 18, 18)) {
            wrapped(graphics, text("sample.hint"), mx, my);
        }
        if (!inside(mx, my, SHOW_X, SHOW_Y, SHOW_W, SHOW_H)) return;
        if (shown == null) {
            wrapped(graphics, text("unknown.hint"), mx, my);
        } else if (revealed >= 1F) {
            List<Component> lines = StrandPreview.abilities(shown, menu.colour());
            if (offered().size() > 1) lines.add(text("next.hint").copy().withStyle(ChatFormatting.DARK_AQUA));
            graphics.setComponentTooltipForNextFrame(font, lines, mx, my);
        }
    }

    private void tooltip(GuiGraphicsExtractor graphics, int x, int y, Component head, @Nullable Component body) {
        var lines = new ArrayList<>(font.split(head, 170));
        if (body != null) lines.addAll(font.split(body.copy().withStyle(ChatFormatting.GRAY), 170));
        graphics.setTooltipForNextFrame(font, lines, x, y);
    }

    private void wrapped(GuiGraphicsExtractor graphics, Component text, int x, int y) {
        graphics.setTooltipForNextFrame(font, font.split(text, 170), x, y);
    }
}
