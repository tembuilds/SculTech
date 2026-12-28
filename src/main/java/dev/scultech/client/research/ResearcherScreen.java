package dev.scultech.client.research;

import com.mojang.blaze3d.platform.InputConstants;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.gui.StrandPreview;
import dev.scultech.form.FormStat;
import net.minecraft.util.FormattedCharSequence;
import dev.scultech.client.gui.BoneButton;
import dev.scultech.client.gui.ModContainerScreen;
import dev.scultech.client.hud.Tiny;
import dev.scultech.cradle.SymbioteItem;
import dev.scultech.form.Genome;
import dev.scultech.form.Strain;
import dev.scultech.research.Dish;
import dev.scultech.research.Law;
import dev.scultech.research.Research;
import dev.scultech.research.Researcher;
import dev.scultech.research.ResearcherMenu;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;

/** The dish and its organs. A pulse is played here from the same rules, but whether it counts is up to the server. */
public final class ResearcherScreen extends ModContainerScreen<ResearcherMenu> {
    private static final int W = 300, H = 232;
    // The same places as in tools/ResearcherArt.java.
    private static final int DISH_X = 94, DISH_Y = 20, CELL = 16, DISH = Dish.SIZE * CELL;
    private static final int LEFT_X = 10, SIDE_W = 76, PART_Y = 55, PART_STEP = 22, PART_H = 20;
    private static final int RIGHT_X = 214, PULSE_Y = 76, CLEAR_Y = 95, HINT_Y = 114, STATUS_Y = 137;
    // Before a strand is chosen: a list, the strand itself, and what it can do.
    /** The list ends in the middle of a strand, so that it is plain to see that it goes on. */
    private static final int LIST_Y = 41, LIST_STEP = 18, LIST_H = 64, CHOICE_W = 68, BAR_X = LEFT_X + 71, BAR_W = 5, RESEARCH_Y = 116;
    /** The box that explains the parts, once for each player. */
    private static final int BRIEF_X = 90, BRIEF_Y = 17, BRIEF_W = 202, BRIEF_H = 117;
    private static final int MODEL_X = 94, MODEL_W = 84, ABOUT_X = 186, ABOUT_W = 104, WINDOW_Y = 20, WINDOW_H = 112, LINE = 9;

    private static final int BONE = 0xFFD8CEB2, FAINT = 0xFF8C9A93, WARNING = 0xFFE0826A, RIGHT = 0xFF9BFF2E, STAT = 0xFFA9C4E8, GLOW = 0xFF000000 | Genome.DEFAULT_COLOUR;
    /** Growth of the catalyst, then of each brood. */
    private static final int[] BROODS = {GLOW, 0xFFFF9A3C, 0xFFB98BFF, 0xFFB6F04A, 0xFFFF6F91};

    private static final Identifier BACK = SculTech.id("textures/gui/container/sculk_researcher.png"), BROWSE = SculTech.id("textures/gui/container/sculk_researcher_browse.png");
    private static final Identifier CELLS = SculTech.id("textures/gui/container/sculk_researcher_cells.png");
    private static final Identifier BUTTON = SculTech.id("container/sculk_researcher_button"), CHOICE = SculTech.id("container/sculk_researcher_choice"), PART = SculTech.id("container/sculk_researcher_part");
    // Pictures in CELLS, from the left. The organs follow each other as in Dish.ORGANS.
    private static final int FLESH = 0, STONE = 2, CATALYST = 3, HOLLOW = 4, CLAW = 5, PREY = 6, EAR = 7, BELL = 8, HOST = 9, CORPSE = 10, ORGANS = 11, GROWTH = 17, SCAR = 18, ANCHOR = 19, PICTURES = 32;

    private static final int BEAT = 220, REST = 1_200;
    /** How long to wait for the server to show a move before believing it was refused. */
    private static final int PATIENCE = 2_000;

    /** A pulse on its way, or the last one that failed. The dish in it stays in sight even if the server already sent the next. */
    private record Playing(Research research, Dish.Pulse pulse, BitSet wrong, long start) {
        float beat() {
            return (Util.getMillis() - start) / (float) BEAT;
        }

        boolean over() {
            return beat() > pulse.last() + 0.5F;
        }

        boolean solved() {
            return wrong.isEmpty();
        }
    }

    private final class Choice extends BoneButton {
        Choice(Strain strain) {
            super(leftPos + LEFT_X, topPos + LIST_Y, CHOICE_W, 16, CHOICE, SymbioteItem.name(strain), () -> select(strain));
        }

        /** Only the part that is not cut off. */
        @Override
        public boolean isMouseOver(double x, double y) {
            return super.isMouseOver(x, y) && y >= topPos + LIST_Y && y < topPos + LIST_Y + LIST_H;
        }
    }

