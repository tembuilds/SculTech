package dev.scultech.client.gantry;

import dev.scultech.client.render.suit.SuitLook;
import dev.scultech.client.render.suit.SuitPiece;
import dev.scultech.client.gui.IronButton;
import dev.scultech.client.gui.ModContainerScreen;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.form.SuitPaint.Channel;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryMenu;
import dev.scultech.gantry.GantryMenu.Tab;
import dev.scultech.gantry.SuitMenu;
import dev.scultech.machine.Components;
import java.awt.Color;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** A machine with a suit in it: the monitor in the middle with the power below it, and on its right parts, paint or modules. What is on its left is up to the machine. */
public abstract class SuitScreen<T extends AbstractContainerMenu & SuitMenu> extends ModContainerScreen<T> {
    protected static final int LEFT = GantryMenu.SUIT_X - 1, LEFT_W = 82, PANEL = GantryMenu.PANEL_X, PANEL_W = GantryMenu.PANEL_W,
            ENERGY_X = GantryMenu.HOLO_X + 1, ENERGY_Y = GantryMenu.HOLO_Y + GantryMenu.HOLO_H + 6, ENERGY_W = GantryMenu.HOLO_W - 2, ENERGY_H = 6;
    protected static final int LIGHT = 0xFFD8DEE4, DULL = 0xFF9AA6AF, COPPER = 0xFFEBA673, AMBER = 0xFFFFB23E, DARK_AMBER = 0xFFB8691B, RED = 0xFFE8674A;
    /** GUI pixels per block of the hologram. */
    protected static final float SCALE = 44F;
    /** What an unpainted suit looks like, per channel: for the swatches, and where the picker starts. */
    private static final int[] BARE = {0xFF5C6671, 0xFFCF7D4E, 0xFFFFB23E}, BARE_STARLING = {0xFFD3CFDD, 0xFF3A3A48, 0xFFB79CFF}, BARE_SILT = {0xFF626F78, 0xFF21292F, 0xFFB8FF3C};

    private final IronButton[] tabs = new IronButton[Tab.values().length], channels = new IronButton[Channel.values().length];
    private IronButton strip;
    private Palette tones, hues;
    private EditBox code;
    private Channel channel = Channel.PRIMARY;
    private float hue, saturation, brightness;
    /** What the hologram shows: the paint of the suit, or what is being picked, before the machine has heard of it. */
    protected SuitPaint shown = SuitPaint.NONE;
    private SuitPaint known = SuitPaint.NONE;
    private FormType knownKind = FormType.RIVET;
    private boolean typing, dragging;
    /** To notice what is put in, at once and whoever did it. Null: no suit was there. */
    private @Nullable List<SuitModule> before;
    protected @Nullable SuitModule fitted;
    protected long fittedAt;

