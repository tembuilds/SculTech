package dev.scultech.client.fusion;

import com.mojang.blaze3d.platform.InputConstants;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.gantry.Hologram;
import dev.scultech.client.gantry.SuitScreen;
import dev.scultech.client.gui.IronButton;
import dev.scultech.client.render.suit.SuitLook;
import dev.scultech.client.render.suit.SuitPiece;
import dev.scultech.form.Host;
import dev.scultech.form.Implanting.Answer;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.fusion.Balance;
import dev.scultech.fusion.Balance.Band;
import dev.scultech.fusion.Chamber;
import dev.scultech.fusion.ChamberShape.Part;
import dev.scultech.fusion.HeartBlockEntity;
import dev.scultech.fusion.HeartBlockEntity.Ingredient;
import dev.scultech.fusion.HeartMenu;
import dev.scultech.gantry.GantryMenu.Tab;
import dev.scultech.registry.ModAttachments;
import dev.scultech.silt.SculTechItem;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/** The chamber's screen: what is missing, the button that starts it, and while it fuses the two valves in place of the monitor. Afterwards the suit's own machine. */
public final class HeartScreen extends SuitScreen<HeartMenu> {
    private static final Identifier BACKGROUND = SculTech.id("textures/gui/container/chamber.png");
    private static final int TECH = 0xFFFFB23E, DARK_TECH = 0xFFB8691B, SCULK = 0xFF29DFEB, DARK_SCULK = 0xFF127B88, GOOD = 0xFFD8FFF4, WELL = 0xFF07080A;
    private static final int ROWS = HeartMenu.PART_Y + Ingredient.values().length * HeartMenu.PART_STEP;
    /** Inside of the monitor: valves and gauges. A key moves a valve by so many steps. */
    private static final int GAUGE_Y = 9, GAUGE_H = 66, KEY_STEP = 4;

    private IronButton enter, outline;
    private final Valve[] valves = new Valve[2];

