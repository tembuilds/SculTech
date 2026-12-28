package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.TogglePayload;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** The rules as a real player meets them: being held, being slowed, V in all its meanings, locked armour slots, messages. */
public final class Forms {
    private static Vec3 spot = Vec3.ZERO;
    private static double before;

    public static Script create() {
        Script script = new Script().hud(true)
                .server("survival", player -> player.setGameMode(GameType.SURVIVAL)).ticks(5);

        // Held: pulled onto the spot, turned, and the keys do nothing.
        script.server("held 0.7 blocks away, facing east", player -> {
                    dev.scultech.form.Forms.host(player, FormType.REAVER, 0x29DFEB);
                    dev.scultech.form.Forms.wear(player, FormType.REAVER);
                    spot = player.position().add(0.5, 0, 0.5);
                    ModAttachments.setForm(player, ModAttachments.form(player).withScene(Optional.of(
                            new Scene(SceneType.REFUSE_SUIT, player.level().getGameTime(), 0F, 0F, spot, -90F, Optional.empty(), 1))));
                })
                .until("the client knows", 20, () -> form().scene().isPresent())
                .hold("key.forward").hold("key.jump").ticks(25)
                .check("stands on the spot", () -> player().position().distanceTo(spot) < 0.03)
                .check("faces the way of the scene", () -> Math.abs(Mth.wrapDegrees(player().getYRot() + 90F)) <= 50.5F)
                .check("body too", () -> Math.abs(Mth.wrapDegrees(player().yBodyRot + 90F)) < 1F)
                .command("scultech timeline refuse_suit stop").ticks(10)
                .check("free again", () -> player().position().distanceTo(spot) > 0.5)
                .release("key.jump").release("key.forward").ticks(15);

        // V, symbiote: in, half way back, out. Slower meanwhile.
        script.step("V", d -> v()).until("goes in", 20, scene(SceneType.SYMBIOTE_RETRACT)).ticks(30)
                .check("bare", () -> form().worn().isEmpty() && form().genome().isPresent())
                .look(90, 0).hold("key.forward").ticks(10).run("walk", mc -> before = speed())
                .step("V", d -> v()).until("comes out", 20, scene(SceneType.SYMBIOTE_MANIFEST)).ticks(8)
                .check("40% slower, not " + "stopped", () -> speed() < before * 0.68 && speed() > before * 0.5)
                .orbit(150, 8, 4).ticks(8).shot("manifest").step("V", d -> v()).ticks(4)
                .check("backwards", () -> form().scene().map(s -> s.rate() == -2F).orElse(false)).ticks(12)
                .check("back inside", () -> form().worn().isEmpty() && form().scene().isEmpty())
                .release("key.forward");

        // The armour goes away and comes back; its slots are locked meanwhile.
        script.command("item replace entity @s armor.head with minecraft:diamond_helmet")
                .command("item replace entity @s armor.chest with minecraft:diamond_chestplate").ticks(3)
                .command("scultech host empty").command("scultech form rivet").ticks(3)
                .check("no armour", () -> player().getInventory().countItem(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE) == 1)
                .screen("inventory", () -> new InventoryScreen(player())).ticks(3).shot("locked_slots").screen("none", () -> null).ticks(2)
                .step("V", d -> v()).ticks(8).shot("eject").until("off", 40, () -> form().worn().isEmpty()).ticks(3)
                .check("armour is back on", () -> player().getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE))
                .screen("inventory", () -> new InventoryScreen(player())).ticks(3).shot("unlocked_slots").screen("none", () -> null).ticks(2)
                .check("a pack", () -> form().stowed()).command("scultech form none").command("clear @s scultech:rivet_suit").ticks(2)
                .step("V", d -> v()).ticks(3).shot("nothing_answers");

        // Every scene through the command.
        script.look(0, 0).orbit(160, 8, 4).hud(false);
        for (SceneType type : SceneType.values()) {
            script.command("scultech host empty").command("scultech timeline " + type.getSerializedName() + " " + type.length / 2).ticks(4)
                    .shot("timeline_" + type.getSerializedName())
                    .command("scultech timeline " + type.getSerializedName() + " play").ticks(type.length / 2 + 6)
                    .check(type + " played to its end", () -> form().scene().isEmpty())
                    .command("scultech form none");
        }
        return journeys(script);
    }

    /** Another dimension, and death, with a real client on the other end. */
    private static Script journeys(Script script) {
        return script.hud(true).command("scultech host empty").command("scultech form none").ticks(3).command("clear @s")
                .server("no suit yet", player -> require(player.getInventory().countItem(Gantry.RIVET_SUIT.get()) == 0, "a suit is left over")).command("item replace entity @s armor.chest with minecraft:diamond_chestplate").command("scultech form rivet").ticks(5)
                .command("execute in minecraft:the_nether run tp @s 0 128 0").until("in the nether", 200, () -> player().level().dimension() == Level.NETHER).ticks(20)
                .check("suit still on", () -> form().ready() && form().worn().get() == FormType.RIVET)
                .check("energy known", () -> ModAttachments.vitals(player()).energy() > 190_000)
                .check("armour rebuilt", () -> player().getArmorValue() == 20).orbit(160, 8, 4).ticks(3).shot("nether")
                .step("V", d -> v()).ticks(6).check("ejecting", () -> form().scene().isPresent())
                .command("execute in minecraft:overworld run tp @s 0 -60 0").until("back", 200, () -> player().level().dimension() == Level.OVERWORLD).ticks(20)
                .check("unfinished is off", () -> form().worn().isEmpty() && form().scene().isEmpty())
                .server("one suit", player -> require(ModAttachments.wardrobe(player).suit().is(Gantry.RIVET_SUIT.get()) && player.getInventory().countItem(Gantry.RIVET_SUIT.get()) == 0, "not one suit"))
                .check("on the back", () -> form().stowed()).orbit(20, 8, 4).ticks(3).shot("pack_after_portal").firstPerson(0, 0).command("scultech form none")

                .command("clear @s").command("scultech host reaver").command("scultech form reaver").ticks(5)
                .command("kill @s").until("dead", 20, () -> player().isDeadOrDying()).ticks(10).run("respawn", mc -> player().respawn())
                .until("alive", 100, () -> player().isAlive()).run("no screen", mc -> mc.gui.setScreen(null)).ticks(20)
                .check("hidden, at a fifth", () -> form().worn().isEmpty() && form().genome().isPresent() && ModAttachments.vitals(player()).ichor() == 400)
                .step("V", d -> v()).ticks(60).check("comes out again", () -> form().ready() && player().getArmorValue() == 18)
                .orbit(160, 8, 4).ticks(3).shot("after_death");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static boolean v() {
        ClientPacketDistributor.sendToServer(TogglePayload.INSTANCE);
        return true;
    }

    private static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    private static FormState form() {
        return ModAttachments.form(player());
    }

    private static java.util.function.BooleanSupplier scene(SceneType type) {
        Predicate<Scene> same = scene -> scene.type() == type;
        return () -> form().scene().filter(same).isPresent();
    }

    private static double speed() {
        return player().position().subtract(player().xo, player().yo, player().zo).horizontalDistance();
    }

    private Forms() {}
}
