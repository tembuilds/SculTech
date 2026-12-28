package dev.scultech.visualtest.scripts;

import dev.scultech.ability.Mirror;
import dev.scultech.client.ability.AbilityEffects;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The host uses its ability cards, the guest watches: bash lan.sh lanCards lanCardsGuest */
public final class LanCards {
    public static Script create() {
        Script s = new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, 25599)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> players() == 2).ticks(60).server("the guest beside", player -> guest(player).teleportTo(player.level(), 7.5, -60, 3.5, java.util.Set.of(), 110F, 5F, true)).ticks(20);
        s.server("bulwark", player -> AbilityCards.wear(player, FormType.RIVET, SuitModule.BULWARK)).ticks(20);
        AbilityCards.press(s).ticks(110).server("stasis", player -> AbilityCards.wear(player, FormType.STARLING, SuitModule.STASIS_PULSE)).ticks(20);
        AbilityCards.press(s).ticks(4).server("an arrow", player -> {
            Arrow arrow = new Arrow(player.level(), 1.5, -58, 7, new ItemStack(Items.ARROW), null);
            arrow.setDeltaMovement(0, 0.02, -1);
            player.level().addFreshEntity(arrow);
        }).ticks(90).server("dust", player -> AbilityCards.silt(player, SuitModule.DUST_FORM)).ticks(20);
        AbilityCards.press(s).ticks(240).server("mirror", player -> AbilityCards.silt(player, SuitModule.MIRROR_SWARM)).command("tp @s 0.5 -60 2.5 0 0").ticks(20);
        return AbilityCards.press(s).ticks(5).command("tp @s 0.5 -60 0.5 0 0").until("the guest leaves", 1_200, () -> players() == 1);
    }

    static Script watch() {
        return new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).look(90, 5)
                .until("a Rivet", 900, () -> host() != null && ModAttachments.form(host()).wears(FormType.RIVET)).ticks(25).film("lan_bulwark", 4, 8)
                .until("an arrow", 400, () -> arrow() != null).ticks(12).film("lan_arrow", 3, 4).check("it hangs", () -> arrow() != null && arrow().getY() > -58.4 && arrow().getZ() > 2)
                .until("dust", 400, () -> AbilityEffects.dustLeft(host().getId(), 0F) > 0F).film("lan_dust", 6, 4).until("reformed", 240, () -> AbilityEffects.dustLeft(host().getId(), 0F) <= 0F).ticks(2).shot("lan_reformed")
                .until("a copy", 400, () -> !copies().isEmpty()).ticks(25).check("it knows whose", () -> copies().getFirst().getOwner() == host()).film("lan_mirror", 3, 10).until("gone", 300, () -> copies().isEmpty()).film("lan_mirror_burst", 3, 1);
    }

    private static List<Mirror> copies() {
        var mc = Minecraft.getInstance();
        return mc.level.getEntitiesOfClass(Mirror.class, mc.player.getBoundingBox().inflate(40));
    }

    private static Arrow arrow() {
        var mc = Minecraft.getInstance();
        return mc.level.getEntitiesOfClass(Arrow.class, mc.player.getBoundingBox().inflate(40)).stream().findFirst().orElse(null);
    }

    private static AbstractClientPlayer host() {
        var mc = Minecraft.getInstance();
        return mc.level.players().stream().filter(player -> player != mc.player).findFirst().orElse(null);
    }

    private static ServerPlayer guest(ServerPlayer host) {
        return host.level().getServer().getPlayerList().getPlayers().stream().filter(other -> other != host).findFirst().orElseThrow();
    }

    private static int players() {
        return Minecraft.getInstance().getSingleplayerServer().getPlayerCount();
    }

    private LanCards() {}
}
