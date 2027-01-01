package dev.scultech.client.guide;

import net.minecraft.util.ARGB;
import dev.scultech.client.gui.StrandPreview;
import dev.scultech.form.FormType;
import dev.scultech.form.Strain;
import dev.scultech.silt.SculTechItem;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.RecipesFromServer;
import dev.scultech.client.gui.ModButton;
import dev.scultech.gantry.SuitSection;
import dev.scultech.guide.Guide;
import dev.scultech.guide.GuideRecipes;
import dev.scultech.machine.CrystalRecipe;
import dev.scultech.machine.MachineRecipe;
import dev.scultech.machine.Machines;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import org.jspecify.annotations.Nullable;

/** Left cover: riveted iron with the chapters. Right cover: grown over, with the page. A page that is too long for the window continues on the next sheet. */
public final class GuideScreen extends Screen {
    private static final int TEXT = 0xFFC3CDD1, COPPER = 0xFFEBA673, GLOW = 0xFF5FDDE4, GREY = 0xFF7F8D97, AMBER = 0xFFFFB23E;
    private static final int LINE = 10, CELL = 18, SPINE = 14, MARGIN = 12, MORE = 9;
    private static final Identifier TECH = SculTech.id("guide/tech"), SCULK = SculTech.id("guide/sculk"), HINGE = SculTech.id("guide/spine"),
            VEINS_TOP = SculTech.id("guide/veins_top"), VEINS_BOTTOM = SculTech.id("guide/veins_bottom");

    /** Where the reader left off. */
    private static Guide.Page last = Guide.PAGES.getFirst();
    private static int lastSheet;
    /** The row at the top of the list. */
    private static int firstRow;
    /** Bring the open page into view, unless the reader moves the list themselves. */
    private boolean follow = true;

    /** Something of a fixed height in the text column. keep: never alone at the end of a sheet. */
    private record Block(int height, boolean keep, Drawing drawing) {}

    private interface Drawing {
        void draw(GuiGraphicsExtractor graphics, int x, int y);
    }

    private final Deque<Guide.Page> visited = new ArrayDeque<>();
    private Guide.Page page;
    private int sheet;
    private List<List<Block>> sheets = List.of();
    private List<GuideRecipes.Shown> recipes = List.of();
    private int left, top, bookWidth, bookHeight, split, textX, textWidth, fullWidth, modelWidth;
    /** The item under the mouse in this frame. */
    private ItemStack hovered = ItemStack.EMPTY;
    private double scrolled;

    public GuideScreen(Guide.@Nullable Page wanted) {
        super(Component.translatable("item.scultech.guide_book"));
        page = wanted == null ? last : wanted;
        sheet = wanted == null ? lastSheet : 0;
    }

    public Guide.Page page() {
        return page;
    }

    /** With a way back. */
    public void show(Guide.Page wanted) {
        if (wanted == page) return;
        visited.push(page);
        turnTo(wanted, 0);
    }

