package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.GantryMenu;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.gantry.SuitSection.Supply;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** A Starling on the gantry: half built, every kind of section being welded, finished and painted, the hologram, all tabs of the screen, and the parts leaving the hooks. */
public final class StarlingPad {
    public static Script create() {
        Script script = Gantry.begin(0).server("away", player -> Gantry.stand(player, 0, 3.6)).firstPerson(180, 6);
        for (int sections : new int[] {0, 2, 4, 6}) {
            script.server("dock " + sections, player -> dock(player, starling(sections))).ticks(12).shot("a_built_" + sections);
        }
        script.server("near", player -> Gantry.stand(player, 0, 2.4)).firstPerson(180, 28).ticks(12).shot("b_hologram_half").hud(true);
        open(script).shot("c_screen_missing").run("close", mc -> mc.player.closeContainer()).hud(false)
                .server("supplies", StarlingPad::supply).server("away", player -> Gantry.stand(player, 0, 3.6)).firstPerson(180, 6);
        for (int sections : new int[] {0, 2, 3, 4, 5, 7}) {
            script.server("dock " + sections, player -> dock(player, starling(sections)));
            for (int progress : new int[] {55, 190, 340}) {
                script.ticks(3).server("weld to " + progress, player -> skip(player, progress)).ticks(14).shot(String.format("d_weld_%d_%03d", sections + 1, progress));
            }
        }
        open(script.hud(true)).shot("e_screen_welding").run("close", mc -> mc.player.closeContainer()).hud(false)
                .server("finished", player -> dock(player, starling(8))).ticks(20).shot("f_finished")
                .server("painted", player -> dock(player, painted())).ticks(12).shot("f_painted")
                .server("near", player -> Gantry.stand(player, 0, 2.4)).firstPerson(180, 28).ticks(12).shot("f_hologram").hud(true);
        open(script).shot("g_screen_finished").run("link", mc -> click(40, 204)).ticks(6).shot("g_screen_linked").run("unlink", mc -> click(40, 204)).film("g_unlink", 5, 1).run("link again", mc -> click(40, 204)).ticks(6).run("paint", mc -> click(259, 27)).ticks(3).shot("g_screen_paint")
                .run("modules", mc -> click(287, 27)).ticks(3).shot("g_screen_modules")
                .server("bare", player -> dock(player, starling(8))).ticks(6).run("paint", mc -> click(259, 27)).ticks(3).shot("g_screen_bare")
                .run("close", mc -> mc.player.closeContainer()).ticks(2)
                .server("rivet", player -> dock(player, Gantry.item(2)));
        open(script).shot("h_screen_rivet").run("close", mc -> mc.player.closeContainer()).hud(false)
                .server("ready", player -> {
                    dock(player, starling(8));
                    Gantry.stand(player, 0, 0);
                }).look(0, 0).orbit(150, 12, 4.5F).until("called", 60, () -> ModAttachments.form(Minecraft.getInstance().player).scene().filter(scene -> scene.type() == SceneType.STARLING_DRESS).isPresent())
                .ticks(3).shot("i_call_early").ticks(25).shot("i_call_later").ticks(70).shot("i_worn").hud(true).firstPerson(0, 0).run("link", mc -> net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_K))).ticks(5).shot("j_link_screen").run("close", mc -> mc.gui.setScreen(null)).ticks(3);
        return script;
    }

    private static Script open(Script script) {
        return script.server("open", player -> player.openMenu(Gantry.pad(player))).until("screen", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>).ticks(5);
    }

    private static void dock(ServerPlayer player, ItemStack suit) {
        GantryPadBlockEntity pad = Gantry.pad(player);
        pad.release(player);
        pad.energy.set(GantryPadBlockEntity.CAPACITY);
        if (!pad.dock(suit)) throw new IllegalStateException("the pad does not take it");
    }

    private static void supply(ServerPlayer player) {
        for (Supply supply : Supply.of(FormType.STARLING)) {
            try (Transaction transaction = Transaction.openRoot()) {
                Gantry.pad(player).supply.insert(ItemResource.of(supply.example()), 30, transaction);
                transaction.commit();
            }
        }
    }

    /** Nobody wants to wait 20 seconds for each section. */
    private static void skip(ServerPlayer player, int progress) {
        var server = player.level().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "data merge block " + Gantry.at().getX() + " " + Gantry.at().getY() + " " + Gantry.at().getZ() + " {progress:" + progress + "}");
    }

    private static ItemStack starling(int sections) {
        ItemStack suit = new ItemStack(dev.scultech.gantry.Gantry.STARLING_SUIT.get());
        SuitData data = SuitData.core(FormType.STARLING).withSections(sections);
        suit.set(ModComponents.SUIT, data.withEnergy(sections == 8 ? data.capacity() : 0));
        return suit;
    }

    private static ItemStack painted() {
        ItemStack suit = starling(8);
        suit.set(DataComponents.DYED_COLOR, new DyedItemColor(0x2E7D6B));
        suit.set(ModComponents.SUIT_COLOURS, new SuitPaint.Accents(0xFFC9A24A, 0xFF7CFFB0));
        suit.set(ModComponents.SUIT, dev.scultech.gantry.Gantry.data(suit).withModules(List.of(SuitModule.FOCUS_LENS, SuitModule.SERVO_BOOSTERS, SuitModule.RESERVE_CELL, SuitModule.SEALED_HELMET)));
        return suit;
    }

    /** At a point of the pad's screen. */
    private static void click(int x, int y) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) Minecraft.getInstance().gui.screen();
        MouseButtonEvent event = new MouseButtonEvent((screen.width - GantryMenu.WIDTH) / 2 + x, (screen.height - GantryMenu.HEIGHT) / 2 + y, new MouseButtonInfo(1, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }

    private StarlingPad() {}
}