    protected SuitScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
        titleLabelX = 9;
        titleLabelY = 7;
    }

    // ---- what the machine says

    protected abstract Identifier background();

    /** Its own buttons. */
    protected abstract void buttons();

    /** On the first tab. */
    protected abstract ItemStack example();

    /** Of a tab, also while it is shut. */
    protected abstract Component hint(Tab tab);

    /** Everything left of the monitor. */
    protected abstract void state(GuiGraphicsExtractor graphics, int x, int y);

    protected abstract void parts(GuiGraphicsExtractor graphics, int x, int y);

    /** 0..1 of what is being built. */
    protected abstract float progress();

    /** Over the monitor and only inside it, for the moments after a module went in. */
    protected abstract void burst(GuiGraphicsExtractor graphics, int x, int y, int w, int h, float turn);

    /** The noise of a module, at once and without waiting for the server. */
    protected abstract void noise();

    /** Where the column on the right ends. */
    protected abstract int bottom();

    protected static Component text(String key, Object... args) {
        return Component.translatable("gui.scultech.gantry." + key, args);
    }

    // ---- the same for all

    @Override
    protected void init() {
        super.init();
        buttons();
        IronButton.Picture[] pictures = {
                (graphics, x, y) -> graphics.item(example(), x + 6, y + 1),
                (graphics, x, y) -> {
                    for (Channel each : Channel.values()) swatch(graphics, x + 5 + each.ordinal() * 6, y + 4, 6, 10, each);
                },
                (graphics, x, y) -> graphics.item(new ItemStack(Components.BLANK_MODULE.get()), x + 6, y + 1)};
        for (Tab tab : Tab.values()) {
            tabs[tab.ordinal()] = addRenderableWidget(new IronButton(leftPos + PANEL + tab.ordinal() * 28, topPos + 18, 28, 18,
                    text("tab." + tab.name().toLowerCase(Locale.ROOT)), pictures[tab.ordinal()], () -> open(tab)));
        }
        for (Channel each : Channel.values()) {
            channels[each.ordinal()] = addRenderableWidget(new IronButton(leftPos + PANEL + each.ordinal() * 28, topPos + 40, 28, 16, name(each),
                    (graphics, x, y) -> swatch(graphics, x + 6, y + 4, 16, 8, each), () -> edit(each)));
            channels[each.ordinal()].setTooltip(Tooltip.create(name(each)));
        }
        tones = addRenderableWidget(new Palette(PANEL + 1, 70, 67, false));
        hues = addRenderableWidget(new Palette(PANEL + 72, 70, 11, true));
        code = addRenderableWidget(new EditBox(font, leftPos + PANEL, topPos + 124, 50, 16, text("paint.code")));
        code.setMaxLength(7);
        code.setResponder(this::typed);
        strip = addRenderableWidget(new IronButton(leftPos + PANEL + 51, topPos + 124, 33, 16, text("paint.strip"), null, () -> choose(0)));
        strip.setTooltip(Tooltip.create(text("paint.strip.hint")));
        shown = known = menu.colours();
        knownKind = menu.kind();
        edit(channel);
        open(menu.tab()); // the same as before the window changed its size
        containerTick();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        SuitData suit = menu.suit();
        if (menu.tab() == Tab.PAINT && suit == null || menu.tab() == Tab.MODULES && (suit == null || !suit.finished())) open(Tab.PARTS);
        tabs[Tab.PAINT.ordinal()].active = suit != null;
        tabs[Tab.MODULES.ordinal()].active = suit != null && suit.finished();
        for (Tab tab : Tab.values()) tabs[tab.ordinal()].setTooltip(Tooltip.create(hint(tab)));

        SuitPaint now = menu.colours();
        if (!dragging && (!now.equals(known) || menu.kind() != knownKind)) {
            boolean other = menu.kind() != knownKind;
            knownKind = menu.kind();
            shown = known = now;
            if (other) edit(channel); // another suit, other bare colours
            if (menu.tab() == Tab.PAINT) show();
        }
        List<SuitModule> installed = suit == null ? null : suit.modules();
        if (installed != null && before != null) {
            for (SuitModule module : installed) {
                if (before.contains(module)) continue;
                fitted = module;
                fittedAt = Util.getMillis();
                noise();
            }
        }
        before = installed;
    }

    private void open(Tab tab) {
        menu.tab(tab);
        for (Tab each : Tab.values()) tabs[each.ordinal()].lit = each == tab;
        boolean painting = tab == Tab.PAINT;
        for (AbstractWidget widget : new AbstractWidget[] {channels[0], channels[1], channels[2], tones, hues, code, strip}) widget.setVisible(painting);
        if (painting) edit(channel); // the paint may have changed while it was closed
        else setFocused(null);
    }

    protected final void play(SoundEvent sound, float volume, float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), pitch, volume));
    }

    // ---- the modules

    /** Whether there is room for a word below them; otherwise it is a tooltip. */
    private boolean roomy() {
        return GantryMenu.MODULE_Y + SuitModule.slots(menu.kind()) * GantryMenu.MODULE_STEP <= bottom() - 19;
    }

    private void modules(GuiGraphicsExtractor graphics, int x, int y) {
        List<SuitModule> installed = menu.suit() == null ? List.of() : menu.suit().modules();
        for (int i = 0; i < SuitModule.slots(menu.kind()); i++) {
            int left = x + GantryMenu.MODULE_X, top = y + GantryMenu.MODULE_Y + i * GantryMenu.MODULE_STEP;
            graphics.fill(left - 1, top - 1, left + 17, top + 17, 0xFF0C0E11);
            graphics.outline(left - 1, top - 1, 18, 18, 0xFF4A525E);
            boolean full = i < installed.size();
            Component name = full ? new ItemStack(Gantry.MODULES.get(installed.get(i)).get()).getHoverName() : text("modules.empty");
            List<FormattedCharSequence> lines = font.split(name, PANEL_W - 21);
            for (int line = 0; line < Math.min(2, lines.size()); line++) {
                graphics.text(font, lines.get(line), left + 20, top + (lines.size() > 1 ? 0 : 4) + line * 9, full ? LIGHT : DULL, false);
            }
        }
        if (!roomy()) return;
        List<FormattedCharSequence> lines = font.split(text("modules.how"), PANEL_W);
        for (int line = 0; line < Math.min(2, lines.size()); line++) graphics.text(font, lines.get(line), x + PANEL, y + bottom() - 19 + line * 9, DULL, false);
    }

    /** Where a part of the suit is on the screen, from the middle of the monitor. */
    protected static Vector3f spot(SuitPiece piece, float turn) {
        return HologramPicture.view(turn).transformPosition(Hologram.middle(piece).div(16F)).mul(SCALE);
    }

    // ---- the colour picker

    private static Component name(Channel channel) {
        return text("paint." + channel.name().toLowerCase(Locale.ROOT));
    }

    private int bare(Channel of) {
        return (switch (menu.kind()) {
            case STARLING -> BARE_STARLING;
            case SILT -> BARE_SILT;
            default -> BARE;
        })[of.ordinal()];
    }

    private void swatch(GuiGraphicsExtractor graphics, int x, int y, int w, int h, Channel of) {
        int colour = shown.get(of);
        graphics.fill(x, y, x + w, y + h, 0xFF07080A);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, menu.suit() == null ? 0xFF2A2F37 : colour == 0 ? bare(of) : colour);
    }

    private void edit(Channel which) {
        channel = which;
        for (Channel each : Channel.values()) channels[each.ordinal()].lit = each == which;
        int colour = shown.get(which);
        pick(colour == 0 ? bare(which) : colour);
        show();
    }

    /** Moves the marks to this colour. */
    private void pick(int rgb) {
        float[] hsb = Color.RGBtoHSB(ARGB.red(rgb), ARGB.green(rgb), ARGB.blue(rgb), null);
        if (hsb[1] > 0F && hsb[2] > 0F) hue = hsb[0]; // greys have none: the bar stays where it is
        saturation = hsb[1];
        brightness = hsb[2];
    }

    private int picked() {
        return 0xFF000000 | Mth.hsvToRgb(Math.min(hue, 0.9999F), saturation, brightness);
    }

    /** Onto the suit, for everyone to see. 0 = as it was built. */
    private void choose(int colour) {
        shown = shown.with(channel, colour);
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, colour == 0 ? GantryMenu.STRIP + channel.ordinal() : GantryMenu.paintButton(channel, colour));
        if (colour == 0) edit(channel);
        else show();
    }

    /** The code of what is chosen, unless someone is writing there right now. */
    private void show() {
        if (typing) return;
        typing = true;
        int colour = shown.get(channel);
        code.setValue(String.format("#%06X", (colour == 0 ? bare(channel) : colour) & 0xFFFFFF));
        typing = false;
    }

    private void typed(String text) {
        String digits = text.startsWith("#") ? text.substring(1) : text;
        boolean valid = digits.matches("[0-9a-fA-F]{6}");
        code.setTextColor(valid ? LIGHT : RED);
        if (typing || !valid) return;
        typing = true;
        pick(Integer.parseInt(digits, 16));
        choose(0xFF000000 | Integer.parseInt(digits, 16));
        typing = false;
    }

    /** The square (left to right ever more colourful, bottom to top ever brighter) or the bar of hues beside it. */
    private final class Palette extends AbstractWidget {
        private final boolean bar;

        Palette(int x, int y, int width, boolean bar) {
            super(leftPos + x, topPos + y, width, 50, text(bar ? "paint.hue" : "paint.tone"));
            this.bar = bar;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
            int x = getX(), y = getY();
            graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFF07080A);
            if (bar) {
                for (int i = 0; i < height; i++) graphics.fill(x, y + i, x + width, y + i + 1, 0xFF000000 | Mth.hsvToRgb((float) i / height, 1F, 1F));
                int mark = y + Math.round(hue * (height - 1));
                graphics.outline(x - 1, mark - 1, width + 2, 3, 0xFFFFFFFF);
                return;
            }
            for (int i = 0; i < width; i++) {
                graphics.fillGradient(x + i, y, x + i + 1, y + height, 0xFF000000 | Mth.hsvToRgb(Math.min(hue, 0.9999F), i / (width - 1F), 1F), 0xFF000000);
            }
            int markX = x + Math.round(saturation * (width - 1)), markY = y + Math.round((1F - brightness) * (height - 1));
            graphics.outline(markX - 2, markY - 2, 5, 5, brightness > 0.6F && saturation < 0.5F ? 0xFF000000 : 0xFFFFFFFF);
        }

        private void drag(MouseButtonEvent event) {
            float across = (float) Math.clamp((event.x() - getX()) / (width - 1), 0, 1), down = (float) Math.clamp((event.y() - getY()) / (height - 1), 0, 1);
            if (bar) {
                hue = down;
            } else {
                saturation = across;
                brightness = 1F - down;
            }
            dragging = true;
            shown = shown.with(channel, picked());
            show();
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            drag(event);
        }

        @Override
        protected void onDrag(MouseButtonEvent event, double dx, double dy) {
            drag(event);
        }

        /** One message for the whole stroke. */
        @Override
        public void onRelease(MouseButtonEvent event) {
            dragging = false;
            choose(picked());
        }

        @Override
        public void playDownSound(SoundManager sounds) {}

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    // ---- drawing

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, title, titleLabelX, titleLabelY, COPPER, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int x = leftPos, y = topPos;
        graphics.blit(GuiPipeline.TEXTURED, background(), x, y, 0F, 0F, imageWidth, imageHeight, 512, 256);
        state(graphics, x, y);
        monitor(graphics, x + GantryMenu.HOLO_X, y + GantryMenu.HOLO_Y, GantryMenu.HOLO_W, GantryMenu.HOLO_H);
        switch (menu.tab()) {
            case PARTS -> parts(graphics, x, y);
            case PAINT -> graphics.text(font, name(channel), x + PANEL + 1, y + 59, LIGHT, false);
            case MODULES -> modules(graphics, x, y);
        }
        int level = Math.round((float) menu.energy() / menu.capacity() * ENERGY_W), ex = x + ENERGY_X, ey = y + ENERGY_Y;
        if (level > 0) {
            graphics.fill(ex, ey, ex + level, ey + ENERGY_H, DARK_AMBER);
            graphics.fill(ex, ey, ex + level, ey + 2, AMBER);
        }
        for (int i = 1; i < 10; i++) graphics.fill(ex + i * ENERGY_W / 10, ey + (i == 5 ? 0 : 3), ex + i * ENERGY_W / 10 + 1, ey + ENERGY_H, 0x90000000);
    }

    /** A row of the first tab: the slot of a part, its name, and how many of them are there. */
    protected final void row(GuiGraphicsExtractor graphics, int left, int top, Component name, int have, int count, boolean needed) {
        graphics.fill(left - 1, top - 1, left + 17, top + 17, 0xFF0C0E11);
        graphics.outline(left - 1, top - 1, 18, 18, 0xFF4A525E);
        graphics.text(font, name, left + 20, needed ? top : top + 4, !needed ? DULL : have >= count ? AMBER : LIGHT, false);
        if (needed) graphics.text(font, have + "/" + count, left + 20, top + 9, have >= count ? AMBER : RED, false);
    }

    /** How much of a price is there. */
    protected final void share(GuiGraphicsExtractor graphics, int left, int top, Component name, float share, int dark, int bright) {
        graphics.text(font, name, left, top, LIGHT, false);
        Component percent = Component.literal((int) (share * 100F) + " %");
        graphics.text(font, percent, left + PANEL_W - font.width(percent), top, share >= 1F ? bright : RED, false);
        graphics.fill(left, top + 11, left + PANEL_W, top + 16, 0xFF0C0E11);
        int filled = Math.round(share * PANEL_W);
        graphics.fill(left, top + 11, left + filled, top + 16, dark);
        graphics.fill(left, top + 11, left + filled, top + 12, bright);
    }

    protected void monitor(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        SuitData suit = menu.suit();
        float turn = Hologram.turn();
        Hologram.Look look = new Hologram.Look(SuitLook.of(menu.kind()), suit == null ? -1 : suit.sections(), progress(), shown, suit == null ? List.of() : suit.modules(),
                fitted, fitted == null ? 0F : Hologram.flash(Util.getMillis() - fittedAt));
        graphics.submitPictureInPictureRenderState(new HologramPicture.State(look, turn, x, y, x + w, y + h, SCALE, graphics.peekScissorStack()));
        burst(graphics, x, y, w, h, turn);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int mx = graphics.mouseX(), my = graphics.mouseY();
        if (isHovering(ENERGY_X, ENERGY_Y - 1, ENERGY_W, ENERGY_H + 2, mx, my)) {
            graphics.setTooltipForNextFrame(text("energy", String.format("%,d", menu.energy()), String.format("%,d", menu.capacity())), mx, my);
        } else if (menu.getCarried().isEmpty() && menu.tab() == Tab.PARTS) {
            wanted(graphics, mx, my);
        } else if (menu.getCarried().isEmpty() && menu.tab() == Tab.MODULES && menu.suit() != null && !roomy()) {
            for (int i = menu.suit().modules().size(); i < SuitModule.slots(menu.kind()); i++) {
                if (isHovering(GantryMenu.MODULE_X, GantryMenu.MODULE_Y + i * GantryMenu.MODULE_STEP, 16, 16, mx, my)) graphics.setTooltipForNextFrame(text("modules.how"), mx, my);
            }
        }
    }

    /** The tooltip of an empty slot of the first tab. */
    protected abstract void wanted(GuiGraphicsExtractor graphics, int mx, int my);
}