    /** A part to build with: picture, name and price. The one in hand glows. */
    private final class Part extends BoneButton {
        final int organ;

        Part(int organ) {
            super(leftPos + LEFT_X, topPos + PART_Y + (organ - 1) * PART_STEP, SIDE_W, PART_H, PART, text("part." + organ), () -> hold(organ));
            this.organ = organ;
            glow = GLOW;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics) {
            boolean used = used(organ), chosen = organ == held && used, over = used && isMouseOver(graphics.mouseX(), graphics.mouseY());
            int x = getX(), y = getY();
            graphics.blitSprite(GuiPipeline.TEXTURED, !used ? PART.withSuffix("_off") : chosen ? PART.withSuffix("_chosen") : over ? PART.withSuffix("_hover") : PART, x, y, SIDE_W, PART_H);
            if (chosen) {
                graphics.outline(x - 1, y - 1, SIDE_W + 2, PART_H + 2, GLOW);
                graphics.outline(x, y, SIDE_W, PART_H, GLOW);
            } else if (over) graphics.outline(x + 1, y + 1, SIDE_W - 2, PART_H - 2, GLOW);
            picture(graphics, ORGANS + organ - 1 + (organ == Dish.THROAT ? facing : 0), x + 3, y + 2, used ? -1 : 0x60FFFFFF);
            graphics.text(font, getMessage(), x + 24, y + 2, chosen ? 0xFFEFFFFF : 0xFF2A251B, chosen);
            boolean dear = shown() != null && Dish.cost(organ) > shown().left();
            if (used) for (int i = 0; i < Dish.cost(organ); i++) marrow(graphics, x + 24 + i * 7, y + 12, dear ? 0xFFC0392B : chosen ? BONE : 0xFF5B513F);
        }
    }

    /** Easy strands do without some parts. */
    private boolean used(int organ) {
        return shown() != null && organ <= shown().dish().organs();
    }

    private final List<BoneButton> choices = new ArrayList<>();
    private final List<Part> parts = new ArrayList<>();
    private BoneButton pulse, clear, hint, research, understood;
    /** The strand in the big window, and how far its list and its text are scrolled. */
    private Strain selected = Strain.REAVER;
    /** Pixels, and what of it is already drawn: it glides. */
    private float scroll, scrolled;
    private long drawn;
    private boolean everScrolled, dragging;
    private float read;
    /** Told the server already. */
    private boolean briefed;
    private int held = Dish.BONE, facing;
    private @Nullable Playing playing;
    private int heardBeat;
    /** The dish after the moves the server has not answered yet. */
    private @Nullable Research asked;
    private long askedAt;

    public ResearcherScreen(ResearcherMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        // What is still to be found out first.
        for (Strain strain : Strain.values()) {
            if (Researcher.learned(inventory.player, strain)) continue;
            select(strain);
            break;
        }
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.scultech.research." + key, args);
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (W - font.width(title)) / 2;
        choices.clear();
        for (Strain strain : Strain.values()) {
            choices.add(addWidget(new Choice(strain)));
        }
        parts.clear();
        for (int organ = 1; organ <= Dish.THROAT; organ++) parts.add(addWidget(new Part(organ)));
        understood = addWidget(new BoneButton(leftPos + BRIEF_X + (BRIEF_W - SIDE_W) / 2, topPos + BRIEF_Y + BRIEF_H - 22, SIDE_W, 16, BUTTON, text("brief.done"), () -> {
            briefed = true;
            press(ResearcherMenu.BRIEFED);
            refresh();
        }));
        understood.glow = GLOW;
        scrolled = scroll;
        research = addWidget(new BoneButton(leftPos + LEFT_X, topPos + RESEARCH_Y, SIDE_W, 16, BUTTON, text("start"), () -> press(ResearcherMenu.START + selected.ordinal())));
        pulse = addWidget(new BoneButton(leftPos + RIGHT_X, topPos + PULSE_Y, SIDE_W, 16, BUTTON, text("pulse"), this::play));
        clear = addWidget(new BoneButton(leftPos + RIGHT_X, topPos + CLEAR_Y, SIDE_W, 16, BUTTON, text("clear"), this::empty));
        hint = addWidget(new BoneButton(leftPos + RIGHT_X, topPos + HINT_Y, SIDE_W, 16, BUTTON, text("hint"), () -> press(ResearcherMenu.HINT)));
        research.glow = pulse.glow = clear.glow = hint.glow = GLOW;
        refresh();
    }

    private void select(Strain strain) {
        selected = strain;
        read = 0F;
        int at = strain.ordinal() * LIST_STEP;
        scroll = Math.clamp(scroll, Math.max(0F, at + 16 - LIST_H), Math.min(at, most()));
    }

