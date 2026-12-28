package dev.scultech.visualtest.scripts;

import com.mojang.blaze3d.platform.InputConstants;
import dev.scultech.creative.CreativeSources;
import dev.scultech.registry.ModTab;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Our creative tab in both states, its button by mouse and by keyboard, the search tab, and both sources in the world and in the hand. */
public final class Creative {
    private static CreativeModeInventoryScreen screen() {
        return (CreativeModeInventoryScreen) Minecraft.getInstance().gui.screen();
    }

    private static AbstractWidget button() {
        return (AbstractWidget) screen().children().stream().filter(child -> child.getClass().getSimpleName().equals("TabSwitch")).findFirst().orElseThrow();
    }

    /** Opens the page of this name, if it is among the tabs that are shown. */
    private static void open(String name) {
        for (var child : java.util.List.copyOf(screen().children())) {
            if (!(child instanceof TabNavigationBar bar)) continue;
            for (int i = 0; i < bar.children().size(); i++) {
                if (((AbstractWidget) bar.children().get(i)).getMessage().getString().equals(name)) {
                    bar.selectTab(i, false);
                    return;
                }
            }
        }
        throw new IllegalStateException("no tab " + name);
    }

    private static boolean shows(ItemStack stack) {
        return screen().getMenu().items.stream().anyMatch(item -> ItemStack.isSameItemSameComponents(item, stack));
    }

    private static Script look(Script s, String shot) {
        return s.ticks(4).shot(shot);
    }

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode creative").command("tp @s 103 -57 98").ticks(20).command("fill 96 -61 98 110 -61 110 smooth_stone")
                .command("fill 96 -60 107 110 -56 107 deepslate_tiles")
                .command("setblock 102 -60 104 scultech:creative_energy_source").command("setblock 104 -60 104 scultech:creative_ichor_source")
                .command("setblock 101 -60 104 scultech:die_press[facing=north]").command("fill 102 -60 105 99 -60 105 scultech:flux_conduit")
                .command("setblock 105 -60 104 scultech:incubation_cradle[facing=north,half=lower]")
                .command("setblock 105 -59 104 scultech:incubation_cradle[facing=north,half=upper]")
                .command("tp @s 103.5 -60 100.5").firstPerson(0, 18).ticks(40);
        look(s, "world");
        s.film("anim", 4, 4);
        s.command("tp @s 104.2 -60 102.3").firstPerson(20, 35);
        look(s, "world_close");
        s.hud(true).command("tp @s 103.5 -60 100.5").firstPerson(180, 5)
                .server("energy in hand", player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CreativeSources.ENERGY_ITEM.get()))).ticks(20);
        look(s, "hand_energy");
        s.server("ichor in hand", player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CreativeSources.ICHOR_ITEM.get()))).ticks(20);
        look(s, "hand_ichor");

        s.screen("creative", () -> {
            Minecraft mc = Minecraft.getInstance();
            return new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), false);
        }).ticks(5).check("no button on other tabs", () -> !button().isVisible() && !button().isActive());
        look(s, "tab_other");
        s.run("next page", mc -> {
            for (var child : java.util.List.copyOf(screen().children())) {
                if (child instanceof net.minecraft.client.gui.components.Button next && next.getMessage().getString().equals(">")) next.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0, false));
            }
        }).ticks(3).run("our tab", mc -> open("SculTech")).ticks(3)
                .check("button is there", () -> button().isActive())
                .check("tech only", () -> shows(new ItemStack(CreativeSources.ENERGY_ITEM.get())) && !shows(new ItemStack(CreativeSources.ICHOR_ITEM.get())));
        look(s, "tab_tech");
        s.run("press by keyboard", mc -> {
            screen().setFocused(button());
            screen().keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0, false));
        }).ticks(3).check("sculk only", () -> !shows(new ItemStack(CreativeSources.ENERGY_ITEM.get())) && shows(new ItemStack(CreativeSources.ICHOR_ITEM.get())))
                .check("keeps the focus", () -> screen().getFocused() == button());
        look(s, "tab_sculk");
        s.screen("close", () -> null).ticks(3).screen("again", () -> {
            Minecraft mc = Minecraft.getInstance();
            return new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), false);
        }).ticks(3).check("remembered", () -> shows(new ItemStack(CreativeSources.ICHOR_ITEM.get())) && button().isActive());
        look(s, "tab_again");
        s.run("search", mc -> open("Search Items")).ticks(3).run("type", mc -> java.util.List.copyOf(screen().children()).forEach(child -> {
            if (child instanceof EditBox box) box.setValue("creative");
        })).ticks(3).check("search finds both halves", () -> ModTab.MAIN.get().getSearchTabDisplayItems().size() > ModTab.MAIN.get().getDisplayItems().size()
                && shows(new ItemStack(CreativeSources.ENERGY_ITEM.get())) && shows(new ItemStack(CreativeSources.ICHOR_ITEM.get())));
        look(s, "tab_search");
        return s;
    }
}
