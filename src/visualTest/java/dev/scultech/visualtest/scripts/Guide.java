package dev.scultech.visualtest.scripts;

import dev.scultech.client.guide.GuideClient;
import dev.scultech.client.guide.GuideScreen;
import dev.scultech.guide.Guide.Page;
import dev.scultech.guide.GuideRecipes;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.display.SlotDisplay;

/** The book at several sizes, and the key over an item. Keys go through the real keyboard handler. */
public final class Guide {
    /** Scancode and character code of a key. */
    private static final int[] G = {10, 'g'}, ESC = {41, 27}, RIGHT = {79, 1073741903};
    private static Script script;
    private static ChestMenu chest;

    public static Script create() {
        script = new Script().hud(true).firstPerson(0, 4).run("no pause", mc -> mc.options.pauseOnLostFocus = false);
        script.server("give", player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dev.scultech.guide.Guide.BOOK.get()))).ticks(10);
        script.run("use", mc -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)).ticks(5).check("using the book opens it", () -> at("welcome")).shot("a_used");
        size(2, 1280, 720);
        for (Page page : dev.scultech.guide.Guide.PAGES) open(page.id(), "b2_" + page.id());
        key("press", 1, RIGHT).ticks(3).check("last page stays", () -> at("creative"));
        size(3, 1280, 720);
        for (String id : new String[] {"thermal_dynamo", "symbiote"}) open(id, "c3_" + id);
        size(4, 1280, 960);
        for (String id : new String[] {"welcome", "rivet_suit", "die_press", "reaver"}) open(id, "d4_" + id);
        open("symbiote", "d4_symbiote");
        key("press", 1, RIGHT).ticks(3).shot("d4_symbiote_next");
        size(1, 1280, 720);
        open("flux_conduit", "e1_flux_conduit");
        size(2, 1280, 720);
        key("press", 1, ESC).ticks(3).check("escape goes back to the world", () -> screen() == null);

        // In the world the key belongs to nobody of us.
        key("press", 1, G).ticks(20).check("no book in the world", () -> screen() == null);
        key("release", 0, G);
        holding();
        everyChapter();
        typing();
        if (net.neoforged.fml.ModList.get().isLoaded("jei")) jei();
        script.run("close", mc -> mc.gui.setScreen(null)).check("no two of our keys clash", () -> {
            var ours = java.util.Arrays.stream(Minecraft.getInstance().options.keyMappings).filter(key -> key.getName().contains("scultech")).toList();
            for (var a : ours) for (var b : ours) {
                if (a != b && a.getDefaultKey().equals(b.getDefaultKey()) && a.getKeyConflictContext().conflicts(b.getKeyConflictContext())) return false;
            }
            return ours.size() == 5;
        });
        return script;
    }

    /** Needs the JEI jars in run-visual/mods. */
    private static void jei() {
        script.run("inventory", mc -> {
            mc.gui.setScreen(null);
        }).server("survival", player -> player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL)).ticks(5).run("open", mc -> mc.gui.setScreen(new InventoryScreen(mc.player))).ticks(3)
                .run("only ours", mc -> mezz.jei.common.Internal.getJeiRuntime().getGuiRuntime().getIngredientFilter().setFilterText("@scultech")).ticks(20);
        overJei().ticks(5).shot("k_jei_hint");
        key("press", 1, G).ticks(15).check("a page opens from JEI", () -> screen() instanceof GuideScreen).shot("k_jei_held");
        key("release", 0, G);
        key("press", 1, ESC).ticks(5).check("back to the inventory", () -> screen() instanceof InventoryScreen);
        script.run("search field", mc -> {
            mc.mouseHandler.onMove(mc.getWindow().handle(), 1083, 688, 1, 0);
            mc.mouseHandler.onMove(mc.getWindow().handle(), 1084, 688, 1, 0);
            var left = new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0);
            mc.mouseHandler.onButton(mc.getWindow().handle(), left, 1);
            mc.mouseHandler.onButton(mc.getWindow().handle(), left, 0);
        }).ticks(3)
                .check("it has the focus", () -> mezz.jei.common.Internal.getJeiRuntime().getGuiRuntime().getIngredientListOverlay().hasKeyboardFocus());
        overJei().ticks(3);
        key("press", 1, G).run("letter", mc -> mc.keyboardHandler.charTyped(mc.getWindow().handle(), new CharacterEvent('g'))).ticks(20)
                .check("typing in JEI opens nothing", () -> screen() instanceof InventoryScreen).shot("k_jei_typed");
        key("release", 0, G);
        script.run("all again", mc -> mezz.jei.common.Internal.getJeiRuntime().getGuiRuntime().getIngredientFilter().setFilterText(""));
    }

    private static Script overJei() {
        return script.run("over the first item", mc -> {
            var grid = mezz.jei.common.Internal.getJeiRuntime().getGuiRuntime().getIngredientListOverlay().getGridBounds();
            double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
            for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), (grid.left() + 9) * scale + i, (grid.top() + 9) * scale, 1, 0);
        });
    }

    private static void holding() {
        script.server("chest", player -> {
            SimpleContainer items = new SimpleContainer(54);
            int i = 0;
            for (var item : BuiltInRegistries.ITEM) if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("scultech") && i < 54) items.setItem(i++, new ItemStack(item));
            items.setItem(31, new ItemStack(Items.IRON_INGOT));
            items.setItem(40, new ItemStack(dev.scultech.machine.Machines.THERMAL_DYNAMO.get()));
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> chest = ChestMenu.sixRows(id, inventory, items), Component.literal("Items")));
        }).ticks(5);
        hover(40).ticks(5).shot("f_hint");
        key("press", 1, G).ticks(5).shot("f_hint_half").ticks(12).check("the page of the item opens", () -> at("thermal_dynamo")).shot("g_held");
        key("release", 0, G);
        key("press", 1, ESC).ticks(5).check("back in the chest", () -> screen() instanceof ContainerScreen)
                .check("the server never closed it", () -> Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayers().getFirst().containerMenu == chest);
        hover(31).ticks(2);
        key("press", 1, G).ticks(20).check("no page for a foreign item", () -> screen() instanceof ContainerScreen);
        key("release", 0, G);
        hover(40).ticks(2);
        key("press", 1, G).ticks(4);
        key("release", 0, G).ticks(20).check("a short press does nothing", () -> screen() instanceof ContainerScreen);
        script.run("take", mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, 31, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, mc.player)).ticks(5)
                .run("open over a carried item", mc -> GuideClient.open(page("die_press"))).ticks(5).shot("h_carrying");
        key("press", 1, ESC).ticks(5).check("still carried, here and on the server", () -> Minecraft.getInstance().player.containerMenu.getCarried().is(Items.IRON_INGOT)
                && chest.getCarried().is(Items.IRON_INGOT)).shot("h_carried");
        script.run("open again", mc -> GuideClient.open(page("die_press"))).ticks(3).server("server closes", player -> player.closeContainer()).ticks(5)
                .check("the book goes with the container", () -> screen() == null);
    }

    /** One item of every chapter, through the real key. */
    private static void everyChapter() {
        String[][] items = {{"iron_plate", "plates"}, {"sculk_fibre", "living_parts"}, {"flux_conduit", "flux_conduit"}, {"gantry_arm", "gantry"}, {"leap_jets", "modules"}, {"biopsy_probe", "spore"},
                {"symbiote", "symbiote"}, {"node_upgrade_2", "node_upgrades"}, {"creative_ichor_source", "creative"}};
        script.server("chest", player -> {
            SimpleContainer container = new SimpleContainer(54);
            for (int i = 0; i < items.length; i++) container.setItem(i, new ItemStack(BuiltInRegistries.ITEM.getValue(dev.scultech.SculTech.id(items[i][0]))));
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> chest = ChestMenu.sixRows(id, inventory, container), Component.literal("Items")));
        }).ticks(5);
        for (int i = 0; i < items.length; i++) {
            String page = items[i][1];
            hover(i).ticks(2);
            key("press", 1, G).ticks(13).check(items[i][0] + " opens " + page, () -> at(page));
            key("release", 0, G);
            key("press", 1, ESC).ticks(3);
        }
        script.run("close", mc -> mc.gui.setScreen(null)).ticks(3);
    }

    /** With a page's item in the inventory under the mouse, and the name field in use. */
    private static void typing() {
        for (boolean search : new boolean[] {false, true}) {
            script.run("creative", mc -> {
                try {
                    var tab = CreativeModeInventoryScreen.class.getDeclaredField("selectedTab");
                    tab.setAccessible(true);
                    tab.set(null, search ? net.minecraft.world.item.CreativeModeTabs.searchTab()
                            : BuiltInRegistries.CREATIVE_MODE_TAB.stream().filter(each -> BuiltInRegistries.CREATIVE_MODE_TAB.getKey(each).getNamespace().equals("scultech")).findFirst().orElseThrow());
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                mc.gui.setScreen(new InventoryScreen(mc.player));
            }).ticks(5);
            hover(0).ticks(3).shot(search ? "j_search" : "j_creative");
            key("press", 1, G).run("letter", mc -> mc.keyboardHandler.charTyped(mc.getWindow().handle(), new CharacterEvent('g'))).ticks(20)
                    .check(search ? "typing in the search opens nothing" : "the page opens from the creative menu", () -> search != screen() instanceof GuideScreen).shot(search ? "j_search_typed" : "j_creative_held");
            key("release", 0, G);
            script.run("close", mc -> mc.gui.setScreen(null)).ticks(3);
        }
        script.server("anvil", player -> {
            player.level().setBlockAndUpdate(player.blockPosition().east(), net.minecraft.world.level.block.Blocks.ANVIL.defaultBlockState());
            player.getInventory().setItem(9, new ItemStack(dev.scultech.machine.Machines.SERVO.get()));
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new AnvilMenu(id, inventory, net.minecraft.world.inventory.ContainerLevelAccess.create(p.level(), p.blockPosition().east())),
                    Component.literal("Anvil")));
        }).ticks(5);
        script.run("item in", mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, 30, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, mc.player)).ticks(5);
        hover(3).ticks(3);
        key("press", 1, G).run("letter", mc -> mc.keyboardHandler.charTyped(mc.getWindow().handle(), new CharacterEvent('g'))).ticks(20)
                .check("typing in the anvil opens nothing", () -> screen() instanceof AnvilScreen).shot("i_anvil");
        key("release", 0, G);
    }

    private static Script open(String id, String shot) {
        return script.run("page " + id, mc -> GuideClient.open(page(id))).ticks(3).shot(shot);
    }

    private static void size(int scale, int width, int height) {
        script.run("size " + scale, mc -> {
            mc.getWindow().setWindowed(width, height);
            mc.options.guiScale().set(scale);
        }).ticks(8);
    }

    private static Script key(String what, int action, int[] key) {
        return script.run(what + " " + key[0], mc -> mc.keyboardHandler.keyPress(mc.getWindow().handle(), action, new KeyEvent(key[0], key[1], 0, false)));
    }

    /** Moves the mouse onto a slot of the open menu. */
    private static Script hover(int slot) {
        return script.run("hover " + slot, mc -> {
            var menu = (AbstractContainerScreen<?>) mc.gui.screen();
            var at = menu.getMenu().getSlot(slot);
            double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
            boolean creative = menu instanceof CreativeModeInventoryScreen;
            int width = creative ? 195 : 176, height = menu instanceof ContainerScreen ? 222 : creative ? 136 : 166; // of the menus used here
            double x = ((menu.width - width) / 2 + at.x + 8) * scale, y = ((menu.height - height) / 2 + at.y + 8) * scale;
            for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), x + i, y, 1, 0);
        });
    }

    private static Page page(String id) {
        return dev.scultech.guide.Guide.PAGES.stream().filter(page -> page.id().equals(id)).findFirst().orElseThrow();
    }

    private static boolean at(String id) {
        return screen() instanceof GuideScreen book && book.page().id().equals(id);
    }

    private static net.minecraft.client.gui.screens.Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }

    private Guide() {}
}