    /** How far the list can be scrolled. */
    private static float most() {
        return Math.max(0F, Strain.values().length * LIST_STEP - 2 - LIST_H);
    }

    private void scrollTo(float to) {
        float before = scroll;
        scroll = Math.clamp(to, 0F, most());
        if (scroll != before) everScrolled = true;
    }

    private int barHeight() {
        return Math.max(10, Math.round(LIST_H * LIST_H / (LIST_H + most())));
    }

    private void drag(double mouseY) {
        scrollTo((float) ((mouseY - topPos - LIST_Y - barHeight() / 2F) / Math.max(1, LIST_H - barHeight()) * most()));
        scrolled = scroll;
        refresh();
    }

    /** The first time a player has a dish in front of them. */
    private boolean briefing() {
        return !briefed && shown() != null && !Researcher.briefed(minecraft.player);
    }

    private void empty() {
        if (latest() instanceof Research research) ask(research.cleared(), ResearcherMenu.CLEAR);
    }

    private @Nullable Research latest() {
        return asked != null ? asked : menu.research();
    }

    private void ask(Research after, int id) {
        asked = after;
        askedAt = Util.getMillis();
        press(id);
        refresh();
    }

    private void press(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        minecraft.player.playSound(sound, volume, pitch);
    }

    // ---- state

    private @Nullable Research shown() {
        return playing != null ? playing.research : menu.research();
    }

    /** Looking at the strands. Also possible without a vial. */
    private boolean browsing() {
        return shown() == null;
    }

    /** Nothing can be changed while growth is on its way. */
    private boolean busy() {
        return playing != null && (playing.solved() || !playing.over());
    }

    private void play() {
        Research research = menu.research();
        if (research == null || busy() || asked != null || research.left() < 0) return;
        Dish.Pulse result = research.dish().pulse(research.layout());
        BitSet wrong = research.dish().wrong(result);
        playing = new Playing(research, result, wrong, Util.getMillis());
        heardBeat = 0;
        sound(SoundEvents.WARDEN_HEARTBEAT, 0.8F, 1.2F);
        press(ResearcherMenu.PULSE);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (asked != null && (asked.equals(menu.research()) || menu.research() == null || Util.getMillis() - askedAt > PATIENCE)) asked = null;
        if (playing != null) {
            hearBeats(playing);
            boolean gone = menu.vial().isEmpty(), changed = !playing.research.equals(menu.research());
            if (gone || (playing.solved() ? Util.getMillis() - playing.start > BEAT * playing.pulse.last() + REST : changed)) playing = null;
        }
        refresh();
    }

    private void hearBeats(Playing playing) {
        int now = Math.min((int) playing.beat(), playing.pulse.last() + 1);
        if (now <= heardBeat) return;
        heardBeat = now;
        if (now > playing.pulse.last()) {
            if (playing.solved()) sound(SoundEvents.SCULK_CATALYST_BLOOM, 1.2F, 1F);
            else sound(SoundEvents.SCULK_CLICKING_STOP, 1F, 0.6F);
            return;
        }
        boolean mark = false;
        for (int i = 0; i < Dish.CELLS; i++) mark |= playing.pulse.beat()[i] == now && "meh".indexOf(playing.research.dish().cell(i)) >= 0;
        sound(SoundEvents.SCULK_BLOCK_SPREAD, 0.25F, 0.8F + now * 0.04F);
        if (mark) sound(SoundEvents.SCULK_CLICKING, 0.7F, 1.4F);
    }

    /** Buttons follow what the server says, never the other way round. */
    private void refresh() {
        Research research = shown();
        boolean browsing = research == null, vial = menu.vial().is(Researcher.GENE_VIAL);
        for (int i = 0; i < choices.size(); i++) {
            int y = i * LIST_STEP - Math.round(scrolled);
            boolean listed = browsing && y > -16 && y < LIST_H;
            BoneButton choice = choices.get(i);
            choice.setY(topPos + LIST_Y + y);
            choice.set(listed, listed, Researcher.learned(minecraft.player, Strain.values()[i]) ? text("known") : null);
            choice.glow = GLOW;
        }
        this.research.set(browsing, browsing && vial, text(vial ? "start.hint" : menu.vial().isEmpty() ? "insert" : "done"));
        boolean dear = !browsing && research.left() < 0, briefing = briefing(), playable = !browsing && !briefing;
        for (Part part : parts) part.set(!browsing, used(part.organ), null);
        understood.set(briefing, briefing, null);
        pulse.set(playable, !browsing && !busy() && asked == null && !dear, text(dear ? "pulse.dear" : "pulse.hint"));
        clear.set(playable, !browsing && !busy() && !research.layout().equals(Dish.BARE), text("clear.hint"));
        int price = minecraft.player.hasInfiniteMaterials() ? 0 : ModConfig.SYNCED.researchHint.getAsInt();
        boolean none = menu.hintsLeft() == 0, poor = !Researcher.canPay(minecraft.player);
        hint.setMessage(price == 0 ? text("hint.free") : text("hint", price));
        hint.set(playable, !browsing && !busy() && asked == null && !none && !poor, none ? text("hint.none") : poor ? text("hint.poor", price) : text("hint.hint"));
        if (!browsing && held > research.dish().organs()) held = Dish.BONE;
    }

