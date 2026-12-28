package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.Strain;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** A Howler comes and goes in the sight of another player, as in a real game: bash lan.sh lanHowler lanHowlerGuest. The guest takes the pictures. */
public final class LanHowler {
    public static Script create() {
        Script script = new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(MinecraftServer.MultiplayerScope.LAN, true, 25599)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 2).ticks(60).server("both", player -> {
            ServerPlayer guest = player.level().getServer().getPlayerList().getPlayers().stream().filter(other -> other != player).findFirst().orElseThrow();
            guest.teleportTo(player.level(), 1.8, -60, -2.2, Set.of(), 26F, 8F, true);
            ModAttachments.setForm(player, FormState.NONE.withHost(Host.SYMBIOTE, Optional.of(new Genome(Strain.HOWLER, 1, Strands.VIOLET))));
            ModAttachments.setVitals(player, Vitals.EMPTY.withAmount(FormType.HOWLER, FormType.HOWLER.capacity));
        }).look(0, 0).ticks(60);
        scene(script, SceneType.SYMBIOTE_MANIFEST).ticks(100).check("ready", () -> ModAttachments.form(me()).ready() && ModAttachments.form(me()).wears(FormType.HOWLER));
        scene(script, SceneType.SYMBIOTE_RETRACT).ticks(60).check("gone", () -> ModAttachments.form(me()).worn().isEmpty());
        return script.until("the guest leaves", 1_200, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 1);
    }

    private static Script scene(Script script, SceneType type) {
        return script.server(type.toString(), player -> ModAttachments.setForm(player, ModAttachments.form(player).withWorn(Optional.of(FormType.HOWLER))
                .withScene(Optional.of(new Scene(type, player.level().getGameTime(), 0F, 1F, player.position(), 0F, Optional.empty(), 1)))));
    }

    private static LocalPlayer me() {
        return Minecraft.getInstance().player;
    }

    private static boolean plays(SceneType type) {
        return Minecraft.getInstance().level.players().stream().anyMatch(player -> ModAttachments.form(player).scene().filter(scene -> scene.type() == type).isPresent());
    }

    static Script guest() {
        return new Script().hud(false).run("no pause", mc -> mc.options.pauseOnLostFocus = false).firstPerson(26, 8)
                .until("it comes", 900, () -> plays(SceneType.SYMBIOTE_MANIFEST)).ticks(18).film("lan_grow", 20, 2)
                .until("it goes", 300, () -> plays(SceneType.SYMBIOTE_RETRACT)).film("lan_fold", 12, 2).ticks(20);
    }

    private LanHowler() {}
}
