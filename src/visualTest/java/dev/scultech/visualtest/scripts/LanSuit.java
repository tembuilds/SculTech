package dev.scultech.visualtest.scripts;

import dev.scultech.client.ability.CutterBeam;
import dev.scultech.client.flight.FlightControl;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;

/** The host has armour on and a SILT in them: out, laser, a hit, up and away, back in. The guest watches from the side: bash lan.sh lanSuit lanSuitGuest */
public final class LanSuit {
    private static final String G = "key.scultech.form", V = "key.scultech.move", R = "key.scultech.strike";

    public static Script create() {
        return host(FormType.SILT);
    }

    /** With any suit that lives in its wearer. */
    static Script host(FormType suit) {
        Script script = new Script().hud(true).command("tp @s 0.5 -60 0.5 180 0").run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, 25599)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 2).ticks(60).command("scultech host " + suit.getSerializedName()).command("gamemode survival").command("fill -4 -60 -12 4 -56 -12 minecraft:deepslate_bricks");
        for (String piece : new String[] {"head with diamond_helmet", "chest with diamond_chestplate", "legs with diamond_leggings", "feet with diamond_boots"}) script.command("item replace entity @s armor." + piece);
        script.server("the guest in front", player -> player.level().getServer().getPlayerList().getPlayers().stream().filter(other -> other != player).findFirst().orElseThrow()
                .teleportTo(player.level(), 3.4, -60, -2.6, java.util.Set.of(), 43F, 8F, true)).look(180, 0).firstPerson(180, 0).ticks(60);
        script.hold(G).ticks(14).release(G).until("out", 60, () -> me().ready() && me().wears(suit)).ticks(30).hold(R).ticks(50).release(R).ticks(10)
                .server("a hit", player -> player.hurtServer(player.level(), player.damageSources().generic(), 60F)).ticks(40);
        if (suit == FormType.SCULTECH) { // both arms, and up by jumping twice
            script.server("charge", player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withCharge(100F))).command("summon husk 0.5 -60 -6.5 {NoAI:1b}").ticks(5).hold(R).hold(V).ticks(4).release(R).release(V).ticks(60).hold("key.jump").ticks(1).release("key.jump").ticks(2).hold("key.jump").ticks(1).release("key.jump");
        } else script.hold(V).ticks(2).release(V);
        script.ticks(50).hold("key.sneak").until("down", 100, () -> FlightControl.mode(Minecraft.getInstance().player) == FlightMode.NONE).release("key.sneak").ticks(20)
                .hold(G).ticks(14).release(G).until("in", 60, () -> me().asleep() && me().scene().isEmpty()).ticks(20);
        return script.until("the guest leaves", 1_200, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 1);
    }

    static Script watch(FormType suit) {
        SceneType out = suit == FormType.SILT ? SceneType.SILT_DEPLOY : SceneType.SCULTECH_DEPLOY, in = suit == FormType.SILT ? SceneType.SILT_RETRACT : SceneType.SCULTECH_RETRACT;
        Script script = new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).look(43, 8)
                .until("sees armour", 900, () -> two() && host().getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE)).until("near", 200, () -> host().distanceTo(Minecraft.getInstance().player) < 6).ticks(5).shot("suit_before")
                .until("sees it come", 400, () -> in(out)).film("suit_out", 9, 5).until("sees it out", 60, () -> form().ready() && form().wears(suit)).ticks(4)
                .check("no armour over it", () -> host().getItemBySlot(EquipmentSlot.CHEST).isEmpty() && host().getItemBySlot(EquipmentSlot.HEAD).isEmpty()).shot("suit_worn")
                .until("sees the laser", 100, () -> CutterBeam.on(host())).ticks(10).shot("suit_laser");
        if (suit == FormType.SILT) script.until("sees fewer of them", 200, () -> form().swarm() < FormState.WHOLE).ticks(2).shot("suit_hit").ticks(24).shot("suit_thin");
        if (suit == FormType.SCULTECH) script.until("sees the Crossfire", 300, () -> Minecraft.getInstance().level.getEntities(host(), host().getBoundingBox().inflate(16)).stream().anyMatch(e -> e instanceof net.minecraft.world.entity.monster.zombie.Husk husk && husk.hurtTime > 0)).ticks(3).shot("suit_crossfire");
        return script.until("sees them fly", 200, () -> form().flight() == FlightMode.HOVER).ticks(20).look(43, -12).ticks(2).shot("suit_hover").look(43, 8)
                .until("sees it go", 400, () -> in(in)).film("suit_in", 6, 4).until("sees it gone", 60, () -> form().asleep() && form().scene().isEmpty()).ticks(4)
                .check("the armour is back", () -> host().getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE) && host().getItemBySlot(EquipmentSlot.FEET).is(Items.DIAMOND_BOOTS)).shot("suit_after");
    }

    private static boolean two() {
        return Minecraft.getInstance().level.players().size() == 2;
    }

    private static boolean in(SceneType type) {
        return two() && form().scene().filter(scene -> scene.type() == type).isPresent();
    }

    private static FormState form() {
        return ModAttachments.form(host());
    }

    private static FormState me() {
        return ModAttachments.form(Minecraft.getInstance().player);
    }

    private static AbstractClientPlayer host() {
        var mc = Minecraft.getInstance();
        return mc.level.players().stream().filter(player -> player != mc.player).findFirst().orElseThrow();
    }

    private LanSuit() {}
}
