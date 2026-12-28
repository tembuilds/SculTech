package dev.scultech.visualtest.scripts;

import dev.scultech.client.ability.CutterBeam;
import dev.scultech.client.flight.FlightControl;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** The host flies and fires, the guest watches: bash lan.sh lanStarling lanStarlingGuest */
public final class LanStarling {
    private static final String V = "key.scultech.move", R = "key.scultech.strike";
    private static Vec3 from = Vec3.ZERO;

    public static Script create() {
        Script script = new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").command("fill -12 -60 20 12 -48 20 minecraft:deepslate_bricks").run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, 25599)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> players() == 2).ticks(60).server("the guest beside", player -> {
            ServerPlayer guest = player.level().getServer().getPlayerList().getPlayers().stream().filter(other -> other != player).findFirst().orElseThrow();
            guest.teleportTo(player.level(), 9.5, -60, 2.5, java.util.Set.of(), 60F, -20F, true);
        });
        StarlingFlight.wear(script);
        script.server("fins and deflector", player -> {
            ItemStack suit = new ItemStack(Gantry.STARLING_SUIT.get());
            suit.set(ModComponents.SUIT, SuitData.whole(FormType.STARLING).withModules(List.of(SuitModule.SHRIKE_FINS, SuitModule.DEFLECTOR)));
            ModAttachments.setForm(player, ModAttachments.form(player).withSuit(suit, false));
        }).command("summon minecraft:iron_golem 1.5 -60 6.5 {NoAI:1b,Silent:1b}").ticks(60).server("fight", player -> {
            golems(player).forEach(golem -> golem.hurtServer(player.level(), player.damageSources().playerAttack(player), 1F));
        }).ticks(60).command("kill @e[type=minecraft:iron_golem]").ticks(20).server("shoot", player -> {
            Arrow arrow = new Arrow(player.level(), player.getX(), player.getY() + 1.2, player.getZ() + 8, new ItemStack(Items.ARROW), null);
            arrow.shoot(0, 0.02, -1, 1.5F, 0F);
            player.level().addFreshEntity(arrow);
        }).ticks(40).server("not hit", player -> {
            if (player.getHealth() < player.getMaxHealth()) throw new IllegalStateException("hit: " + player.getHealth());
        }).command("kill @e[type=minecraft:arrow]");
        return script.look(0, 0).ticks(40).hold(V).ticks(2).release(V).ticks(60).hold(R).ticks(70).release(R).ticks(20)
                .look(180, 0).ticks(5).hold("key.forward").hold("key.sprint").ticks(40).hold(V).ticks(12).release(V).release("key.forward").release("key.sprint").ticks(40)
                .server("off", Forms::clear).until("the guest leaves", 1_200, () -> players() == 1);
    }

    private static int players() {
        return Minecraft.getInstance().getSingleplayerServer().getPlayerCount();
    }

    private static List<Arrow> arrows() {
        return Minecraft.getInstance().level.getEntitiesOfClass(Arrow.class, host().getBoundingBox().inflate(20));
    }

    private static AbstractClientPlayer host() {
        var mc = Minecraft.getInstance();
        return mc.level.players().stream().filter(player -> player != mc.player).findFirst().orElseThrow();
    }

    private static List<IronGolem> golems(Player player) {
        return player.level().getEntitiesOfClass(IronGolem.class, player.getBoundingBox().inflate(12));
    }

    static Script guest() {
        return new Script().hud(false).run("no pause", mc -> mc.options.pauseOnLostFocus = false).look(60, -20)
                .look(80, 5).until("sees the fins strike", 900, () -> Minecraft.getInstance().level.players().size() == 2 && golems(host()).stream().anyMatch(golem -> golem.getHealth() < 98F)).film("lan_fins", 6, 1)
                .until("sees the arrow", 400, () -> arrows().size() == 1).ticks(15).check("the arrow bounced off", () -> arrows().size() == 1 && arrows().getFirst().getZ() > host().getZ() + 0.5 && host().getArrowCount() == 0).look(60, -20)
                .until("sees them hover", 900, () -> FlightControl.mode(host()) == FlightMode.HOVER).ticks(25).shot("lan_hover")
                .until("sees the laser", 200, () -> CutterBeam.on(host())).ticks(12).film("lan_laser", 3, 3).look(20, -15).ticks(3).shot("lan_laser_end")
                .until("sees it end", 200, () -> !CutterBeam.on(host())).look(150, -20)
                .until("sees them fly", 200, () -> FlightControl.mode(host()) == FlightMode.FLY).ticks(6).shot("lan_fly").ticks(10).run("from", mc -> from = host().position()).ticks(10)
                .check("at full speed", () -> Math.abs(host().position().distanceTo(from) * 2 - 20) < 3).until("sees the boost", 200, () -> FlightControl.mode(host()) == FlightMode.BOOST).shot("lan_boost")
                .until("sees them stop", 400, () -> FlightControl.mode(host()) == FlightMode.HOVER).ticks(5).until("without the suit", 400, () -> !FlightControl.mode(host()).flying()).ticks(5);
    }

    private LanStarling() {}
}
