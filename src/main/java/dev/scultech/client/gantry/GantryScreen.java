package dev.scultech.client.gantry;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.gui.IronButton;
import dev.scultech.client.render.suit.SuitLook;
import dev.scultech.client.render.suit.SuitPiece;
import dev.scultech.form.Calling;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Host;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.gantry.GantryMenu;
import dev.scultech.gantry.GantryMenu.Tab;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.gantry.GantryPadBlockEntity.Status;
import dev.scultech.gantry.SuitSection;
import dev.scultech.gantry.SuitSection.Supply;
import dev.scultech.registry.ModAttachments;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The pad's screen. On its left: what the machine waits for, the button to suit up, and the link with a STARLING. */
final class GantryScreen extends SuitScreen<GantryMenu> {
    private static final Identifier BACKGROUND = SculTech.id("textures/gui/container/gantry.png");
    private static final int BAR_Y = 131, LINK_W = 60, LINK_Y = 153, VIOLET = 0xFFB79CFF;

    private IronButton suitUp, link;

    GantryScreen(GantryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, GantryMenu.WIDTH, GantryMenu.HEIGHT);
    }

    @Override
    protected Identifier background() {
        return BACKGROUND;
    }

    @Override
    protected int bottom() {
        return 142;
    }

    @Override
    protected float progress() {
        return menu.progress();
    }

    @Override
    protected ItemStack example() {
        return new ItemStack(Supply.of(menu.kind()).getFirst().example());
    }

    @Override
    protected Component hint(Tab tab) {
        SuitData suit = menu.suit();
        return switch (tab) {
            case PARTS -> text("tab.parts");
            case PAINT -> text(suit == null ? "paint.no_suit" : "paint");
            case MODULES -> suit != null && suit.finished() ? text("modules.count", suit.modules().size(), SuitModule.slots(suit.kind())) : text("modules.no_suit");
        };
    }

    @Override
    protected void buttons() {
        suitUp = addRenderableWidget(new IronButton(leftPos + LEFT, topPos + 119, LEFT_W, 20, text("suit_up"), null,
                () -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GantryMenu.SUIT_UP)));
        link = addRenderableWidget(new IronButton(leftPos + LEFT, topPos + 195, LINK_W, 18, text("link.set"), null, () -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                linked() ? GantryMenu.UNLINK : GantryMenu.LINK)));
    }

    /** Only offered when the pad would really do it. */
    @Override
    protected void containerTick() {
        super.containerTick();
        FormState form = ModAttachments.form(minecraft.player);
        boolean host = form.host() != Host.EMPTY, worn = form.worn().isPresent(), ready = menu.status() == Status.READY || menu.status() == Status.CHARGING;
        SuitData suit = menu.suit();
        boolean stranger = strange(suit);
        suitUp.active = ready && !host && !worn && !form.stowed() && !stranger;
        suitUp.setTooltip(Tooltip.create(worn ? text("suit_up.worn", Component.keybind("key.scultech.form"))
                : stranger && !form.stowed() && !host ? Component.translatable("message.scultech.not_yours") : text(form.stowed() ? "suit_up.stowed" : host ? form.host() == Host.NANITES ? "suit_up.silt" : form.host() == Host.FUSED ? "suit_up.scultech" : "suit_up.host" : ready ? "suit_up.hint" : "suit_up.not_ready")));

        boolean linked = linked(), linkable = suit != null && suit.kind() == FormType.STARLING && suit.finished();
        link.setVisible(linkable);
        link.active = linked || linkable && suit.owner().isEmpty();
        link.setMessage(text(linked ? "link.remove" : "link.set"));
        link.setTooltip(Tooltip.create(text(linked ? "link.remove.hint" : stranger ? "link.other.hint"
                : minecraft.player.hasData(ModAttachments.HOME) ? "link.replace.hint" : "link.set.hint")));
    }

    /** Of this player with the docked suit. */
    private boolean linked() {
        return Calling.linked(minecraft.player, menu.getSlot(GantryPadBlockEntity.SUIT).getItem());
    }

    /** Somebody else's. For a moment after unlinking the suit in the slot still names this player, who is no stranger. */
    private boolean strange(@Nullable SuitData suit) {
        return suit != null && suit.owner().isPresent() && !suit.owner().get().equals(minecraft.player.getUUID());
    }

    /** Whether the docked suit can be called, by whom, and the button to change that. Only a STARLING can. */
    private void link(GuiGraphicsExtractor graphics, int x, int y) {
        SuitData suit = menu.suit();
        if (suit == null || suit.kind() != FormType.STARLING || !suit.finished()) return;
        boolean mine = linked(), other = !mine && strange(suit);
        graphics.fill(x, y + 1, x + 4, y + 7, mine ? VIOLET : other ? RED : 0xFF4A525E);
        graphics.text(font, text("link"), x + 7, y, LIGHT, false);
        List<FormattedCharSequence> lines = font.split(text(mine ? "link.mine" : other ? "link.other" : "link.none"), LINK_W + 2);
        for (int i = 0; i < Math.min(3, lines.size()); i++) graphics.text(font, lines.get(i), x, y + 11 + i * 9, mine ? VIOLET : other ? RED : DULL, false);
    }

    @Override
    protected void noise() {
        for (PadEffects.Blow blow : PadEffects.BLOWS) play(blow.sound(), blow.volume(), blow.pitch());
    }

    /** Sparks, off the parts the module went into. */
    @Override
    protected void burst(GuiGraphicsExtractor graphics, int x, int y, int w, int h, float turn) {
        long passed = Util.getMillis() - fittedAt;
        if (fitted == null || passed >= Hologram.FLASH) return;
        float time = passed / 1000F, left = 1F - (float) passed / Hologram.FLASH;
        RandomSource random = RandomSource.create(fittedAt);
        List<SuitPiece> pieces = Hologram.pieces(SuitLook.of(menu.kind()), fitted);
        if (pieces.isEmpty()) return;
        boolean starling = menu.kind() == FormType.STARLING;
        int count = (ModConfig.CLIENT.lessFlashing.get() ? 14 : 34) / pieces.size();
        for (SuitPiece piece : pieces) {
            Vector3f at = spot(piece, turn);
            for (int i = 0; i < count; i++) {
                double angle = random.nextDouble() * Math.PI * 2, speed = 25 + random.nextDouble() * 95;
                float life = 0.35F + 0.65F * random.nextFloat();
                if (1F - left > life) continue;
                int sx = Math.round(x + w / 2F + at.x + (float) (Math.cos(angle) * speed * time)), sy = Math.round(y + h / 2F + at.y + (float) (Math.sin(angle) * speed * time + 130 * time * time - 20 * time));
                int size = i % 3 == 0 && left > 0.5F ? 2 : 1;
                if (sx < x || sy < y || sx + size > x + w || sy + size > y + h) continue;
                graphics.fill(sx, sy, sx + size, sy + size, left > 0.7F ? starling ? 0xFFF4EEFF : 0xFFFFF3C4 : i % 2 == 0 ? starling ? 0xFFB79CFF : AMBER : starling ? 0xFF8A5CF0 : 0xFFF08A1E);
            }
        }
    }

    /** What is docked, and what the machine is doing. */
    @Override
    protected void state(GuiGraphicsExtractor graphics, int x, int y) {
        SuitData suit = menu.suit();
        SuitSection next = menu.next();
        Component name = suit == null ? text("suit_core") : next != null ? next.title() : Component.literal((int) (100L * suit.energy() / suit.capacity()) + " %");
        Component line = suit == null ? text("no_suit") : next != null ? text("section", next.index() + 1, SuitSection.of(next.suit).size()) : text("charge");
        graphics.text(font, name, x + LEFT + 21, y + 20, suit == null ? DULL : LIGHT, false);
        graphics.text(font, line, x + LEFT + 21, y + 30, suit == null ? RED : DULL, false);
        status(graphics, x + LEFT, y + 43);
        graphics.text(font, text("armour"), x + LEFT, y + GantryMenu.ARMOUR_Y - 11, DULL, false);
        link(graphics, x + LEFT, y + LINK_Y);
    }

    /** What the next section needs. */
    @Override
    protected void parts(GuiGraphicsExtractor graphics, int x, int y) {
        SuitSection next = menu.next();
        for (Supply supply : Supply.of(menu.kind())) {
            int top = y + GantryMenu.supplyY(supply.slot), left = x + PANEL + 1;
            graphics.fill(left - 1, top - 1, left + 17, top + 17, 0xFF0C0E11);
            ItemStack inside = menu.getSlot(supply.slot).getItem();
            graphics.outline(left - 1, top - 1, 18, 18, inside.isEmpty() || supply.accepts(inside) ? 0xFF4A525E : RED); // red: left over from the other suit
            int need = next == null ? 0 : next.needs(supply), have = menu.stored(supply);
            graphics.text(font, text("supply." + supply.name().toLowerCase(Locale.ROOT)), left + 20, need == 0 ? top + 4 : top, need == 0 ? DULL : have >= need ? AMBER : LIGHT, false);
            if (need == 0) continue;
            graphics.text(font, Math.min(have, need) + "/" + need, left + 20, top + 9, have >= need ? AMBER : RED, false);
        }
        int filled = next == null ? 0 : Math.round(menu.progress() * PANEL_W);
        if (next != null) graphics.fill(x + PANEL, y + BAR_Y, x + PANEL + PANEL_W, y + BAR_Y + 5, 0xFF0C0E11);
        if (filled > 0) {
            graphics.fill(x + PANEL, y + BAR_Y, x + PANEL + filled, y + BAR_Y + 5, DARK_AMBER);
            graphics.fill(x + PANEL, y + BAR_Y, x + PANEL + filled, y + BAR_Y + 1, AMBER);
        }
    }

    private void status(GuiGraphicsExtractor graphics, int x, int y) {
        Status status = menu.status();
        Component text = status == Status.NO_ARMS
                ? text("status.no_arms." + (menu.arm(true) ? "right" : menu.arm(false) ? "left" : "both"))
                : text("status." + status.name().toLowerCase(Locale.ROOT));
        int color = switch (status) {
            case NO_ARMS, MISSING, NO_POWER, LOW -> RED;
            case WELDING, CHARGING, READY, BUSY -> AMBER;
            case NO_SUIT, OCCUPIED -> DULL;
        };
        List<FormattedCharSequence> lines = font.split(text, LEFT_W);
        for (int i = 0; i < Math.min(4, lines.size()); i++) graphics.text(font, lines.get(i), x, y + i * 10, color, false);
    }

    @Override
    protected void wanted(GuiGraphicsExtractor graphics, int mx, int my) {
        for (Supply supply : Supply.of(menu.kind())) {
            if (menu.stored(supply) == 0 && isHovering(PANEL + 1, GantryMenu.supplyY(supply.slot), 16, 16, mx, my)) {
                graphics.setTooltipForNextFrame(text("wanted." + supply.name().toLowerCase(Locale.ROOT)), mx, my);
            }
        }
    }
}
