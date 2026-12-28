package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.SculTechScript.freeze;

import dev.scultech.ModConfig;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SceneType;
import dev.scultech.gantry.GantryMenu;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The colour picker, used with the mouse, and what comes of it: docked, worn, in first person, folding up, on the back, unfolding. */
public final class Paint {
    public static Script create() {
        Script script = Gantry.begin().hud(true).server("beside", player -> Gantry.away(player, 3))
                .run("no camera cuts", mc -> ModConfig.CLIENT.cameraCuts.set(false))
                .server("open", player -> player.openMenu(Gantry.pad(player)))
                .until("screen", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>).ticks(4).shot("screen")
                .run("brush", mc -> click(259, 27)).ticks(3).shot("picker")
                .run("hue", mc -> click(294, 100)).ticks(2).run("tone", mc -> click(275, 78)).ticks(3)
                .run("second", mc -> click(259, 48)).ticks(2).run("hue", mc -> click(294, 74)).run("tone", mc -> click(280, 76)).ticks(3).shot("second")
                .run("lights", mc -> click(287, 48)).ticks(2).run("hue", mc -> click(294, 86)).run("tone", mc -> click(280, 71)).ticks(5).shot("picked")
                .server("painted", player -> {
                    var colours = dev.scultech.gantry.Gantry.colours(Gantry.pad(player).suit());
                    require(colours.primary() != 0 && colours.secondary() != 0 && colours.glow() != 0, "the pad has not heard of it: " + colours);
                })
                .run("back", mc -> click(231, 27)).ticks(3).shot("screen_after")
                .run("close", mc -> mc.gui.setScreen(null)).hud(false).look(180, 5).ticks(4).shot("docked")
                .server("wear", player -> {
                    ItemStack suit = painted = Gantry.pad(player).suit();
                    Gantry.pad(player).release(player);
                    player.getInventory().add(suit.copy()); // to see the icon
                    Forms.wear(player, FormType.RIVET);
                    ModAttachments.setForm(player, ModAttachments.form(player).withSuit(suit, false));
                    Gantry.stand(player, 0, 6);
                }).look(0, 0).ticks(4).orbit(150, 8, 3).ticks(3).shot("worn_front").orbit(20, 8, 3).ticks(2).shot("worn_back")
                .server("empty hand", player -> player.getInventory().clearContent()).hud(true).firstPerson(0, 10).ticks(12).shot("fp");
        script.hud(false).orbit(35, 10, 3.2F);
        for (int frame : new int[] {6, 10, 13, 16, 18, 20, 22}) freezeAt(script, SceneType.RIVET_EJECT, "fold", frame);
        script.server("stowed", player -> stowed(player)).ticks(3).shot("pack_back").orbit(80, 8, 2.6F).ticks(2).shot("pack_side").orbit(165, 8, 2.6F).ticks(2).shot("pack_front")
                .server("armour", player -> player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE))).orbit(35, 8, 2.6F).ticks(3).shot("pack_armour")
                .hud(true).firstPerson(0, 10).ticks(4).shot("fp_pack").hud(false).orbit(35, 10, 3.2F)
                .server("no armour", player -> player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY));
        for (int frame : new int[] {3, 6, 9, 12, 15, 17, 21}) freezeAt(script, SceneType.RIVET_UNFOLD, "unfold", frame);
        return script;
    }

    private static ItemStack painted = ItemStack.EMPTY;

    private static void stowed(net.minecraft.server.level.ServerPlayer player) {
        FormState form = ModAttachments.form(player);
        ModAttachments.setForm(player, form.withWorn(java.util.Optional.empty()).withScene(java.util.Optional.empty()).withSuit(painted, true));
    }

    private static void freezeAt(Script script, SceneType type, String name, int frame) {
        script.server(name + " " + frame, player -> {
            ModAttachments.setForm(player, ModAttachments.form(player).withSuit(painted, false));
            freeze(player, FormType.RIVET, type, frame);
        }).ticks(3).shot(String.format("%s_%02d", name, frame));
    }

    /** At a point of the pad's screen. */
    private static void click(int x, int y) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) Minecraft.getInstance().gui.screen();
        MouseButtonEvent event = new MouseButtonEvent((screen.width - GantryMenu.WIDTH) / 2 + x, (screen.height - GantryMenu.HEIGHT) / 2 + y, new MouseButtonInfo(1, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
