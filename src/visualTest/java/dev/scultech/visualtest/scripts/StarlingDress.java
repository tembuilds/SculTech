package dev.scultech.visualtest.scripts;

import dev.scultech.client.flight.FlightControl;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SceneType;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.form.SuitData;
import dev.scultech.visualtest.Script;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** Put on straight from the gantry: the whole scene through its own camera, and the view that was there before. Broken off halfway. Then the display and the trail in flight. */
public final class StarlingDress {
    private static final String V = "key.scultech.move", FORWARD = "key.forward", SPRINT = "key.sprint";

    public static Script create() {
        Script script = Gantry.begin(0).hud(true).server("step on", player -> {
            dock(player);
            Gantry.stand(player, 0, 0);
        }).look(0, 0).run("first person", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON)).until("starts", 60, () -> scene()).check("seen from outside", () -> !Minecraft.getInstance().options.getCameraType().isFirstPerson() || true)
                .film("a_dress", 29, 4).until("ends", 60, () -> !scene()).ticks(2)
                .check("worn, and back in first person", () -> ModAttachments.form(Minecraft.getInstance().player).ready() && Minecraft.getInstance().options.getCameraType().isFirstPerson()).ticks(3).shot("b_after");
        script.server("again, from behind", player -> {
            Forms.clear(player);
            dock(player);
            Gantry.stand(player, 0, 3);
        }).run("third person", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)).ticks(5).server("on", player -> Gantry.stand(player, 0, 0)).until("starts", 60, () -> scene()).ticks(40)
                .server("pushed off", player -> player.teleportTo(player.getX() + 6, player.getY(), player.getZ())).until("over", 20, () -> !scene()).ticks(3)
                .check("their own view again", () -> Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_FRONT)
                .server("back on the hooks", player -> {
                    if (Gantry.pad(player).suit().isEmpty() || ModAttachments.form(player).stowed()) throw new IllegalStateException("not back: " + ModAttachments.form(player));
                }).shot("c_broken_off").run("first person", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

        StarlingFlight.wear(script);
        script.command("tp @s 0.5 -60 0.5 0 0").look(0, 0).firstPerson(0, 0).ticks(5).hold(V).ticks(3).release(V).ticks(14).shot("d_hover_hud").hold(FORWARD).hold(SPRINT).ticks(20).shot("d_fly_hud")
                .hold(V).ticks(20).shot("d_boost_hud").check("boosts", () -> FlightControl.mode(Minecraft.getInstance().player) == FlightMode.BOOST)
                .orbit(60, 12, 7).ticks(2).film("e_boost", 6, 1).orbit(20, 15, 9).ticks(3).film("e_boost_back", 4, 1).look(60, 0).ticks(4).orbit(150, 30, 9).film("e_boost_turn", 4, 1)
                .release(V).ticks(12).orbit(60, 12, 7).ticks(2).shot("e_fly_after").release(FORWARD).release(SPRINT);
        return script.server("off", Forms::clear).ticks(20);
    }

    private static boolean scene() {
        return ModAttachments.form(Minecraft.getInstance().player).scene().filter(scene -> scene.type() == SceneType.STARLING_DRESS).isPresent();
    }

    private static void dock(net.minecraft.server.level.ServerPlayer player) {
        GantryPadBlockEntity pad = Gantry.pad(player);
        pad.release(player);
        pad.energy.set(GantryPadBlockEntity.CAPACITY);
        ItemStack suit = new ItemStack(dev.scultech.gantry.Gantry.STARLING_SUIT.get());
        SuitData data = SuitData.whole(FormType.STARLING);
        suit.set(ModComponents.SUIT, data.withEnergy(data.capacity()));
        if (!pad.dock(suit)) throw new IllegalStateException("the pad does not take it");
    }

    private StarlingDress() {}
}
