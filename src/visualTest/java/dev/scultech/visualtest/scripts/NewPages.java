package dev.scultech.visualtest.scripts;

import dev.scultech.client.guide.GuideClient;
import dev.scultech.guide.Guide;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;

/** The guide pages and the JEI pages of the machines of V5 phase 6 (JEI needs its jar in run-visual/mods). */
public final class NewPages {
    private static final String[] MACHINES = {"symbiote_generator", "laser_focuser", "core_drill", "ichor_geode", "fluid_tank", "ichor_tank"};

    public static Script create() {
        Script script = new Script().hud(true).firstPerson(0, 4).run("no pause", mc -> mc.options.pauseOnLostFocus = false).ticks(20).run("no toasts", mc -> mc.gui.toastManager().clear());
        for (int scale : new int[] {2, 4}) {
            script.run("size", mc -> {
                mc.getWindow().setWindowed(1280, scale == 4 ? 960 : 720);
                mc.options.guiScale().set(scale);
            }).ticks(8);
            for (String id : MACHINES) page(script, id, scale);
            for (String id : new String[] {"star_core", "die_press", "cradle", "upgrades", "ichor_fluid"}) page(script, id, scale);
        }
        script.run("size", mc -> {
            mc.getWindow().setWindowed(1280, 720);
            mc.options.guiScale().set(3);
        }).ticks(8);
        if (net.neoforged.fml.ModList.get().isLoaded("jei")) {
            script.screen("inventory", () -> new InventoryScreen(Minecraft.getInstance().player)).ticks(5);
            for (String type : new String[] {"focusing", "crystal_growing", "pressing", "implanting"}) script.run("JEI " + type, mc -> Jei.show(type)).ticks(10).shot("jei_" + type);
            script.run("uses of ichor", mc -> Jei.uses()).ticks(10).shot("jei_uses_of_ichor_bucket");
        }
        return script.run("close", mc -> mc.gui.setScreen(null)).ticks(3);
    }

    /** Every sheet of it, by the arrow key, until the next page would open. */
    static void page(Script script, String id, int scale) {
        Guide.Page page = Guide.PAGES.stream().filter(each -> each.id().equals(id)).findFirst().orElseThrow();
        script.run("page " + id, mc -> GuideClient.open(page)).ticks(3).shot("g" + scale + "_" + id);
        for (int sheet = 2; sheet <= (scale == 4 ? 3 : 2); sheet++) {
            script.run("next", mc -> mc.keyboardHandler.keyPress(mc.getWindow().handle(), 1, new net.minecraft.client.input.KeyEvent(79, 1073741903, 0, false))).ticks(3).shot("g" + scale + "_" + id + "_" + sheet);
        }
    }

    /** Apart, so that it is only loaded with JEI. */
    private static final class Jei {
        static void show(String type) {
            var runtime = mezz.jei.common.Internal.getJeiRuntime();
            runtime.getGuiRuntime().getRecipesGui().showTypes(List.of(runtime.getRecipeManager().getRecipeType(dev.scultech.SculTech.id(type)).orElseThrow()));
        }

        static void uses() {
            var runtime = mezz.jei.common.Internal.getJeiRuntime();
            runtime.getGuiRuntime().getRecipesGui().show(runtime.getJeiHelpers().getFocusFactory().createFocus(mezz.jei.api.recipe.RecipeIngredientRole.INPUT,
                    mezz.jei.api.constants.VanillaTypes.ITEM_STACK, new ItemStack(dev.scultech.logistics.Ichor.BUCKET.get())));
        }
    }

    private NewPages() {}
}