    HeartScreen(HeartMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, HeartMenu.WIDTH, HeartMenu.HEIGHT);
    }

    private static Component own(String key, Object... args) {
        return Component.translatable("gui.scultech.chamber." + key, args);
    }

    private static String number(int amount) {
        return String.format("%,d", amount);
    }

    @Override
    protected Identifier background() {
        return BACKGROUND;
    }

    @Override
    protected int bottom() {
        return HeartMenu.HEIGHT - 11;
    }

    @Override
    protected float progress() {
        return 0F;
    }

    @Override
    protected ItemStack example() {
        return new ItemStack(Chamber.SEAM_CORE.get());
    }

    @Override
    protected Component hint(Tab tab) {
        SuitData suit = menu.suit();
        return switch (tab) {
            case PARTS -> text("tab.parts");
            case PAINT -> own(suit == null ? "paint.none" : "paint");
            case MODULES -> suit == null ? own("modules.none") : text("modules.count", suit.modules().size(), SuitModule.slots(suit.kind()));
        };
    }

    // ---- what it says and does

    private boolean hosts() {
        return ModAttachments.form(minecraft.player).host() == Host.FUSED;
    }

    private boolean holds() {
        return menu.getSlot(HeartBlockEntity.SUIT).hasItem();
    }

    /** Nothing but a new suit is left to do. */
    private boolean makes() {
        return !hosts() && !holds();
    }

    @Override
    protected void buttons() {
        enter = addRenderableWidget(new IronButton(leftPos + LEFT, topPos + 119, LEFT_W, 20, own("fuse"), null, () -> press(makes() ? HeartMenu.FUSE : HeartMenu.LIE_DOWN)));
        outline = addRenderableWidget(new IronButton(leftPos + LEFT, topPos + 119, LEFT_W, 20, own("outline"), null, () -> press(HeartMenu.OUTLINE)));
        for (int side = 0; side < 2; side++) valves[side] = addRenderableWidget(new Valve(side == 1));
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        boolean whole = menu.whole(), fuses = menu.fuses();
        enter.setVisible(whole && !fuses);
        outline.setVisible(!whole);
        outline.lit = menu.outlined();
        enter.active = makes() ? menu.ready() : menu.status() == Answer.READY;
        enter.setMessage(own(makes() ? "fuse" : hosts() ? "take_out" : "step_in"));
        enter.setTooltip(Tooltip.create(!enter.active ? status() : makes() ? own("fuse.hint") : hosts() ? own("take_out.hint") : menu.fresh() ? own("step_in.free") : own("step_in.hint", number(ModConfig.SYNCED.fusionAgainCost.get()))));
        for (Valve valve : valves) {
            valve.setVisible(fuses);
            valve.send();
        }
    }

    private Component status() {
        if (menu.fuses()) return own("status.fusing");
        if (makes()) {
            if (menu.ready()) return own("status.can_fuse");
            for (Ingredient each : Ingredient.values()) if (menu.stored(each.ordinal()) < each.count) return own("status.missing");
            return menu.energy() < ModConfig.SYNCED.fusionPower.get() ? own("status.no_power", number(ModConfig.SYNCED.fusionPower.get())) : own("status.no_ichor", number(ModConfig.SYNCED.fusionIchor.get()));
        }
        Answer answer = menu.status();
        if (answer == Answer.NO_POWER) return own("status.no_power", number(ModConfig.SYNCED.fusionAgainCost.get()));
        return own("status." + (answer == Answer.READY && hosts() ? "ready_out" : answer.key()));
    }

    @Override
    protected void state(GuiGraphicsExtractor graphics, int x, int y) {
        int left = x + LEFT;
        SuitData suit = menu.suit();
        if (suit == null) graphics.text(font, own(menu.fuses() ? "fusing" : "nothing"), left + 21, y + 25, menu.fuses() ? AMBER : DULL, false);
        else {
            graphics.text(font, (int) (100L * suit.energy() / suit.capacity()) + " %", left + 21, y + 20, LIGHT, false);
            graphics.text(font, own(hosts() ? "yours" : "chamber"), left + 21, y + 30, DULL, false);
        }
        if (!menu.whole()) {
            graphics.text(font, own("build"), left, y + 47, AMBER, false);
            int row = 0;
            for (Part part : Part.values()) {
                int count = menu.missing(part);
                if (count > 0) graphics.text(font, own("build." + part.name().toLowerCase(java.util.Locale.ROOT), count), left, y + 60 + 11 * row++, LIGHT, false);
            }
            if (menu.fuses()) lines(graphics, own("paused"), left, y + 60 + 11 * row + 3, DULL);
            return;
        }
        if (menu.fuses()) {
            Band band = Balance.band(flow(false), flow(true));
            graphics.text(font, own("band." + band.name().toLowerCase(java.util.Locale.ROOT)), left, y + 47, band == Band.CLOSE ? GOOD : band == Band.NEAR ? AMBER : RED, false);
            lines(graphics, own("how"), left, y + 60, DULL);
            return;
        }
        boolean good = makes() ? menu.ready() : menu.status() == Answer.READY || menu.status() == Answer.BUSY;
        lines(graphics, status(), left, y + 47, good ? AMBER : RED);
    }

    private void lines(GuiGraphicsExtractor graphics, Component text, int x, int y, int colour) {
        List<FormattedCharSequence> lines = font.split(text, LEFT_W);
        for (int i = 0; i < Math.min(8, lines.size()); i++) graphics.text(font, lines.get(i), x, y + i * 10, colour, false);
    }

    @Override
    protected void parts(GuiGraphicsExtractor graphics, int x, int y) {
        for (Ingredient each : Ingredient.values()) {
            row(graphics, x + HeartMenu.PART_X, y + HeartMenu.PART_Y + each.ordinal() * HeartMenu.PART_STEP, own("part." + each.key()), menu.stored(each.ordinal()), each.count, makes());
        }
        int power = makes() ? ModConfig.SYNCED.fusionPower.get() : menu.fresh() || hosts() ? 0 : ModConfig.SYNCED.fusionAgainCost.get(), ichor = makes() ? ModConfig.SYNCED.fusionIchor.get() : 0;
        if (power > 0) share(graphics, x + PANEL, y + ROWS + 2, own("power"), Math.min(1F, (float) menu.energy() / power), DARK_AMBER, AMBER);
        if (ichor > 0) share(graphics, x + PANEL, y + ROWS + 20, own("ichor"), Math.min(1F, (float) menu.ichor() / ichor), DARK_SCULK, SCULK);
    }

    @Override
    protected void wanted(GuiGraphicsExtractor graphics, int mx, int my) {
        for (Ingredient each : Ingredient.values()) {
            if (menu.stored(each.ordinal()) == 0 && isHovering(HeartMenu.PART_X, HeartMenu.PART_Y + each.ordinal() * HeartMenu.PART_STEP, 16, 16, mx, my)) {
                graphics.setComponentTooltipForNextFrame(font, each.strain() == null ? List.of(own("wanted." + each.key())) : List.of(own("wanted." + each.key()), own("wanted.grown")), mx, my);
            }
        }
        if (isHovering(PANEL, ROWS + 20, PANEL_W, 16, mx, my) && makes()) graphics.setTooltipForNextFrame(own("ichor.hint", number(menu.ichor()), number(ModConfig.SYNCED.fusionIchor.get())), mx, my);
    }

    // ---- the valves

    /** What flows now, with what this player's hand does before the server has heard of it. */
    private float flow(boolean sculk) {
        return Balance.flow(valves[sculk ? 1 : 0].open(), menu.pressure(sculk));
    }

    /** A slider. Up opens it. */
    private final class Valve extends AbstractWidget {
        private final boolean sculk;
        /** Set here and not yet heard of from the server; less than 0: none of it is ours. */
        private int mine = -1, sent = -1;
        private long until;

        Valve(boolean sculk) {
            super(leftPos + dev.scultech.gantry.GantryMenu.HOLO_X + (sculk ? 90 : 6), topPos + dev.scultech.gantry.GantryMenu.HOLO_Y + GAUGE_Y - 2, 18, GAUGE_H + 4, own(sculk ? "valve.sculk" : "valve.tech"));
            this.sculk = sculk;
        }

        int open() {
            return mine >= 0 ? mine : menu.valve(sculk);
        }

        void set(int open) {
            mine = Math.clamp(open, 0, Balance.OPEN);
            until = Util.getMillis() + 400; // by then the server has answered, or somebody else has the say
        }

        /** Once a tick at most. */
        void send() {
            if (mine < 0) return;
            if (mine != sent) press(HeartMenu.VALVES + (sculk ? Balance.OPEN + 1 : 0) + mine);
            sent = mine;
            if (Util.getMillis() > until) mine = sent = -1;
        }

        private void drag(MouseButtonEvent event) {
            set(Math.round((float) (1 - (event.y() - getY() - 4) / (height - 8)) * Balance.OPEN));
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            drag(event);
        }

        @Override
        protected void onDrag(MouseButtonEvent event, double dx, double dy) {
            drag(event);
        }

        @Override
        public boolean mouseScrolled(double x, double y, double dx, double dy) {
            if (!visible || !isMouseOver(x, y)) return false;
            set(open() + (int) Math.signum(dy) * KEY_STEP);
            return true;
        }

        @Override
        public void playDownSound(SoundManager sounds) {}

        /** A groove with a wheel in it, lit below as far as it is open. */
        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
            int x = getX(), y = getY(), colour = sculk ? SCULK : TECH, dark = sculk ? DARK_SCULK : DARK_TECH, mid = y + 4 + Math.round((height - 8) * (1F - (float) open() / Balance.OPEN));
            graphics.fill(x + 6, y, x + 12, y + height, WELL);
            graphics.fill(x + 7, mid, x + 11, y + height - 1, dark);
            for (int i = 0; i <= 4; i++) graphics.fill(x + 2, y + 4 + i * (height - 8) / 4, x + 5, y + 5 + i * (height - 8) / 4, 0xFF4A525E);
            boolean over = isHighlighted();
            graphics.fill(x, mid - 4, x + width, mid + 4, over ? 0xFFEBA673 : 0xFF07080A);
            graphics.fill(x + 1, mid - 3, x + width - 1, mid + 3, 0xFF5C6671);
            graphics.fill(x + 1, mid - 3, x + width - 1, mid - 2, 0xFF9AA6AF);
            graphics.fill(x + 3, mid - 1, x + width - 3, mid + 1, colour);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            output.add(NarratedElementType.TITLE, own("valve.state", getMessage(), open()));
        }
    }

    /** W and S for the tech side, the arrows for the sculk side: one player can work both at once. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (menu.fuses() && menu.whole()) {
            int side = event.key() == InputConstants.KEY_W || event.key() == InputConstants.KEY_S ? 0 : event.key() == InputConstants.KEY_UP || event.key() == InputConstants.KEY_DOWN ? 1 : -1;
            if (side >= 0) {
                valves[side].set(valves[side].open() + (event.key() == InputConstants.KEY_W || event.key() == InputConstants.KEY_UP ? KEY_STEP : -KEY_STEP));
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    protected void monitor(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        if (!menu.fuses()) {
            super.monitor(graphics, x, y, w, h);
            return;
        }
        float tech = flow(false), sculk = flow(true);
        Band band = Balance.band(tech, sculk);
        int top = y + GAUGE_Y, low = top + GAUGE_H, colour = band == Band.CLOSE ? GOOD : band == Band.NEAR ? AMBER : RED;
        // The pressure behind each valve, thin, and the flow through it, wide.
        bar(graphics, x + 27, top, 3, menu.pressure(false), DARK_TECH, DARK_TECH);
        bar(graphics, x + w - 30, top, 3, menu.pressure(true), DARK_SCULK, DARK_SCULK);
        bar(graphics, x + 33, top, 12, tech, DARK_TECH, TECH);
        bar(graphics, x + w - 45, top, 12, sculk, DARK_SCULK, SCULK);
        // Between them a needle from each side, and how far they may be apart.
        int a = low - Math.round(GAUGE_H * tech), b = low - Math.round(GAUGE_H * sculk), mid = (a + b) / 2, half = Math.max(1, Math.round(GAUGE_H * ModConfig.SYNCED.fusionClose.get().floatValue() / 200F));
        graphics.fill(x + 48, top, x + w - 48, low, WELL);
        graphics.fill(x + 49, Math.max(top, mid - half), x + w - 49, Math.min(low, mid + half + 1), band == Band.CLOSE ? 0xFF2E5A55 : 0xFF23272D);
        graphics.fill(x + 46, a - 1, x + w / 2, a + 1, TECH);
        graphics.fill(x + w / 2, b - 1, x + w - 46, b + 1, SCULK);
        meter(graphics, own("stability"), x + 5, y + h - 30, w - 10, menu.stability(), colour);
        meter(graphics, own("progress"), x + 5, y + h - 16, w - 10, menu.progress(), GOOD);
    }

    private static void bar(GuiGraphicsExtractor graphics, int x, int top, int w, float share, int dark, int bright) {
        int level = Math.round(GAUGE_H * Math.clamp(share, 0F, 1F));
        graphics.fill(x - 1, top - 1, x + w + 1, top + GAUGE_H + 1, WELL);
        graphics.fill(x, top + GAUGE_H - level, x + w, top + GAUGE_H, dark);
        if (w > 4) graphics.fill(x + 2, top + GAUGE_H - level, x + w - 2, top + GAUGE_H, bright);
    }

    private void meter(GuiGraphicsExtractor graphics, Component name, int x, int y, int w, float share, int colour) {
        graphics.text(font, name, x, y, LIGHT, false);
        String percent = Math.round(share * 100F) + " %";
        graphics.text(font, percent, x + w - font.width(percent), y, colour, false);
        graphics.fill(x, y + 9, x + w, y + 12, WELL);
        graphics.fill(x, y + 9, x + Math.round(w * share), y + 12, colour);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (menu.getCarried().isEmpty() && !holds() && isHovering(HeartMenu.IMPLANT_X, HeartMenu.IMPLANT_Y, 16, 16, graphics.mouseX(), graphics.mouseY())) {
            graphics.setTooltipForNextFrame(own("wanted.suit"), graphics.mouseX(), graphics.mouseY());
        }
    }

    // ---- a module goes in

    @Override
    protected void noise() {
        play(SoundEvents.COPPER_TRAPDOOR_CLOSE, 0.9F, 0.8F);
        play(SoundEvents.SCULK_BLOCK_SPREAD, 0.9F, 0.8F);
        play(SoundEvents.WARDEN_HEARTBEAT, 0.7F, 0.9F);
    }

    /** Sparks fly off the parts that have it now: amber from tech, cyan from sculk. */
    @Override
    protected void burst(GuiGraphicsExtractor graphics, int x, int y, int w, int h, float turn) {
        float time = (Util.getMillis() - fittedAt) / (float) Hologram.FLASH;
        if (fitted == null || time >= 1F) return;
        RandomSource random = RandomSource.create(fittedAt);
        int count = ModConfig.CLIENT.lessFlashing.get() ? 12 : 30;
        for (SuitPiece piece : Hologram.pieces(SuitLook.of(menu.kind()), fitted)) {
            Vector3f at = spot(piece, turn);
            for (int i = 0; i < count; i++) {
                float angle = random.nextFloat() * Mth.TWO_PI, far = (8F + 34F * random.nextFloat()) * (1F - (1F - time) * (1F - time));
                int sx = Math.round(x + w / 2F + at.x + Mth.cos(angle) * far), sy = Math.round(y + h / 2F + at.y + Mth.sin(angle) * far + 14F * time * time), size = i % 3 == 0 && time < 0.6F ? 2 : 1;
                if (sx < x || sy < y || sx + size > x + w || sy + size > y + h || random.nextFloat() < time * 0.7F) continue;
                graphics.fill(sx, sy, sx + size, sy + size, 0xFF000000 | (i % 2 == 0 ? SculTechItem.AMBER : SculTechItem.CYAN));
            }
        }
    }
}
