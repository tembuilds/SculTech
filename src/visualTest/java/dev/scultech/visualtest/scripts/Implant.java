package dev.scultech.visualtest.scripts;

import dev.scultech.ModConfig;
import dev.scultech.form.Implanting;
import dev.scultech.registry.ModAttachments;
import dev.scultech.silt.FabricatorMenu;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.Pose;

/** Lying down with the button as a player does, stopped once by sneaking, then all of the procedure with its own camera. The way out is {@link Extract}. */
public final class Implant {
    public static Script create() {
        Script script = Fabricator.begin().hud(true).run("cuts", mc -> ModConfig.CLIENT.cameraCuts.set(true)).server("stock", player -> {
            Fabricator.stock(player);
            Fabricator.stand(player, 1.6, 1);
        }).firstPerson(90, 20).ticks(5);
        lie(script).ticks(30).check("lies", () -> Minecraft.getInstance().player.getPose() == Pose.SLEEPING).shot("hint").hold("key.sneak").ticks(6).release("key.sneak").ticks(6)
                .check("stopped", () -> ModAttachments.form(Minecraft.getInstance().player).scene().isEmpty()).check("stands", () -> Minecraft.getInstance().player.getPose() == Pose.STANDING).shot("stopped");
        lie(script).film("in", 41, 10).ticks(12).check("implanted", () -> Implanting.hosts(Minecraft.getInstance().player)).shot("after")
                .check("stands", () -> Minecraft.getInstance().player.getPose() == Pose.STANDING);
        return script;
    }

    static Script lie(Script script) {
        return script.server("open", player -> player.openMenu(Fabricator.table(player))).until("screen", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>).ticks(4)
                .run("lie down", mc -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, FabricatorMenu.LIE_DOWN))
                .until("lies", 20, () -> ModAttachments.form(Minecraft.getInstance().player).scene().isPresent());
    }

    private Implant() {}
}
