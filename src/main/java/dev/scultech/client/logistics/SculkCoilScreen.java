package dev.scultech.client.logistics;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.gui.ModContainerScreen;
import dev.scultech.logistics.SculkCoil;
import dev.scultech.logistics.SculkCoilMenu;
import dev.scultech.logistics.SculkCoilMenu.Offer;
import dev.scultech.logistics.SculkCoilMenu.Toggle;
import dev.scultech.logistics.SculkCoilMenu.Update;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Energy channels on the left, one click connects. On the right what the coil does. Shows only what the server has said. */
public final class SculkCoilScreen extends ModContainerScreen<SculkCoilMenu> {
    /** Same places as in tools/CoilArt.java. */
    private static final int LIST_X = 10, LIST_Y = 30, LIST_W = 104, LIST_H = 108, SIDE_X = 126, SIDE_W = 124, CORE_Y = 20, ROW = 13;
    private static final int BONE = 0xFFD8CEB2, FAINT = 0xFF8C9A93;
    private static final Identifier BACK = SculTech.id("textures/gui/container/sculk_coil.png"), CORE = SculTech.id("container/sculk_coil/core");

    private Channels list;

    public SculkCoilScreen(SculkCoilMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, SculkCoilMenu.WIDTH, SculkCoilMenu.HEIGHT);
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("gui.scultech.coil." + key, args);
    }

    @Override
    protected void init() {
        super.init();
        list = addRenderableWidget(new Channels());
        list.follow();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        list.follow();
    }

    /** The end of a language key. */
    private static String status(Update now) {
        return !now.linked() ? "not_connected" : now.state() == SculkCoil.State.DISCONNECTED ? "no_energy" : now.state().getSerializedName();
    }

    private static int colour(Update now) {
        return switch (now.state()) {
            case DISCONNECTED -> 0xFFF0604A;
            case IDLE -> 0xFF29B4C0;
            case ACTIVE -> 0xFF7DF3FA;
        };
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, BACK, leftPos, topPos, 0, 0, imageWidth, imageHeight, 512, 256);
        ghosts(graphics);
        Update now = menu.known();
        if (now == null) return;
        boolean active = now.state() == SculkCoil.State.ACTIVE;
        float beat = active ? 0.8F + 0.2F * Mth.sin(Util.getMillis() % 100_000 / 120F) : now.state() == SculkCoil.State.IDLE ? 0.6F + 0.15F * Mth.sin(Util.getMillis() % 100_000 / 700F) : 0.55F;
        graphics.blitSprite(GuiPipeline.TEXTURED, CORE, leftPos + SIDE_X + SIDE_W / 2 - 16, topPos + CORE_Y, 32, 32, ARGB.color(beat, colour(now)));
        if (now.joined() < 0) return;
        // From the connected channel to the coil. Runs while energy does.
        int light = NodeScreen.light(now.channels().get(now.joined()).channel().colour()), x0 = leftPos + LIST_X + LIST_W, x1 = leftPos + SIDE_X, y = list.lightY(now.joined());
        graphics.fill(x0, y - 1, x1, y + 2, ARGB.color(70, light));
        graphics.fill(x0, y, x1, y + 1, light);
        if (!active) return;
        int at = x0 + (int) (Util.getMillis() / 40 % (x1 - x0));
        graphics.fill(at - 1, y - 1, at + 2, y + 2, ARGB.color(200, ARGB.srgbLerp(0.6F, light, -1)));
    }

    /** What belongs into the empty slot, faint: one of the two after the other. */
    private void ghosts(GuiGraphicsExtractor graphics) {
        if (menu.upgraded()) return;
        int x = leftPos + SculkCoilMenu.UPGRADE_X, y = topPos + SculkCoilMenu.UPGRADE_Y;
        ItemStack infinite = new ItemStack(SculkCoil.INFINITE_RANGE_UPGRADE.get()), dimensional = new ItemStack(SculkCoil.DIMENSIONAL_UPGRADE.get());
        graphics.fakeItem(Util.getMillis() / 1_500 % 2 == 0 ? infinite : dimensional, x, y);
        graphics.fill(x, y, x + 16, y + 16, 0xC00C1C21);
        if (graphics.mouseX() >= x && graphics.mouseX() < x + 16 && graphics.mouseY() >= y && graphics.mouseY() < y + 16 && menu.getCarried().isEmpty())
            graphics.setComponentTooltipForNextFrame(font, List.of(text("upgrade.empty"), infinite.getHoverName().copy().withStyle(ChatFormatting.GRAY), dimensional.getHoverName().copy().withStyle(ChatFormatting.GRAY)), graphics.mouseX(), graphics.mouseY());
    }

    private static Component range(Update now) {
        return switch (now.reach()) {
            case NEAR -> text("range.near", String.format(Locale.ROOT, "%.0f", ModConfig.SYNCED.coilRange.get()));
            case DIMENSION -> text("range.dimension");
            case EVERYWHERE -> text("range.everywhere");
        };
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        NodeScreen.line(graphics, font, title, 10, 7, 236, BONE);
        NodeScreen.line(graphics, font, text("channels"), LIST_X, 18, LIST_W, FAINT);
        Component upgrades = text("upgrades");
        NodeScreen.line(graphics, font, upgrades, 218 - Math.min(60, font.width(upgrades)) / 2, 152, 60, FAINT);
        Update now = menu.known();
        if (now == null) return;
        if (now.channels().isEmpty()) graphics.textWithWordWrap(font, text("empty"), LIST_X + 4, LIST_Y + 4, LIST_W - 8, FAINT);
        int x = SIDE_X + 4, width = SIDE_W - 8;
        Component status = text("status." + status(now));
        NodeScreen.line(graphics, font, status, SIDE_X + SIDE_W / 2 - Math.min(width, font.width(status)) / 2, 56, width, colour(now));
        NodeScreen.line(graphics, font, text("rate", String.format(Locale.ROOT, "%,d", now.rate())), x, 68, width, BONE);
        graphics.fill(x, 78, x + width, 81, 0xFF020405);
        graphics.fill(x, 78, x + (int) ((long) width * Math.min(now.rate(), ModConfig.SYNCED.coilRate.get()) / Math.max(1, ModConfig.SYNCED.coilRate.get())), 81, colour(now));
        NodeScreen.line(graphics, font, now.charged() == 0 ? text("charged.none") : now.charged() == 1 ? text("charged.one") : text("charged.many", now.charged()), x, 85, width, BONE);
        NodeScreen.line(graphics, font, range(now), x, 96, width, now.reach() == SculkCoil.Reach.NEAR ? BONE : 0xFF7DF3FA);
        if (now.state() != SculkCoil.State.ACTIVE) graphics.textWithWordWrap(font, text("hint." + status(now) + (now.state() == SculkCoil.State.IDLE && now.reach() != SculkCoil.Reach.NEAR ? ".far" : "")), x, 109, width, FAINT);
    }

    private final class Channels extends SculkList<Channels.Row> {
        Channels() {
            super(SculkCoilScreen.this.minecraft, leftPos + LIST_X, topPos + LIST_Y, LIST_W, LIST_H, ROW);
        }

        /** Rows are made anew only when channels come or go; the rest is always read from the menu. */
        void follow() {
            List<Offer> now = menu.known() == null ? List.of() : menu.known().channels();
            boolean same = now.size() == children().size();
            for (int i = 0; same && i < now.size(); i++) same = children().get(i).owner.equals(now.get(i).owner()) && children().get(i).id == now.get(i).channel().id();
            if (same) return;
            replaceEntries(now.stream().map(entry -> new Row(entry.owner(), entry.channel().id())).toList());
            refreshScrollAmount();
        }

        int lightY(int row) {
            return row >= children().size() ? getY() + 2 : Math.clamp(children().get(row).getY() + ROW / 2, getY() + 2, getBottom() - 3);
        }

        private final class Row extends ObjectSelectionList.Entry<Row> {
            private final UUID owner;
            private final int id;

            Row(UUID owner, int id) {
                this.owner = owner;
                this.id = id;
            }

            /** Null for a moment when the channel is gone. */
            private Offer entry() {
                return menu.known().channels().stream().filter(entry -> entry.channel().id() == id && entry.owner().equals(owner)).findFirst().orElse(null);
            }

            private boolean joined(Offer entry) {
                return menu.known().joined() >= 0 && menu.known().channels().get(menu.known().joined()).equals(entry);
            }

            private boolean toggle() {
                AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
                ClientPacketDistributor.sendToServer(new Toggle(menu.containerId, owner, id));
                return true;
            }

            @Override
            public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
                return super.mouseClicked(event, doubleClick) && toggle();
            }

            @Override
            public boolean keyPressed(KeyEvent event) {
                return event.isSelection() && toggle();
            }

            @Override
            public Component getNarration() {
                Offer entry = entry();
                return entry == null ? Component.empty() : Component.literal(entry.channel().name()).append(", ").append(text(joined(entry) ? "row.connected" : "row.connect"));
            }

            @Override
            public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
                Offer entry = entry();
                if (entry == null) return;
                int x = getX(), y = getY(), right = x + getWidth(), colour = NodeScreen.light(entry.channel().colour());
                boolean joined = joined(entry);
                if (joined) {
                    graphics.fill(x, y, right, y + ROW, ARGB.color(70, colour));
                    graphics.fill(right, y + ROW / 2, Channels.this.getRight(), y + ROW / 2 + 1, colour);
                }
                if (hovered) graphics.fill(x, y, right, y + ROW, 0x20FFFFFF);
                if (isFocused() && Channels.this.isFocused() && minecraft.getLastInputType().isKeyboard()) graphics.outline(x, y, getWidth(), ROW, BONE);
                graphics.outline(x + 3, y + 2, 6, 9, colour);
                if (joined) graphics.fill(x + 4, y + 3, x + 8, y + 10, colour);
                NodeScreen.line(graphics, font, Component.literal(entry.channel().name()), x + 12, y + 3, getWidth() - 14, joined ? 0xFFFFFFFF : BONE);
                if (hovered) graphics.setComponentTooltipForNextFrame(font, List.of(Component.literal(entry.channel().name()), text("row.owner", entry.ownerName()).withStyle(ChatFormatting.GRAY),
                        text(joined ? "row.connected" : "row.connect").withStyle(ChatFormatting.GRAY)), graphics.mouseX(), graphics.mouseY());
            }
        }
    }
}
