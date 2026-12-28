package dev.scultech.client.creative;

import dev.scultech.SculTech;
import dev.scultech.client.gui.ModButton;
import dev.scultech.mixin.CreativeScreenAccess;
import dev.scultech.registry.ModTab;
import dev.scultech.registry.ThemedTab;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** The button in the head of our creative tab: tech items or sculk items. Sits right above the slots, where other tabs have their search box. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class TabSwitch extends ModButton {
    private static final int WIDTH = 34, HEIGHT = 12;
    private static final int PAGE_WIDTH = 195, PAGE_HEIGHT = 136, FRAME = 5;

    private final CreativeModeInventoryScreen screen;

    private TabSwitch(CreativeModeInventoryScreen screen) {
        super(screen.getLeftPos() + 171 - WIDTH, screen.getTopPos() + 5, WIDTH, HEIGHT, Component.empty());
        this.screen = screen;
        describe();
    }

    private static ThemedTab tab() {
        return (ThemedTab) ModTab.MAIN.get();
    }

    private static boolean open() {
        return CreativeScreenAccess.scultech$openTab() == tab();
    }

    private void describe() {
        Component text = Component.translatable("gui.scultech.tab.show_" + tab().theme().other().id);
        setMessage(text);
        setTooltip(Tooltip.create(text, null)); // the narrator reads the message already
    }

    @Override
    public void onPress(InputWithModifiers input) {
        tab().show(tab().theme().other());
        ((CreativeScreenAccess) screen).scultech$showTab(tab());
        describe();
    }

    /** The screen keeps its widgets when another tab is opened. */
    @Override
    public boolean isVisible() {
        return super.isVisible() && open();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        String sprite = "container/creative_tab/switch_" + tab().theme().id + (isHighlighted() ? "_hover" : "");
        graphics.blitSprite(GuiPipeline.TEXTURED, SculTech.id(sprite), getX(), getY(), width, height);
        if (isPressed()) graphics.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0x50000000);
    }

    @SubscribeEvent
    static void addButton(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof CreativeModeInventoryScreen screen) event.addListener(new TabSwitch(screen));
    }

    /** The look of the tab itself is fixed to grey, so ours goes over it while it is open. One pixel longer, to open the frame of the page. */
    @SubscribeEvent
    static void drawTab(ScreenEvent.Render.Background event) {
        if (!(event.getScreen() instanceof CreativeModeInventoryScreen screen) || !open()) return;
        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof TabNavigationBar bar)) continue;
            for (GuiEventListener button : bar.children()) {
                if (!(button instanceof TabButton tab) || !tab.isSelected()) continue;
                boolean top = tab.getY() < screen.getTopPos();
                // The grey one reaches over the frame of the page: put the frame back, and let it run straight on where the tab stands at a corner.
                int x = tab.getX(), column = x - screen.getLeftPos(), frame = top ? 0 : PAGE_HEIGHT - FRAME;
                frame(event.getGuiGraphics(), x, screen.getTopPos() + frame, column, frame, tab.getWidth());
                if (column == 0) frame(event.getGuiGraphics(), x, screen.getTopPos() + frame, 0, 10, FRAME);
                int end = tab.getWidth() - FRAME;
                if (column + tab.getWidth() == PAGE_WIDTH) frame(event.getGuiGraphics(), x + end, screen.getTopPos() + frame, column + end, 10, FRAME);
                event.getGuiGraphics().blitSprite(GuiPipeline.TEXTURED, SculTech.id("container/creative_tab/" + (top ? "top_" : "bottom_") + tab().theme().id),
                        tab.getX(), tab.getY() - (top ? 0 : 1), tab.getWidth(), tab.getHeight() + 1);
                event.getGuiGraphics().fakeItem(tab().getIconItem(), tab.getX() + 5, tab.getY() + (top ? 9 : 7));
                return;
            }
        }
    }

    /** A piece of the page, five pixels high. */
    private static void frame(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width) {
        graphics.blit(GuiPipeline.TEXTURED, tab().getBackgroundTexture(), x, y, u, v, width, FRAME, 256, 256);
    }
}