    private Component status() {
        Research research = shown();
        String law = research == null ? "" : research.dish().law().getSerializedName();
        if (playing != null && playing.over()) return playing.solved() ? text("solved") : text("failed." + law);
        if (research != null) return text("law." + law);
        return text(menu.vial().isEmpty() ? "insert" : menu.vial().is(Researcher.DNA_SAMPLE) ? "done" : "choose");
    }

    // ---- input

    private int heldOrgan() {
        return held == Dish.THROAT ? held + facing : held;
    }

    private int cellAt(double mouseX, double mouseY) {
        double x = mouseX - leftPos - DISH_X, y = mouseY - topPos - DISH_Y;
        return x < 0 || y < 0 || x >= DISH || y >= DISH ? -1 : (int) y / CELL * Dish.SIZE + (int) x / CELL;
    }

    /** 1 to 3, or 0. */
    private int organAt(double mouseX, double mouseY) {
        Research research = shown();
        for (Part part : parts) if (research != null && inside(mouseX, mouseY, LEFT_X, PART_Y + (part.organ - 1) * PART_STEP, SIDE_W, PART_H)) return part.organ;
        return 0;
    }

    private boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        double dx = mouseX - leftPos - x, dy = mouseY - topPos - y;
        return dx >= 0 && dy >= 0 && dx < w && dy < h;
    }

    private void hold(int organ) {
        if (organ == held && organ == Dish.THROAT) turn(1);
        held = organ;
        sound(SoundEvents.SLIME_SQUISH_SMALL, 0.4F, 1.2F);
    }

    private void turn(int by) {
        facing = Math.floorMod(facing + by, 4);
        sound(SoundEvents.SCULK_CLICKING, 0.3F, 1.6F);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (browsing() && event.isLeftMouse() && inside(event.x(), event.y(), BAR_X - 1, LIST_Y, BAR_W + 2, LIST_H)) {
            dragging = true;
            drag(event.y());
            return true;
        }
        if (briefing() && inside(event.x(), event.y(), BRIEF_X, BRIEF_Y, BRIEF_W, BRIEF_H)) {
            if (understood.isMouseOver(event.x(), event.y())) super.mouseClicked(event, doubleClick);
            return true;
        }
        Research research = latest();
        int cell = cellAt(event.x(), event.y());
        if (research == null || cell < 0 || !menu.getCarried().isEmpty()) return super.mouseClicked(event, doubleClick);
        if (busy() || !event.isLeftMouse() && !event.isRightMouse()) return true;
        int there = Dish.organ(research.layout(), cell);
        if (event.isRightMouse() && there == Dish.NONE) {
            if (held == Dish.THROAT) turn(1);
            return true;
        }
        int wanted = event.isRightMouse() || there == heldOrgan() ? Dish.NONE : heldOrgan();
        research.with(cell, wanted).ifPresentOrElse(after -> {
            sound(SoundEvents.SLIME_SQUISH_SMALL, 0.6F, wanted == Dish.NONE ? 0.7F : 1F);
            ask(after, ResearcherMenu.PLACE + cell * ResearcherMenu.ORGANS + wanted);
        }, () -> sound(SoundEvents.SCULK_CLICKING_STOP, 0.5F, 1.4F));
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        drag(event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (!browsing() && held == Dish.THROAT && scrollY != 0 && (cellAt(x, y) >= 0 || organAt(x, y) == Dish.THROAT)) {
            turn(scrollY > 0 ? -1 : 1);
            return true;
        }
        if (browsing() && scrollY != 0) {
            if (inside(x, y, LEFT_X, LIST_Y, SIDE_W, LIST_H)) {
                scrollTo(scroll - (float) Math.signum(scrollY) * LIST_STEP);
                refresh();
                return true;
            }
            if (inside(x, y, ABOUT_X, WINDOW_Y, ABOUT_W, WINDOW_H)) {
                read = Math.clamp(read - (float) scrollY * LINE * 2, 0F, tooLong());
                return true;
            }
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (shown() != null && event.key() == InputConstants.KEY_R) {
            if (held == Dish.THROAT) turn(event.hasShiftDown() ? -1 : 1);
            return true;
        }
        return super.keyPressed(event);
    }

    // ---- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        Research research = shown();
        graphics.blit(GuiPipeline.TEXTURED, research != null ? BACK : BROWSE, leftPos, topPos, 0, 0, W, H, 512, 256);
        if (research == null) {
            browse(graphics);
            return;
        }
        dish(graphics, research);
        for (Part part : parts) part.draw(graphics);
        if (briefing()) {
            brief(graphics);
            return;
        }
        pulse.draw(graphics);
        clear.draw(graphics);
        hint.draw(graphics);
    }

    // ---- the strands

    private void browse(GuiGraphicsExtractor graphics) {
        list(graphics);
        research.draw(graphics);

        int x = leftPos + MODEL_X, y = topPos + WINDOW_Y;
        graphics.enableScissor(x, y, x + MODEL_W, y + WINDOW_H);
        StrandPreview.draw(graphics, selected, Genome.DEFAULT_COLOUR, x, y + 10, x + MODEL_W, y + WINDOW_H, 40F);
        graphics.disableScissor();
        Component name = SymbioteItem.name(selected);
        graphics.text(font, name, x + (MODEL_W - font.width(name)) / 2, y + 4, GLOW, true);

        x = leftPos + ABOUT_X;
        graphics.enableScissor(x, y + 2, x + ABOUT_W, y + WINDOW_H - 2);
        int line = y + 5 - Math.round(read);
        for (var part : about()) {
            graphics.text(font, part, x + 5, line, BONE, true);
            line += LINE;
        }
        graphics.disableScissor();
        float over = tooLong();
        if (over > 0F) {
            int bar = Math.round((WINDOW_H - 4) * (WINDOW_H / (WINDOW_H + over))), at = y + 2 + Math.round((WINDOW_H - 4 - bar) * read / over);
            graphics.fill(x + ABOUT_W - 2, at, x + ABOUT_W - 1, at + bar, FAINT);
        }
    }

    private void list(GuiGraphicsExtractor graphics) {
        long now = Util.getMillis();
        float pull = 1F - (float) Math.exp(-Math.min(200, now - drawn) / 45F);
        drawn = now;
        scrolled = Math.abs(scroll - scrolled) < 0.5F ? scroll : scrolled + (scroll - scrolled) * pull;
        int x = leftPos + LEFT_X, y = topPos + LIST_Y;
        graphics.enableScissor(x - 1, y - 1, x + CHOICE_W + 1, y + LIST_H);
        for (int i = 0; i < choices.size(); i++) {
            BoneButton choice = choices.get(i);
            choice.setY(y + i * LIST_STEP - Math.round(scrolled));
            if (!choice.isActive()) continue;
            choice.draw(graphics);
            if (i == selected.ordinal()) {
                graphics.outline(choice.getX() - 1, choice.getY() - 1, CHOICE_W + 2, 18, GLOW);
                graphics.outline(choice.getX(), choice.getY(), CHOICE_W, 16, GLOW);
            }
            if (Researcher.learned(minecraft.player, Strain.values()[i])) tick(graphics, choice.getX() + CHOICE_W - 11, choice.getY() + 4);
        }
        // It fades out where it goes on.
        if (scrolled > 0F) graphics.fillGradient(x - 1, y - 1, x + CHOICE_W + 1, y + 7, 0xE0081419, 0x00081419);
        if (scrolled < most()) graphics.fillGradient(x - 1, y + LIST_H - 9, x + CHOICE_W + 1, y + LIST_H, 0x00081419, 0xE0081419);
        graphics.disableScissor();
        if (most() <= 0F) return;
        int bar = leftPos + BAR_X, tall = barHeight(), at = y + Math.round((LIST_H - tall) * scrolled / most());
        boolean lit = dragging || inside(graphics.mouseX(), graphics.mouseY(), BAR_X - 1, LIST_Y, BAR_W + 2, LIST_H);
        graphics.fill(bar - 1, y - 1, bar + BAR_W + 1, y + LIST_H + 1, 0xFF7E735A);
        graphics.fill(bar, y, bar + BAR_W, y + LIST_H, 0xFF05090C);
        graphics.fill(bar, at, bar + BAR_W, at + tall, lit ? GLOW : BONE);
        graphics.fill(bar + BAR_W - 1, at, bar + BAR_W, at + tall, 0x50000000);
        graphics.fill(bar, at + tall - 1, bar + BAR_W, at + tall, 0x50000000);
        if (everScrolled || scroll >= most()) return;
        int middle = x + CHOICE_W / 2, down = y + LIST_H + 2 + Math.round(1.5F + 1.5F * Mth.sin(now * 0.006F));
        for (int i = 0; i < 6; i++) graphics.fill(middle - 7 + i, down + i - 1, middle + 7 - i, down + i + 1, 0xFF05090C);
        for (int i = 0; i < 5; i++) graphics.fill(middle - 5 + i, down + i, middle + 5 - i, down + i + 1, GLOW);
    }

    /** What the selected strand is, can do and changes, in lines that fit the window. */
    private List<FormattedCharSequence> about() {
        String key = "gui.scultech.strain." + selected.getSerializedName() + ".";
        List<Component> all = new ArrayList<>();
        if (Researcher.learned(minecraft.player, selected)) all.add(text("known").copy().withColor(RIGHT));
        all.add(Component.translatable(key + "short"));
        all.add(Component.translatable(key + "skills").withColor(GLOW));
        all.add(Component.translatable("gui.scultech.strain.both.skills").withColor(GLOW));
        // Vanilla's blue is made for tooltips and too dark here.
        for (Component stat : FormStat.lines(selected.form())) all.add(stat.copy().withColor(stat.getStyle().getColor() != null && stat.getStyle().getColor().getValue() == 0xFF5555 ? WARNING : STAT));
        all.add(Component.translatable(key + "weak").withColor(WARNING));
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component part : all) lines.addAll(font.split(part, ABOUT_W - 10));
        return lines;
    }

    /** By how many pixels the text is higher than its window. */
    private float tooLong() {
        return Math.max(0, about().size() * LINE + 8 - WINDOW_H);
    }

    private static void tick(GuiGraphicsExtractor graphics, int x, int y) {
        for (int i = 0; i < 7; i++) {
            int at = y + (i < 3 ? 3 + i : 7 - i);
            graphics.fill(x + i, at, x + i + 1, at + 3, 0xFF1E5A12);
            graphics.fill(x + i, at, x + i + 1, at + 2, 0xFF3FAE1E);
        }
    }

    // ---- the dish

    private static void picture(GuiGraphicsExtractor graphics, int picture, int x, int y, int colour) {
        graphics.blit(GuiPipeline.TEXTURED, CELLS, x, y, picture * CELL, 0, CELL, CELL, PICTURES * CELL, CELL, colour);
    }

    private static int brood(int number) {
        return BROODS[Math.floorMod(number, BROODS.length)];
    }

    private static int picture(Dish dish, int cell) {
        return switch (dish.cell(cell)) {
            case Dish.STONE -> STONE;
            case Dish.CATALYST -> CATALYST;
            case Dish.HOLLOW -> HOLLOW;
            case Dish.EAR -> EAR;
            case Dish.HOST -> HOST;
            case Dish.MARK -> switch (dish.law()) {
                case TOGETHER -> CLAW;
                case IN_ORDER -> PREY;
                case ON_THE_BEAT -> BELL;
                case BROODS -> CORPSE;
                case ANCHORS -> ANCHOR + dish.number(cell);
            };
            default -> FLESH;
        };
    }

    private void dish(GuiGraphicsExtractor graphics, Research research) {
        Dish dish = research.dish();
        float time = Util.getMillis() % 3_600_000 / 50F, beat = playing == null ? 0F : playing.beat();
        boolean over = playing != null && playing.over();
        int hovered = busy() || !menu.getCarried().isEmpty() ? -1 : cellAt(graphics.mouseX(), graphics.mouseY());
        for (int i = 0; i < Dish.CELLS; i++) {
            int x = leftPos + DISH_X + i % Dish.SIZE * CELL, y = topPos + DISH_Y + i / Dish.SIZE * CELL, picture = picture(dish, i), organ = Dish.organ(research.layout(), i);
            if (picture != HOLLOW && picture != STONE) picture(graphics, FLESH + (i * 7 + i / 5) % 2, x, y, -1);
            if (playing != null && playing.pulse.beat()[i] > 0) growth(graphics, playing.pulse, i, x, y, beat);
            boolean brood = dish.law() == Law.BROODS && (picture == HOST || picture == CORPSE);
            if (picture != FLESH) picture(graphics, picture, x, y, brood ? brood(dish.number(i)) : -1);
            if (picture == CATALYST) {
                float light = playing != null && !over ? 1F : 0.35F + 0.2F * Mth.sin(time * 0.1F);
                graphics.fill(x + 5, y + 5, x + 11, y + 11, ARGB.color(light * 0.6F, GLOW));
            }
            if (organ != Dish.NONE) picture(graphics, ORGANS + organ - 1, x, y, -1);
            int shown = Dish.organ(research.hints(), i);
            if (shown != Dish.NONE && !busy()) {
                // Paid for: the organ that belongs here, until it is there. Then only its corners.
                float light = 0.7F + 0.3F * Mth.sin(time * 0.15F);
                if (shown != organ) {
                    graphics.fill(x, y, x + CELL, y + CELL, ARGB.color(0.35F * light, RIGHT));
                    picture(graphics, ORGANS + shown - 1, x, y, ARGB.color(0.75F * light, 0xFFFFFF));
                    graphics.outline(x, y, CELL, CELL, ARGB.color(light, RIGHT));
                } else {
                    for (int k = 0; k < 4; k++) {
                        int cx = x + (k % 2) * (CELL - 3), cy = y + k / 2 * (CELL - 3);
                        graphics.fill(cx, cy + (k < 2 ? 0 : 2), cx + 3, cy + (k < 2 ? 1 : 3), RIGHT);
                        graphics.fill(cx + (k % 2 == 0 ? 0 : 2), cy, cx + (k % 2 == 0 ? 1 : 3), cy + 3, RIGHT);
                    }
                }
            }
            if (dish.cell(i) == Dish.MARK && (dish.law() == Law.IN_ORDER || dish.law() == Law.ON_THE_BEAT)) label(graphics, dish.number(i), x + 1, y + 1, BONE);
            if (over && playing.pulse.beat()[i] > 0) {
                String number = Integer.toString(playing.pulse.beat()[i]);
                boolean judged = "meh".indexOf(dish.cell(i)) >= 0;
                label(graphics, playing.pulse.beat()[i], x + CELL - 1 - Tiny.width(number), y + CELL - 6, !judged ? 0xFFB9D6D6 : playing.wrong.get(i) ? WARNING : RIGHT);
            }
            if (over && playing.wrong.get(i)) graphics.outline(x, y, CELL, CELL, ARGB.color(0.65F + 0.35F * Mth.sin(time * 0.35F), WARNING));
            if (i == hovered && dish.cell(i) == Dish.FLESH) {
                boolean fits = organ == heldOrgan() || research.with(i, heldOrgan()).isPresent();
                if (organ == Dish.NONE && fits) picture(graphics, ORGANS + heldOrgan() - 1, x, y, 0x90FFFFFF);
                graphics.outline(x, y, CELL, CELL, fits ? BONE : WARNING);
            }
        }
    }

    /** With a shadow all around, or nobody could read it on the growth. */
    private static void label(GuiGraphicsExtractor graphics, int number, int x, int y, int colour) {
        String text = Integer.toString(number);
        graphics.fill(x - 1, y - 1, x + Tiny.width(text) + 1, y + 6, 0xB005090C);
        Tiny.draw(graphics, text, x, y, colour);
    }

    /** Creeps in from the side it came from, and is there on its beat. */
    private static void growth(GuiGraphicsExtractor graphics, Dish.Pulse pulse, int cell, int x, int y, float now) {
        float part = Math.clamp(now - pulse.beat()[cell] + 1F, 0F, 1F);
        int wide = Math.round(CELL * part), from = pulse.from()[cell];
        if (wide == 0 || from < 0) return;
        int dx = Integer.signum(cell % Dish.SIZE - from % Dish.SIZE), dy = Integer.signum(cell / Dish.SIZE - from / Dish.SIZE);
        graphics.enableScissor(dx < 0 ? x + CELL - wide : x, dy < 0 ? y + CELL - wide : y, dx > 0 ? x + wide : x + CELL, dy > 0 ? y + wide : y + CELL);
        int owner = pulse.owner()[cell];
        float fresh = Math.clamp(1F - (now - pulse.beat()[cell]) / 3F, 0F, 1F);
        if (owner == Dish.SCAR) picture(graphics, SCAR, x, y, -1);
        else picture(graphics, GROWTH, x, y, ARGB.srgbLerp(fresh * 0.6F, ARGB.srgbLerp(0.25F, brood(owner), 0xFF0C1C22), -1));
        graphics.disableScissor();
    }

    /** Over the dish, with the parts beside it lit up. */
    private void brief(GuiGraphicsExtractor graphics) {
        int x = leftPos + BRIEF_X, y = topPos + BRIEF_Y, line = y + 8;
        graphics.fill(x, y, x + BRIEF_W, y + BRIEF_H, 0xFFD8CEB2);
        graphics.fill(x + 1, y + 1, x + BRIEF_W - 1, y + BRIEF_H - 1, 0xFF7E735A);
        graphics.fill(x + 2, y + 2, x + BRIEF_W - 2, y + BRIEF_H - 2, 0xFF081419);
        for (int i = 0; i < 4; i++) {
            for (FormattedCharSequence part : font.split(text("brief." + i).copy().withColor(i == 0 ? GLOW : BONE), BRIEF_W - 18)) {
                graphics.text(font, part, x + 9, line, -1, true);
                line += LINE + 1;
            }
            line += 3;
        }
        float light = 0.55F + 0.45F * Mth.sin(Util.getMillis() * 0.006F);
        graphics.outline(leftPos + LEFT_X - 3, topPos + PART_Y - 3, SIDE_W + 6, Dish.THROAT * PART_STEP + 4, ARGB.color(light, RIGHT));
        understood.draw(graphics);
    }

    /** One bead of marrow, 5 x 6. */
    private static void marrow(GuiGraphicsExtractor graphics, int x, int y, int colour) {
        graphics.fill(x + 1, y, x + 4, y + 6, colour);
        graphics.fill(x, y + 1, x + 5, y + 5, colour);
        graphics.fill(x + 1, y + 1, x + 2, y + 3, 0xFFFFFFFF);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, title, titleLabelX, titleLabelY, BONE, true);
        Component status = status();
        int colour = playing != null && playing.over() ? playing.solved() ? RIGHT : WARNING : ARGB.srgbLerp(0.35F, GLOW, -1);
        graphics.text(font, status, (W - font.width(status)) / 2, STATUS_Y, colour, true);
        Research research = shown();
        if (research == null) return;
        Component name = SymbioteItem.name(research.strain());
        graphics.text(font, name, LEFT_X + (SIDE_W - font.width(name)) / 2, 42, GLOW, true);
        if (held == Dish.THROAT) graphics.text(font, text("turn"), LEFT_X + (SIDE_W - font.width(text("turn"))) / 2, PART_Y + 3 * PART_STEP + 1, FAINT, true);
        if (briefing()) return;
        int middle = RIGHT_X + SIDE_W / 2;
        Component marrow = text("marrow");
        graphics.text(font, marrow, middle - font.width(marrow) / 2, 22, FAINT, true);
        String left = research.left() + " / " + research.marrow();
        graphics.text(font, left, middle - font.width(left) / 2, 33, research.left() > 0 ? BONE : WARNING, true);
        if (playing != null) {
            Component beat = text("beat", Math.clamp((int) playing.beat(), 0, playing.pulse.last()));
            graphics.text(font, beat, middle - font.width(beat) / 2, 56, GLOW, true);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (menu.getCarried().isEmpty()) tooltips(graphics);
    }

    private void tooltips(GuiGraphicsExtractor graphics) {
        int mx = graphics.mouseX(), my = graphics.mouseY();
        List<BoneButton> buttons = new ArrayList<>(choices);
        buttons.addAll(List.of(pulse, clear, hint, this.research));
        for (BoneButton button : buttons) {
            if (button.hint != null && inside(mx, my, button.getX() - leftPos, button.getY() - topPos, button.getWidth(), button.getHeight())) tooltip(graphics, null, button.hint);
        }
        Research research = shown();
        if (research == null) {
            // Only over the names of the abilities, or it would hide the rest.
            int known = Researcher.learned(minecraft.player, selected) ? 1 : 0;
            if (inside(mx, my, ABOUT_X, WINDOW_Y, ABOUT_W, WINDOW_H) && inside(mx, my, ABOUT_X, WINDOW_Y + 5 + (1 + known) * LINE - Math.round(read), ABOUT_W, 2 * LINE)) graphics.setComponentTooltipForNextFrame(font, StrandPreview.abilities(selected, GLOW), mx, my);
            return;
        }
        int organ = organAt(mx, my), cell = cellAt(mx, my);
        if (organ == 0 && briefing()) return;
        if (inside(mx, my, RIGHT_X, 20, SIDE_W, 24)) tooltip(graphics, text("marrow"), text("marrow.hint"));
        if (organ > 0) tooltip(graphics, text("organ." + organ, Dish.cost(organ)), used(organ) ? text("organ." + organ + ".hint") : text("part.unused"));
        else if (cell >= 0) {
            char kind = research.dish().cell(cell);
            int number = research.dish().number(cell);
            String law = research.dish().law().getSerializedName();
            switch (kind) {
                case Dish.STONE -> tooltip(graphics, text("cell.stone"), text("cell.stone.hint"));
                case Dish.CATALYST -> tooltip(graphics, text("cell.catalyst"), text("cell.catalyst.hint"));
                case Dish.HOLLOW -> tooltip(graphics, text("cell.hollow"), text("cell.hollow.hint"));
                case Dish.EAR -> tooltip(graphics, text("cell.ear"), text("cell.ear.hint"));
                case Dish.HOST -> tooltip(graphics, text("cell.host"), text("cell.host.hint"));
                case Dish.MARK -> tooltip(graphics, text("cell." + law, number), research.dish().law() == Law.ANCHORS ? text("cell.anchors.hint", text("side." + number)) : text("cell." + law + ".hint", number));
                default -> {}
            }
        }
    }

    private void tooltip(GuiGraphicsExtractor graphics, @Nullable Component head, Component body) {
        var lines = new ArrayList<>(head == null ? List.of() : font.split(head, 170));
        lines.addAll(font.split(head == null ? body : body.copy().withStyle(ChatFormatting.GRAY), 170));
        graphics.setTooltipForNextFrame(font, lines, graphics.mouseX(), graphics.mouseY());
    }
}
