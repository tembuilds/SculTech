package dev.scultech.client.silt;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.gantry.Hologram;
import dev.scultech.client.gantry.SuitScreen;
import dev.scultech.client.gui.IronButton;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.suit.SuitLook;
import dev.scultech.client.render.suit.SuitPiece;
import dev.scultech.form.Implanting;
import dev.scultech.form.Implanting.Answer;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.gantry.GantryMenu.Tab;
import dev.scultech.silt.FabricatorBlockEntity;
import dev.scultech.silt.FabricatorBlockEntity.Part;
import dev.scultech.silt.FabricatorMenu;
import dev.scultech.silt.Silt;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/** The table's screen: the SILT of whoever looks at it, or the one in the table. On its left what the table has to say, and the button to lie down. */
public final class FabricatorScreen extends SuitScreen<FabricatorMenu> {
    private static final Identifier BACKGROUND = SculTech.id("textures/gui/container/fabricator.png");
    private static final int LIME = 0xFFB8FF3C, POWER_Y = FabricatorMenu.PART_Y + Part.values().length * FabricatorMenu.PART_STEP + 4;
    /** Milliseconds that the grains take into the hologram. */
    private static final int DRINK = 900;

    private IronButton lie;

    FabricatorScreen(FabricatorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, FabricatorMenu.WIDTH, FabricatorMenu.HEIGHT);
    }

    private static Component own(String key, Object... args) {
        return Component.translatable("gui.scultech.fabricator." + key, args);
    }

    @Override
    protected Identifier background() {
        return BACKGROUND;
    }

    @Override
    protected int bottom() {
        return FabricatorMenu.HEIGHT - 11;
    }

    @Override
    protected float progress() {
        return 0F;
    }

    @Override
    protected ItemStack example() {
        return new ItemStack(Silt.CORE.get());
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

    // ---- lying down

    private boolean hosts() {
        return Implanting.hosts(minecraft.player);
    }

    /** One that was taken out lies in the table. */
    private boolean again() {
        return menu.getSlot(FabricatorBlockEntity.IMPLANT).hasItem();
    }

    private static String fe(int amount) {
        return String.format("%,d", amount);
    }

    @Override
    protected void buttons() {
        lie = addRenderableWidget(new IronButton(leftPos + LEFT, topPos + 119, LEFT_W, 20, own("lie_down"), null,
                () -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, FabricatorMenu.LIE_DOWN)));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        lie.active = menu.status() == Answer.READY;
        lie.setMessage(own(hosts() ? "take_out" : "lie_down"));
        lie.setTooltip(Tooltip.create(!lie.active ? status() : hosts() ? own("take_out.hint") : own("lie_down.hint", fe(Implanting.price(again())))));
    }

    private Component status() {
        Answer answer = menu.status();
        if (answer == Answer.NO_POWER) return own("status.no_power", fe(Implanting.price(again())));
        return own("status." + (answer == Answer.READY && hosts() ? "ready_out" : answer.key()));
    }

    @Override
    protected void state(GuiGraphicsExtractor graphics, int x, int y) {
        SuitData suit = menu.suit();
        boolean ready = menu.status() == Answer.READY || menu.status() == Answer.BUSY;
        Component name = suit == null ? own(ready ? "new" : "nothing") : Component.literal((int) (100L * suit.energy() / suit.capacity()) + " %");
        graphics.text(font, name, x + LEFT + 21, y + (suit == null ? 25 : 20), suit == null && !ready ? DULL : LIGHT, false);
        if (suit != null) graphics.text(font, own(hosts() ? "yours" : "table"), x + LEFT + 21, y + 30, DULL, false);
        List<FormattedCharSequence> lines = font.split(status(), LEFT_W);
        for (int i = 0; i < Math.min(6, lines.size()); i++) graphics.text(font, lines.get(i), x + LEFT, y + 45 + i * 10, ready ? AMBER : RED, false);
    }

    @Override
    protected void parts(GuiGraphicsExtractor graphics, int x, int y) {
        boolean needed = !hosts() && !again(); // the one that is there needs no parts any more
        for (Part part : Part.values()) {
            int left = x + FabricatorMenu.PART_X, top = y + FabricatorMenu.PART_Y + part.ordinal() * FabricatorMenu.PART_STEP, have = menu.stored(part);
            graphics.fill(left - 1, top - 1, left + 17, top + 17, 0xFF0C0E11);
            graphics.outline(left - 1, top - 1, 18, 18, 0xFF4A525E);
            graphics.text(font, own("part." + part.name().toLowerCase(Locale.ROOT)), left + 20, needed ? top : top + 4, !needed ? DULL : have >= part.count ? AMBER : LIGHT, false);
            if (needed) graphics.text(font, have + "/" + part.count, left + 20, top + 9, have >= part.count ? AMBER : RED, false);
        }
        if (hosts()) return;
        // How much of the price is there: the bar below the monitor shows how full the table is.
        int price = Implanting.price(again()), left = x + PANEL, top = y + POWER_Y;
        float share = price == 0 ? 1F : Math.min(1F, (float) menu.energy() / price);
        graphics.text(font, own("power"), left, top, LIGHT, false);
        Component percent = Component.literal((int) (share * 100F) + " %");
        graphics.text(font, percent, left + PANEL_W - font.width(percent), top, share >= 1F ? AMBER : RED, false);
        graphics.fill(left, top + 11, left + PANEL_W, top + 16, 0xFF0C0E11);
        int filled = Math.round(share * PANEL_W);
        graphics.fill(left, top + 11, left + filled, top + 16, DARK_AMBER);
        graphics.fill(left, top + 11, left + filled, top + 12, AMBER);
    }

    @Override
    protected void wanted(GuiGraphicsExtractor graphics, int mx, int my) {
        for (Part part : Part.values()) {
            if (menu.stored(part) == 0 && isHovering(FabricatorMenu.PART_X, FabricatorMenu.PART_Y + part.ordinal() * FabricatorMenu.PART_STEP, 16, 16, mx, my)) {
                graphics.setTooltipForNextFrame(own("wanted." + part.name().toLowerCase(Locale.ROOT)), mx, my);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (menu.getCarried().isEmpty() && !again() && isHovering(FabricatorMenu.IMPLANT_X, FabricatorMenu.IMPLANT_Y, 16, 16, graphics.mouseX(), graphics.mouseY())) {
            graphics.setTooltipForNextFrame(own("wanted.implant"), graphics.mouseX(), graphics.mouseY());
        }
    }

    // ---- a module goes in

    @Override
    protected void noise() {
        play(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9F, 0.7F);
        for (FabricatorEffects.Hum hum : FabricatorEffects.HUM) play(hum.sound(), hum.volume(), hum.pitch());
    }

    /** No sparks: the swarm comes from all sides and sinks into the parts that have it now. */
    @Override
    protected void burst(GuiGraphicsExtractor graphics, int x, int y, int w, int h, float turn) {
        long passed = Util.getMillis() - fittedAt;
        if (fitted == null || passed >= DRINK) return;
        List<SuitPiece> pieces = Hologram.pieces(SuitLook.of(menu.kind()), fitted);
        if (pieces.isEmpty()) return;
        float time = (float) passed / DRINK;
        RandomSource random = RandomSource.create(fittedAt);
        int glow = shown.glow() == 0 ? LIME : shown.glow(), count = (ModConfig.CLIENT.lessFlashing.get() ? 40 : 90) / pieces.size();
        for (SuitPiece piece : pieces) {
            Vector3f at = spot(piece, turn);
            for (int i = 0; i < count; i++) {
                float angle = random.nextFloat() * (float) Math.PI * 2F, far = 40F + 35F * random.nextFloat(), starts = 0.45F * random.nextFloat();
                float t = Ease.between(time, starts, starts + 0.55F), left = 1F - t * t;
                if (t <= 0F || t >= 1F) continue;
                float swirl = angle + left * 1.4F;
                int sx = Math.round(x + w / 2F + at.x + (float) Math.cos(swirl) * far * left), sy = Math.round(y + h / 2F + at.y + (float) Math.sin(swirl) * far * left), size = i % 3 == 0 ? 2 : 1;
                if (sx < x || sy < y || sx + size > x + w || sy + size > y + h) continue;
                graphics.fill(sx, sy, sx + size, sy + size, i % 4 == 0 ? glow : i % 2 == 0 ? 0xFF8995A0 : 0xFF566069);
            }
        }
    }
}
