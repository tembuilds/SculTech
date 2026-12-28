package dev.scultech.client.guide;

import com.mojang.blaze3d.platform.InputConstants;
import dev.scultech.guide.Guide;
import dev.scultech.guide.GuideBookItem;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jspecify.annotations.Nullable;

/**
 * Holding the guide key over an item opens its page, in every menu. It listens to the events of screens only, never to KeyMapping.isDown, so in the world
 * the same key stays free for the form. The item is the one whose tooltip was drawn last, whoever drew it.
 */
public final class GuideClient {
    /** For the JEI plugin: the item under the mouse in one of its lists, if it draws no tooltip of its own for it. */
    public static Supplier<ItemStack> hoveredElsewhere = () -> ItemStack.EMPTY;
    /** For the JEI plugin: true while its search field has the focus. */
    public static BooleanSupplier typingElsewhere = () -> false;

    /** Milliseconds. */
    private static final long HOLD = 500;
    private static final int GREY = 0x76828D;

    private static @Nullable KeyMapping key;
    /** The key went down in a menu and nobody else wanted it. */
    private static boolean down;
    private static ItemStack tooltip = ItemStack.EMPTY;
    /** The page that is about to open, and since when. */
    private static Guide.@Nullable Page holding;
    private static long since;

    private GuideClient() {}

    /** After HudClient, whose keys bring the category. */
    public static void register(IEventBus modBus) {
        GuideBookItem.opener = () -> open(null);
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            key = new KeyMapping("key.scultech.guide", KeyConflictContext.GUI, InputConstants.Type.KEYBOARD, InputConstants.KEY_G,
                    KeyMapping.get("key.scultech.form").getCategory()); // the very same object, or the controls screen shows a second heading
            event.register(key);
        });
        IEventBus game = NeoForge.EVENT_BUS;
        // Post: only what neither the screen nor another mod has used.
        game.addListener((ScreenEvent.KeyPressed.Post event) -> {
            if (!event.getKeyEvent().repeat() && key.isActiveAndMatches(event.getKeyEvent())) down = true;
        });
        game.addListener(EventPriority.HIGHEST, true, ScreenEvent.KeyReleased.Pre.class, event -> {
            if (key.matches(event.getKeyEvent())) down = false;
        });
        game.addListener((ScreenEvent.MouseButtonPressed.Pre event) -> {
            if (key.isActiveAndMatchesMouse(event.getMouseButtonEvent())) down = true;
        });
        game.addListener(EventPriority.HIGHEST, true, ScreenEvent.MouseButtonReleased.Pre.class, event -> {
            if (key.matchesMouse(event.getMouseButtonEvent())) down = false;
        });
        // A letter that somebody takes is being typed, also into fields we know nothing about: then Post never comes.
        boolean[] was = new boolean[1];
        game.addListener(EventPriority.HIGHEST, true, ScreenEvent.CharacterTyped.Pre.class, event -> {
            was[0] = down;
            down = false;
        });
        game.addListener((ScreenEvent.CharacterTyped.Post event) -> down = was[0]);
        game.addListener((RenderTooltipEvent.Pre event) -> {
            if (!event.getItemStack().isEmpty()) tooltip = event.getItemStack();
        });
        game.addListener((RenderFrameEvent.Post event) -> frame());
        game.addListener(GuideClient::hint);
    }

    private static boolean listening(@Nullable Screen screen) {
        return screen != null && !screen.isInputCaptured() && !typingElsewhere.getAsBoolean();
    }

    private static void frame() {
        Screen screen = Minecraft.getInstance().gui.screen();
        if (screen == null) down = false; // let go of in the world, no screen hears that
        Guide.Page page = null;
        if (down && listening(screen)) {
            ItemStack elsewhere = hoveredElsewhere.get();
            page = Guide.pageOf((elsewhere.isEmpty() ? tooltip : elsewhere).getItem());
        }
        tooltip = ItemStack.EMPTY;
        if (page != holding) {
            holding = page;
            since = Util.getMillis();
        } else if (page != null && Util.getMillis() - since >= HOLD) {
            down = false;
            holding = null;
            open(page);
        }
    }

    /** The words fill with colour while the key is held. */
    private static void hint(ItemTooltipEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        // Search indexes ask for tooltips too: without a player, or from other threads.
        if (event.getEntity() == null || !minecraft.isSameThread() || key == null || key.isUnbound() || !listening(minecraft.gui.screen())) return;
        Guide.Page page = Guide.pageOf(event.getItemStack().getItem());
        if (page == null || minecraft.gui.screen() instanceof GuideScreen book && book.page() == page) return;
        String text = Component.translatable("tooltip.scultech.guide", key.getTranslatedKeyMessage()).getString();
        int lit = page == holding ? (int) Math.min(text.length(), text.length() * (Util.getMillis() - since) / HOLD) : 0;
        event.getToolTip().add(Component.literal(text.substring(0, lit)).withColor(Guide.KEY_COLOUR).append(Component.literal(text.substring(lit)).withColor(GREY)));
    }

    /**
     * Null: where the reader left off. Over another screen the book is a layer: the screen below is neither closed nor told anything, so its container
     * stays open and whatever hangs on the mouse stays there. If the server closes the container, both go.
     */
    public static void open(Guide.@Nullable Page page) {
        var gui = Minecraft.getInstance().gui;
        if (gui.screen() instanceof GuideScreen book) book.show(page);
        else if (gui.screen() == null) gui.setScreen(new GuideScreen(page));
        else gui.pushScreenLayer(new GuideScreen(page));
    }
}