    private void turnTo(Guide.Page wanted, int wantedSheet) {
        page = wanted;
        sheet = wantedSheet;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN));
        rebuildWidgets();
    }

    /** One sheet on or back, over the ends of pages and chapters. */
    private void turn(int way) {
        if (sheet + way >= 0 && sheet + way < sheets.size()) turnTo(page, sheet + way);
        else {
            int next = Guide.PAGES.indexOf(page) + way;
            if (next >= 0 && next < Guide.PAGES.size()) turnTo(Guide.PAGES.get(next), way > 0 ? 0 : Integer.MAX_VALUE);
        }
    }

    private void back() {
        if (!visited.isEmpty()) turnTo(visited.pop(), 0);
    }

    // ---- layout

    @Override
    protected void init() {
        bookWidth = Math.min(width - 12, 400);
        bookHeight = Math.min(height - 10, 236);
        left = (width - bookWidth) / 2;
        top = (height - bookHeight) / 2;
        split = left + (bookWidth < 360 ? 120 : 132);
        textX = split + SPINE / 2 + MARGIN;
        textWidth = left + bookWidth - MARGIN - textX;
        modelWidth = page.model() == null ? 0 : textWidth * 2 / 5;
        fullWidth = textWidth;
        if (modelWidth > 0) textWidth -= modelWidth + 6;
        layOut();
        sheet = Math.clamp(sheet, 0, sheets.size() - 1);
        last = page;
        lastSheet = sheet;

        list();
        int bottom = top + bookHeight - 21;
        if (!visited.isEmpty()) addRenderableWidget(new Entry(textX - 4, bottom, font.width(CommonComponents.GUI_BACK) + 8, 12, CommonComponents.GUI_BACK, ItemStack.EMPTY, this::back, false, false, false));
        int index = Guide.PAGES.indexOf(page);
        if (index > 0 || sheet > 0) addRenderableWidget(new Arrow(textX + fullWidth - 58, bottom, -1));
        if (index < Guide.PAGES.size() - 1 || sheet < sheets.size() - 1) addRenderableWidget(new Arrow(textX + fullWidth - 14, bottom, 1));
    }

    /** Something in the list on the left, and the page it opens. A chapter with a single page is that page. depth: 0 chapters, 1 their pages and the suits, 2 pages of a suit. */
    private record Row(int depth, Component title, Supplier<ItemStack> icon, Guide.Page page, boolean alive, boolean current) {
        int height() {
            return depth == 0 ? 16 : 13;
        }
    }

    /** Chapters, and the pages of the open one. The tab of the suits opens to its suits. Only whole rows are shown, the arrows and the wheel move the list. */
    private void list() {
        List<Row> rows = new ArrayList<>();
        int open = 0, current = 0;
        boolean suits = Guide.chapterOf(page).suit(), tab = false;
        for (Guide.Chapter chapter : Guide.CHAPTERS) {
            boolean here = chapter.pages().contains(page);
            if (chapter.suit() && !tab) {
                tab = true;
                if (suits) open = rows.size();
                rows.add(new Row(0, Component.translatable("guide.scultech.chapter." + Guide.SUITS), chapter.icon(), chapter.pages().getFirst(), false, suits));
            }
            if (chapter.suit() && !suits) continue;
            int depth = chapter.suit() ? 1 : 0;
            if (here) {
                current = rows.size();
                if (depth == 0) open = current;
            }
            rows.add(new Row(depth, chapter.title(), chapter.icon(), chapter.pages().getFirst(), chapter.alive(), here));
            if (!here || chapter.pages().size() == 1) continue;
            for (Guide.Page each : chapter.pages()) {
                if (each == page) current = rows.size();
                rows.add(new Row(depth + 1, each.title(), each.icon(), each, chapter.alive(), each == page));
            }
        }
        int y = top + 25, end = top + bookHeight - 9;
        boolean all = shown(rows, 0, end - y) == rows.size();
        if (!all) {
            y += MORE;
            end -= MORE;
        }
        int room = end - y, most = 0;
        while (most < rows.size() - 1 && shown(rows, most, room) < rows.size()) most++;
        if (follow) { // the open chapter as a whole if it fits, and the open page always
            int after = open + 1;
            while (after < rows.size() && rows.get(after).depth > 0) after++;
            while (firstRow < open && shown(rows, firstRow, room) < after) firstRow++;
            while (firstRow < current && shown(rows, firstRow, room) <= current) firstRow++;
            firstRow = Math.min(firstRow, open == current || shown(rows, open, room) > current ? open : current);
        }
        follow = true;
        firstRow = Math.clamp(firstRow, 0, most);
        int last = shown(rows, firstRow, room);
        if (firstRow > 0) addRenderableWidget(new More(left + 9, top + 25, split - left - 20, -1));
        if (last < rows.size()) addRenderableWidget(new More(left + 9, end, split - left - 20, 1));
        for (Row row : rows.subList(firstRow, last)) {
            int in = 6 * row.depth;
            addRenderableWidget(new Entry(left + 9 + in, y, split - left - 20 - in, row.height() - 1, row.title, row.icon.get(), () -> show(row.page), row.alive, row.depth == 0, row.current));
            y += row.height();
        }
    }

    /** The row after the last one that fits, from this one on. */
    private static int shown(List<Row> rows, int from, int room) {
        int at = from;
        for (int used = 0; at < rows.size() && (used += rows.get(at).height()) <= room; at++) {}
        return at;
    }

    private void scroll(int way) {
        firstRow += way;
        follow = false;
        rebuildWidgets();
    }

    @Override
    protected void setInitialFocus() {
        // Rebuilt after every step: someone who reads with the keyboard stays where they were in the list.
        if (!minecraft.getLastInputType().isKeyboard()) return;
        children().stream().filter(child -> child instanceof Entry entry && entry.current).reduce((first, second) -> second).ifPresent(this::setInitialFocus);
    }

    private void layOut() {
        boolean alive = Guide.chapterOf(page).alive();
        List<Block> blocks = new ArrayList<>();
        Guide.Kind before = null;
        for (Guide.Line line : Guide.lines(page)) {
            switch (line.kind()) {
                case HEADING -> heading(blocks, line.text(), alive);
                case SECTIONS -> sections(blocks);
                case MADE -> made(blocks);
                default -> {
                    if (before == Guide.Kind.POINT && line.kind() == Guide.Kind.TEXT) blocks.add(gap(3));
                    int indent = line.kind() == Guide.Kind.POINT ? 8 : 0;
                    boolean first = true;
                    for (var words : font.split(line.text(), textWidth - indent)) {
                        boolean mark = first && indent > 0;
                        blocks.add(new Block(LINE, false, (graphics, x, y) -> {
                            if (mark) graphics.fill(x + 1, y + 2, x + 4, y + 5, alive ? GLOW : AMBER);
                            graphics.text(font, words, x + indent, y, TEXT, false);
                        }));
                        first = false;
                    }
                    blocks.add(gap(indent > 0 ? 2 : 4));
                }
            }
            before = line.kind();
        }
        recipes(blocks, alive);

        int room = bookHeight - 40 - 24;
        sheets = new ArrayList<>();
        List<Block> now = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < blocks.size(); i++) {
            Block block = blocks.get(i);
            int needs = block.height + (block.keep && i + 1 < blocks.size() ? blocks.get(i + 1).height : 0);
            if (used + needs > room && !now.isEmpty() && block.drawing != null) {
                sheets.add(now);
                now = new ArrayList<>();
                used = 0;
            }
            if (now.isEmpty() && block.drawing == null) continue; // no gap at the top
            now.add(block);
            used += block.height;
        }
        if (!now.isEmpty() || sheets.isEmpty()) sheets.add(now);
    }

    private static Block gap(int height) {
        return new Block(height, false, null);
    }

    private void heading(List<Block> blocks, Component text, boolean alive) {
        blocks.add(gap(3));
        blocks.add(new Block(LINE + 3, true, (graphics, x, y) -> graphics.text(font, text, x, y, alive ? GLOW : COPPER, false)));
    }

    private void sections(List<Block> blocks) {
        for (SuitSection section : SuitSection.of(page.suit())) {
            List<ItemStack> needs = new ArrayList<>();
            for (SuitSection.Supply supply : SuitSection.Supply.of(section.suit)) if (section.needs(supply) > 0) needs.add(new ItemStack(supply.example(), section.needs(supply)));
            blocks.add(new Block(CELL + 1, false, (graphics, x, y) -> {
                graphics.text(font, section.title(), x, y + 5, TEXT, false);
                for (int i = 0; i < needs.size(); i++) cell(graphics, needs.get(i), x + textWidth - (needs.size() - i) * (CELL + 1), y);
            }));
        }
        blocks.add(gap(4));
    }

    /** What the machine of this page makes, and what each takes. */
    private void made(List<Block> blocks) {
        Item machine = page.items().getFirst();
        List<? extends RecipeHolder<? extends MachineRecipe>> all = machine == Machines.ICHOR_GEODE_ITEM.get() ? CrystalRecipe.all(RecipesFromServer.get())
                : machine == Machines.CORE_DRILL_ITEM.get() ? RecipesFromServer.ores() : List.copyOf(RecipesFromServer.get().byType(Machines.FOCUSING.get()));
        List<ItemStack> stacks = new ArrayList<>();
        List<Component> prices = new ArrayList<>();
        for (var recipe : all) {
            ItemStack stack = recipe.value().result().create();
            if (stacks.stream().anyMatch(known -> ItemStack.matches(known, stack))) continue; // made in two ways
            stacks.add(stack);
            prices.add(RecipesFromServer.price(recipe.value()));
        }
        int wide = CELL + 14 + prices.stream().mapToInt(font::width).max().orElse(0), columns = Math.max(1, textWidth / wide);
        for (int from = 0; from < stacks.size(); from += columns) {
            int first = from, end = Math.min(from + columns, stacks.size());
            blocks.add(new Block(CELL + 1, false, (graphics, x, y) -> {
                for (int i = first; i < end; i++) {
                    cell(graphics, stacks.get(i), x + (i - first) * wide, y);
                    graphics.text(font, prices.get(i), x + (i - first) * wide + CELL + 4, y + 5, TEXT, false);
                }
            }));
        }
        blocks.add(gap(4));
    }

    /** How the items that belong to this page are made, as many next to each other as fit. */
    private void recipes(List<Block> blocks, boolean alive) {
        recipes = GuideRecipes.known;
        ContextMap context = SlotDisplayContext.fromLevel(minecraft.level);
        List<GuideRecipes.Shown> ours = new ArrayList<>();
        for (Item item : page.items()) {
            if (Guide.pageOf(item) != page) continue;
            for (GuideRecipes.Shown recipe : recipes) if (recipe.out().resolveForFirstStack(context).is(item)) ours.add(recipe);
        }
        if (ours.isEmpty()) return;
        heading(blocks, Component.translatable(ours.size() > 1 ? "guide.scultech.recipes" : "guide.scultech.recipe"), alive);
        for (int from = 0; from < ours.size(); ) {
            int to = from, wide = 0, high = 0;
            for (; to < ours.size() && (to == from || wide + width(ours.get(to)) <= textWidth); to++) {
                wide += width(ours.get(to)) + 12;
                high = Math.max(high, Math.max(rows(ours.get(to)) * CELL, stationed(now(ours.get(to).station(), context)) ? 40 : 0)); // room for the station above the arrow
            }
            List<GuideRecipes.Shown> row = List.copyOf(ours.subList(from, to));
            int height = high;
            blocks.add(new Block(height, false, (graphics, x, y) -> {
                for (GuideRecipes.Shown recipe : row) {
                    recipe(graphics, recipe, context, x, y + (height - rows(recipe) * CELL) / 2);
                    x += width(recipe) + 12;
                }
            }));
            blocks.add(gap(6));
            from = to;
        }
    }

    /** Made somewhere else than in the crafting grid everybody expects. */
    private static boolean stationed(ItemStack station) {
        return !station.isEmpty() && !station.is(Items.CRAFTING_TABLE);
    }

    private static int rows(GuideRecipes.Shown recipe) {
        return Math.ceilDiv(recipe.in().size(), recipe.columns());
    }

    private static int width(GuideRecipes.Shown recipe) {
        return recipe.columns() * CELL + 22 + CELL;
    }

    // ---- drawing

    private void recipe(GuiGraphicsExtractor graphics, GuideRecipes.Shown recipe, ContextMap context, int x, int y) {
        for (int i = 0; i < recipe.in().size(); i++) cell(graphics, now(recipe.in().get(i), context), x + i % recipe.columns() * CELL, y + i / recipe.columns() * CELL);
        int middle = y + rows(recipe) * CELL / 2, arrow = x + recipe.columns() * CELL + 4;
        ItemStack station = now(recipe.station(), context);
        if (stationed(station)) {
            graphics.item(station, arrow - 1, middle - 19);
            hover(graphics, station, arrow - 1, middle - 19);
        }
        graphics.fill(arrow, middle - 1, arrow + 9, middle + 1, GREY);
        for (int i = 0; i < 4; i++) graphics.fill(arrow + 9 + i, middle - 4 + i, arrow + 10 + i, middle + 4 - i, GREY);
        cell(graphics, now(recipe.out(), context), arrow + 18, middle - CELL / 2);
    }

    /** Ingredients with several answers take turns. */
    private static ItemStack now(SlotDisplay slot, ContextMap context) {
        List<ItemStack> all = slot.resolveForStacks(context);
        return all.isEmpty() ? ItemStack.EMPTY : all.get((int) (Util.getMillis() / 1_000 % all.size()));
    }

    private void cell(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        graphics.fill(x, y, x + CELL, y + CELL, 0xFF2C3A40);
        graphics.fill(x, y, x + CELL - 1, y + CELL - 1, 0xFF05090C);
        graphics.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 0xFF162025);
        if (stack.isEmpty()) return;
        graphics.item(stack, x + 1, y + 1);
        graphics.itemDecorations(font, stack, x + 1, y + 1);
        hover(graphics, stack, x + 1, y + 1);
    }

    private void hover(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        if (graphics.mouseX() < x || graphics.mouseX() >= x + 16 || graphics.mouseY() < y || graphics.mouseY() >= y + 16) return;
        hovered = stack;
        graphics.fill(x, y, x + 16, y + 16, 0x40FFFFFF);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blitSprite(GuiPipeline.TEXTURED, TECH, left, top, split - left, bookHeight);
        graphics.blitSprite(GuiPipeline.TEXTURED, SCULK, split, top, left + bookWidth - split, bookHeight);
        // It breathes.
        float breath = ModConfig.CLIENT.lessFlashing.get() ? 0.6F : 0.6F + 0.3F * (float) Math.sin(Util.getMillis() / 900.0);
        graphics.blitSprite(GuiPipeline.TEXTURED, VEINS_TOP, left + bookWidth - 70, top + 4, 64, 48, breath);
        graphics.blitSprite(GuiPipeline.TEXTURED, VEINS_BOTTOM, left + bookWidth - 104, top + bookHeight - 70, 96, 64, breath);
        graphics.blitSprite(GuiPipeline.TEXTURED, HINGE, split - SPINE / 2, top + 1, SPINE, bookHeight - 2);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        hovered = ItemStack.EMPTY;
        super.extractRenderState(graphics);
        graphics.text(font, title, left + (split - left - font.width(title)) / 2 - 1, top + 11, AMBER, true);

        boolean alive = Guide.chapterOf(page).alive();
        graphics.text(font, page.title(), textX, top + 15, alive ? GLOW : COPPER, true);
        List<Item> items = page.items();
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i).getDefaultInstance();
            int x = textX + fullWidth - (items.size() - i) * CELL + 1;
            graphics.item(stack, x, top + 10);
            hover(graphics, stack, x, top + 10);
        }
        graphics.fill(textX, top + 29, textX + fullWidth, top + 30, alive ? 0xFF1C5A60 : 0xFF6E3621);
        if (page.model() != null) model(graphics, page.model());

        int y = top + 36;
        for (Block block : sheets.get(sheet)) {
            if (block.drawing != null) block.drawing.draw(graphics, textX, y);
            y += block.height;
        }
        if (sheets.size() > 1) graphics.centeredText(font, (sheet + 1) + "/" + sheets.size(), textX + fullWidth - 29, top + bookHeight - 19, GREY);
        if (!hovered.isEmpty()) {
            graphics.setTooltipForNextFrame(font, hovered, graphics.mouseX(), graphics.mouseY());
            if (leadsOn(hovered)) graphics.requestCursor(CursorTypes.POINTING_HAND);
        }
    }

    /** Beside the words, on every sheet of the page. */
    private void model(GuiGraphicsExtractor graphics, FormType form) {
        Strain strain = Arrays.stream(Strain.values()).filter(each -> each.form() == form).findFirst().orElse(null); // none: the SculTech suit
        int x1 = textX + fullWidth, x0 = x1 - modelWidth, y0 = top + 37, y1 = Math.min(top + bookHeight - 26, y0 + modelWidth * 2), glow = 0xFF000000 | (strain == null ? SculTechItem.CYAN : Guide.glow(strain));
        graphics.fill(x0, y0, x1, y1, 0xFF05090C);
        graphics.fill(x0 + 1, y1 - (y1 - y0) / 4, x1 - 1, y1 - 1, ARGB.color(0.10F, glow));
        graphics.outline(x0, y0, x1 - x0, y1 - y0, ARGB.color(0.45F, glow));
        float size = Math.min(modelWidth / 1.9F, (y1 - y0) / 2.6F);
        if (strain == null) StrandPreview.suit(graphics, x0 + 1, y0 + 1, x1 - 1, y1 - 1, size);
        else StrandPreview.draw(graphics, strain, Guide.glow(strain), x0 + 1, y0 + 1, x1 - 1, y1 - 1, size);
    }

    private boolean leadsOn(ItemStack stack) {
        Guide.Page there = Guide.pageOf(stack.getItem());
        return there != null && there != page;
    }

    @Override
    public void tick() {
        if (recipes != GuideRecipes.known) rebuildWidgets(); // the server reloaded its data
    }

    // ---- input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse() && leadsOn(hovered)) {
            show(Guide.pageOf(hovered.getItem()));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        scrolled += scrollY; // a touchpad sends many small steps
        if (Math.abs(scrolled) >= 1) {
            int way = scrolled > 0 ? -1 : 1;
            if (x < split) scroll(way);
            else turn(way);
            scrolled = 0;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        switch (event.input()) {
            case InputConstants.KEY_LEFT, InputConstants.KEY_PAGEUP -> turn(-1);
            case InputConstants.KEY_RIGHT, InputConstants.KEY_PAGEDOWN -> turn(1);
            case InputConstants.KEY_BACKSPACE -> back();
            default -> {
                if (!minecraft.options.keyInventory.matches(event)) return super.keyPressed(event);
                onClose();
            }
        }
        return true;
    }

    // ---- what kind of screen this is

    /** The narrator reads the page when it changes. */
    @Override
    public Component getNarrationMessage() {
        List<Component> all = new ArrayList<>(List.of(title, page.title()));
        for (Guide.Line line : Guide.lines(page)) all.add(line.text());
        return CommonComponents.joinLines(all);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    /** A line that can be clicked: chapter, page or "back". */
    private final class Entry extends ModButton {
        final boolean alive, chapter, current;
        private final ItemStack icon;
        private final Runnable action;

        Entry(int x, int y, int width, int height, Component text, ItemStack icon, Runnable action, boolean alive, boolean chapter, boolean current) {
            super(x, y, width, height, text);
            this.icon = icon;
            this.action = action;
            this.alive = alive;
            this.chapter = chapter;
            this.current = current;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            action.run();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            if (isHighlighted() || current && !chapter) graphics.fill(getX(), getY(), getRight(), getBottom(), isPressed() ? 0x90000000 : isHighlighted() ? 0x50FFFFFF : 0x60000000);
            int colour = current ? alive ? GLOW : AMBER : chapter ? alive ? 0xFF4FA9B0 : COPPER : TEXT;
            float size = chapter ? 14 : 11;
            if (!icon.isEmpty()) {
                graphics.pose().pushMatrix();
                graphics.pose().translate(getX() + 1, getY() + (getHeight() - size) / 2);
                graphics.pose().scale(size / 16);
                graphics.item(icon, 0, 0);
                graphics.pose().popMatrix();
            }
            int from = getX() + (icon.isEmpty() ? 4 : (int) size + 4);
            graphics.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE)
                    .acceptScrolling(getMessage().copy().withColor(colour), from, from, getRight() - 2, getY(), getBottom()); // centre at the left edge = left-aligned
        }

        @Override
        public boolean shouldTakeFocusAfterInteraction() {
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** There is more of the list this way. */
    private final class More extends ModButton {
        private final int way;

        More(int x, int y, int width, int way) {
            super(x, y, width, MORE - 1, Component.translatable(way > 0 ? "guide.scultech.list.down" : "guide.scultech.list.up"));
            this.way = way;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            scroll(way * 3);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            graphics.fill(getX(), getY(), getRight(), getBottom(), isPressed() ? 0x90000000 : isHighlighted() ? 0x50FFFFFF : 0x40000000);
            int middle = getX() + getWidth() / 2;
            for (int i = 0; i < 4; i++) graphics.fill(middle - 1 - i, getY() + (way > 0 ? 5 - i : 2 + i), middle + 1 + i, getY() + (way > 0 ? 6 - i : 3 + i), isHighlighted() ? 0xFFFFE08A : AMBER);
        }

        @Override
        public boolean shouldTakeFocusAfterInteraction() {
            return false;
        }
    }

    private final class Arrow extends ModButton {
        private final int way;

        Arrow(int x, int y, int way) {
            super(x, y, 14, 12, Component.translatable(way > 0 ? "book.page_button.next" : "book.page_button.previous"));
            this.way = way;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            turn(way);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            int colour = isPressed() ? 0xFFB8691B : isHighlighted() ? 0xFFFFE08A : AMBER;
            for (int i = 0; i < 5; i++) {
                int x = getX() + (way > 0 ? 9 - i : 4 + i);
                graphics.fill(x, getY() + 5 - i, x + 1, getY() + 6 + i, colour);
            }
        }

        @Override
        public boolean shouldTakeFocusAfterInteraction() {
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
