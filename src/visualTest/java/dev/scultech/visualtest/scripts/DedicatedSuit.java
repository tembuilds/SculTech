package dev.scultech.visualtest.scripts;

import dev.scultech.form.FlightMode;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** The suit on a real dedicated server, with armour on: out and in with the key, flown, through a portal, and dying in it: bash server.sh dedicatedSuit 0 */
public final class DedicatedSuit {
    private static final String G = "key.scultech.form", V = "key.scultech.move";
    private static Script script;
    private static FormType suit;

    public static Script create() {
        return play(FormType.SILT, 4_000_000, 30_000);
    }

    /** @param energy of a full one, @param price of coming out */
    static Script play(FormType type, int energy, int price) {
        suit = type;
        script = new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).check("not singleplayer", () -> Minecraft.getInstance().getSingleplayerServer() == null);
        say("gamemode survival");
        say("tp @s 0.5 -60 0.5 180 0");
        say("scultech host " + type.getSerializedName());
        for (String piece : new String[] {"head with diamond_helmet", "chest with diamond_chestplate[enchantments={\"minecraft:binding_curse\":1}]", "legs with diamond_leggings", "feet with diamond_boots"}) say("item replace entity @s armor." + piece);
        script.ticks(10).check("armour on", DedicatedSuit::armoured).check("knows its charge", () -> ModAttachments.charge(Minecraft.getInstance().player) > energy * 3 / 4).shot("suit_server_before");
        key();
        script.ticks(30).shot("suit_server_out");
        out();
        script.check("armour away", DedicatedSuit::bare).check("paid for it", () -> ModAttachments.vitals(Minecraft.getInstance().player).energy() <= energy - price);
        key();
        in();
        script.check("armour back", DedicatedSuit::armoured);
        key();
        out();
        // The move key of the SculTech suit is its tendril.
        if (type == FormType.SCULTECH) script.hold("key.jump").ticks(1).release("key.jump").ticks(1).hold("key.jump").ticks(1).release("key.jump");
        else script.hold(V).ticks(2).release(V);
        script.until("hovers", 60, () -> form().flight() == FlightMode.HOVER).ticks(10).shot("suit_server_hover");
        say("execute in minecraft:the_nether run tp @s 0 100 0");
        script.until("in the Nether", 200, () -> Minecraft.getInstance().level.dimension() == Level.NETHER).ticks(20).check("still out", () -> form().wears(suit)).check("armour still away", DedicatedSuit::bare);
        say("execute in minecraft:overworld run tp @s 0.5 -60 0.5 180 0");
        script.until("back", 200, () -> Minecraft.getInstance().level.dimension() == Level.OVERWORLD).ticks(20);
        say("gamerule keep_inventory true");
        say("kill @s");
        script.until("dead", 60, () -> Minecraft.getInstance().player.isDeadOrDying()).run("respawn", mc -> {
            mc.player.respawn();
            mc.gui.setScreen(null);
        }).until("alive", 100, () -> Minecraft.getInstance().player.isAlive()).ticks(20).check("still in them", () -> form().asleep()).check("armour kept", DedicatedSuit::armoured).shot("suit_server_died");
        return script.run("/stop", mc -> mc.player.connection.sendCommand("stop")); // the last step: there is no player afterwards
    }

    private static void key() {
        script.hold(G).ticks(14).release(G);
    }

    private static void out() {
        script.until("out", 80, () -> form().ready() && form().wears(suit)).ticks(5);
    }

    private static void in() {
        script.until("in", 80, () -> form().asleep() && form().scene().isEmpty()).ticks(5);
    }

    private static FormState form() {
        return ModAttachments.form(Minecraft.getInstance().player);
    }

    private static boolean armoured() {
        var player = Minecraft.getInstance().player;
        return player.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && player.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE)
                && player.getItemBySlot(EquipmentSlot.LEGS).is(Items.DIAMOND_LEGGINGS) && player.getItemBySlot(EquipmentSlot.FEET).is(Items.DIAMOND_BOOTS);
    }

    private static boolean bare() {
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) if (!Minecraft.getInstance().player.getItemBySlot(slot).isEmpty()) return false;
        return true;
    }

    private static void say(String command) {
        script.run("/" + command, mc -> mc.player.connection.sendCommand(command)).ticks(3);
    }

    private DedicatedSuit() {}
}
