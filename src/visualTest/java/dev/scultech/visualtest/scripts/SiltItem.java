package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.form.SuitPaint.Channel;
import dev.scultech.gantry.Gantry;
import dev.scultech.visualtest.Script;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** The SILT item in the painted colours: in the hand, in the inventory and on the ground. As built, one colour each, all three. */
public final class SiltItem {
    private static ItemStack suit(FormType kind, int primary, int secondary, int glow) {
        ItemStack stack = Gantry.sample(kind);
        Gantry.paint(stack, Channel.PRIMARY, primary);
        Gantry.paint(stack, Channel.SECONDARY, secondary);
        Gantry.paint(stack, Channel.GLOW, glow);
        return stack;
    }

    public static Script create() {
        return show(FormType.SILT);
    }

    static Script show(FormType kind) {
        return new Script().hud(true).run("no toasts", mc -> mc.gui.toastManager().clear()).command("gamemode survival").firstPerson(0, 20).server("items", player -> {
            player.getInventory().clearContent();
            ItemStack[] all = {suit(kind, 0, 0, 0), suit(kind, 0xB02020, 0, 0), suit(kind, 0, 0xE0B030, 0), suit(kind, 0, 0, 0x30FF60), suit(kind, 0xB02020, 0xE0B030, 0x40E0FF), suit(kind, 0x202028, 0x3060D0, 0xFF50C0)};
            for (int i = 0; i < all.length; i++) {
                player.getInventory().setItem(i, all[i]);
                ItemEntity item = new ItemEntity(player.level(), player.getX() - 2.5 + i, player.getY() + 0.2, player.getZ() + 2.6, all[i].copy(), 0, 0, 0);
                item.setNeverPickUp();
                player.level().addFreshEntity(item);
            }
        }).run("the painted one", mc -> mc.player.getInventory().setSelectedSlot(4)).ticks(25).run("no toasts", mc -> mc.gui.toastManager().clear()).shot("hand_ground").run("inventory", mc -> {
            mc.options.guiScale().set(4);
            mc.gui.setScreen(new InventoryScreen(mc.player));
        }).ticks(5).shot("inventory").run("close", mc -> mc.gui.setScreen(null)).orbit(150, 5, 2.2F).ticks(5).shot("outside");
    }

    private SiltItem() {}
}
