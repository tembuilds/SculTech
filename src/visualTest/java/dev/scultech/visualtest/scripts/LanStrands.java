package dev.scultech.visualtest.scripts;

import dev.scultech.ability.Broodling;
import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.AbilityClient.Key;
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
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;

/** A Brood opens its game to a Howler. bash lan.sh lanStrands lanStrandsGuest: the blast hurts the host, and the host's creature goes for the guest. */
public final class LanStrands {
    public static Script create() {
        return new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, 25599)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 2).ticks(60)
                .server("both", player -> {
                    ServerPlayer guest = player.level().getServer().getPlayerList().getPlayers().stream().filter(other -> other != player).findFirst().orElseThrow();
                    guest.teleportTo(player.level(), 0.5, -60, 7.5, java.util.Set.of(), 180F, 5F, true);
                    wear(player, FormType.BROOD, Strands.GREEN);
                    wear(guest, FormType.HOWLER, Strands.VIOLET);
                }).firstPerson(0, 5).ticks(15).run("call", mc -> AbilityClient.key(Key.STRIKE, true, false)).ticks(1).run("call", mc -> AbilityClient.key(Key.STRIKE, false, false))
                .until("one came", 60, () -> creatures().count() == 1).ticks(20).shot("lan_howler_seen_by_host")
                .until("the blast hits", 400, () -> Minecraft.getInstance().player.getHealth() < 20F).film("lan_blast_seen_by_host", 6, 2)
                .until("the guest leaves", 1_200, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 1);
    }

    private static void wear(ServerPlayer player, FormType type, int colour) {
        ModAttachments.setForm(player, FormState.NONE.withHost(Host.SYMBIOTE, Optional.of(new Genome(Strain.of(type), 1, colour))));
        SculTechScript.wear(player, type);
        ModAttachments.setVitals(player, Vitals.EMPTY.withAmount(type, type.capacity));
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
    }

    private static Stream<Broodling> creatures() {
        return StreamSupport.stream(Minecraft.getInstance().level.entitiesForRendering().spliterator(), false).filter(Broodling.class::isInstance).map(Broodling.class::cast);
    }

    static Script guest() {
        return new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false)
                .until("is a Howler", 900, () -> ModAttachments.form(Minecraft.getInstance().player).worn().filter(FormType.HOWLER::equals).isPresent()).firstPerson(180, 5)
                .until("sees the creature", 200, () -> creatures().count() == 1).ticks(40)
                .check("knows whose it is", () -> creatures().allMatch(creature -> creature.getOwner() != null && !creature.isFrom(Minecraft.getInstance().player))).shot("lan_brood_seen_by_guest")
                .run("blast", mc -> AbilityClient.key(Key.STRIKE, true, false)).ticks(1).run("blast", mc -> AbilityClient.key(Key.STRIKE, false, false)).ticks(13).film("lan_blast", 8, 1)
                .check("paid for it", () -> ModAttachments.vitals(Minecraft.getInstance().player).ichor() < FormType.HOWLER.capacity)
                .until("the creature strikes back", 300, () -> Minecraft.getInstance().player.getHealth() < 20F).shot("lan_struck");
    }

    private LanStrands() {}
}
