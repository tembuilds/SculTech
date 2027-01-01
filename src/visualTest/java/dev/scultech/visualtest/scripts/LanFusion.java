package dev.scultech.visualtest.scripts;

import dev.scultech.ModConfig;
import dev.scultech.form.Host;
import dev.scultech.form.SceneType;
import dev.scultech.fusion.HeartMenu;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;

/** Two at one fusion: the host has the tech valve, the guest the other, and the guest gets the suit: bash lan.sh lanFusion lanFusionGuest */
public final class LanFusion {
    public static Script create() {
        Script script = new Script().hud(true).command("tp @s 0.5 -60 0.5 180 0").run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, 25599)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 2).ticks(200).server("chamber", player -> {
            FusionChamber.heart(player);
            FusionChamber.build(player, 25);
            ModConfig.SYNCED.fusionSeconds.set(10);
            guest(player).teleportTo(player.level(), 2.5, -60, -0.5, java.util.Set.of(), 160F, 0F, true);
        }).ticks(20).server("stock", FusionChamber::stock).ticks(5).server("both look", player -> {
            player.openMenu(FusionChamber.table(player));
            guest(player).openMenu(FusionChamber.table(player));
        }).ticks(20).run("fuse", mc -> FusionChamber.press(HeartMenu.FUSE)).ticks(5);
        for (int i = 0; i < 110; i++) script.run("the tech valve", mc -> {
            if (mc.player.containerMenu instanceof HeartMenu) FusionChamber.balance(false);
        }).ticks(2);
        return script.server("it is made", player -> {
            if (!FusionChamber.table(player).holdsImplant() && FusionChamber.table(player).progress() < 1) throw new IllegalStateException("progress " + FusionChamber.table(player).progress());
        }).until("the suit", 120, () -> FusionChamber.clientHeart().view().suit()).run("close", mc -> mc.player.closeContainer()).hud(false).firstPerson(180, 0).server("the guest goes in", player -> {
            guest(player).closeContainer();
            FusionChamber.stand(guest(player), 0, 0.1);
        }).until("it closes", 40, () -> Minecraft.getInstance().level.players().stream().anyMatch(each -> ModAttachments.form(each).scene().filter(scene -> scene.type() == SceneType.SCULTECH_JOIN).isPresent())).film("lan_join", 9, 9)
                .until("the guest has it", 60, () -> Minecraft.getInstance().level.players().stream().anyMatch(each -> ModAttachments.form(each).host() == Host.FUSED)).server("as before", player -> ModConfig.SYNCED.fusionSeconds.set(60))
                .until("the guest leaves", 1_200, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 1);
    }

    private static ServerPlayer guest(ServerPlayer host) {
        return host.level().getServer().getPlayerList().getPlayers().stream().filter(other -> other != host).findFirst().orElseThrow();
    }

    private LanFusion() {}
}
