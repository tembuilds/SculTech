package dev.scultech.visualtest.scripts;

import dev.scultech.ModConfig;
import dev.scultech.ability.Grapple;
import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.AbilityClient.Key;
import dev.scultech.client.render.symbiote.Limbs;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.Strain;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import dev.scultech.visualtest.SculTechScript;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** A Grappler against another player: bash lan.sh lanGrappler lanGrapplerGuest. Strikes them, cannot grab them, may once the config says so, throws them, climbs a wall in their sight. */
public final class LanGrappler {
    private static Vec3 start = Vec3.ZERO;

    public static Script create() {
        Script script = new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").command("fill -4 -60 -6 4 -52 -5 stone_bricks").run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(MinecraftServer.MultiplayerScope.LAN, true, 25599)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 2).ticks(60).server("both", player -> {
            ServerPlayer guest = guest(player);
            guest.teleportTo(player.level(), 0.5, -60, 5.5, Set.of(), 180F, 0F, true);
            for (ServerPlayer each : new ServerPlayer[] {player, guest}) {
                ModAttachments.setForm(each, FormState.NONE.withHost(Host.SYMBIOTE, Optional.of(new Genome(Strain.GRAPPLER, 1, each == player ? Grappler.ROSE : Strands.GREEN))));
                SculTechScript.wear(each, FormType.GRAPPLER);
                ModAttachments.setVitals(each, Vitals.EMPTY.withAmount(FormType.GRAPPLER, FormType.GRAPPLER.capacity));
                each.setGameMode(GameType.SURVIVAL);
            }
        }).firstPerson(0, 0).ticks(40).shot("lan_guest_seen_by_host");
        Strands.tap(script, Key.STRIKE);
        script.film("lan_strike", 5, 1).until("the guest is hurt", 20, () -> other().getHealth() < other().getMaxHealth()).ticks(20)
                .run("tries to grab", mc -> AbilityClient.key(Key.STRIKE, true, false)).ticks(12).run("lets go", mc -> AbilityClient.key(Key.STRIKE, false, false))
                .check("no players", () -> Limbs.holds(Minecraft.getInstance().player).isEmpty()).server("allow it", player -> ModConfig.SYNCED.grabPlayers.set(true)).ticks(25)
                .run("where", mc -> start = other().position());
        GrapplerFight.grab(script, 1);
        script.ticks(15).shot("lan_held_seen_by_host").check("lifted", () -> other().getY() > start.y + 0.3)
                .run("winds up", mc -> AbilityClient.key(Key.STRIKE, true, false)).ticks(14).run("throws", mc -> AbilityClient.key(Key.STRIKE, false, false)).ticks(6)
                .check("let go", () -> Limbs.holds(Minecraft.getInstance().player).isEmpty()).until("the guest flies", 40, () -> other().distanceToSqr(Minecraft.getInstance().player) > 8 * 8).shot("lan_thrown")
                .server("not any more", player -> ModConfig.SYNCED.grabPlayers.set(false)).ticks(30)
                // The wall is behind the host: the guest watches the climb.
                .server("closer", player -> {
                    guest(player).teleportTo(player.level(), 0.5, -60, 3.5, Set.of(), 180F, 0F, true);
                    player.teleportTo(player.level(), 0.5, -60, -3.5, Set.of(), 180F, 0F, true);
                }).ticks(5).firstPerson(180, 0);
        Grappler.twice(script).hold("key.forward").until("climbs", 30, () -> Limbs.grip(Minecraft.getInstance().player) == 1).ticks(12).release("key.forward")
                .until("the guest leaves", 1_200, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 1).check("still hangs there", () -> Limbs.hangs(Minecraft.getInstance().player));
        return script;
    }


    private static ServerPlayer guest(ServerPlayer host) {
        return host.level().getServer().getPlayerList().getPlayers().stream().filter(other -> other != host && Grapple.holding(other).isEmpty()).findFirst().orElseThrow();
    }

    private static AbstractClientPlayer other() {
        return Minecraft.getInstance().level.players().stream().filter(player -> player != Minecraft.getInstance().player).findFirst().orElseThrow();
    }

    static Script guest() {
        return new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false)
                .until("is a Grappler", 900, () -> ModAttachments.form(Minecraft.getInstance().player).worn().filter(FormType.GRAPPLER::equals).isPresent()).firstPerson(180, 0)
                .ticks(15).shot("lan_host_seen_by_guest").until("struck", 200, () -> Minecraft.getInstance().player.getHealth() < Minecraft.getInstance().player.getMaxHealth()).film("lan_struck", 4, 1)
                .until("held", 200, () -> Limbs.held(Minecraft.getInstance().player)).ticks(10).shot("lan_held_own_eyes").orbit(90, 15, 7).ticks(3).shot("lan_held_outside")
                .until("thrown", 100, () -> !Limbs.held(Minecraft.getInstance().player)).film("lan_thrown_outside", 5, 2).firstPerson(180, -10)
                .until("sees the host hang", 300, () -> Limbs.hangs(other())).ticks(14).shot("lan_climb_seen_by_guest").ticks(30).check("still hangs", () -> Limbs.hangs(other()) && other().getY() > -59).shot("lan_hang_seen_by_guest");
    }

    private LanGrappler() {}
}
