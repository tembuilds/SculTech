package dev.scultech.visualtest.scripts;

import dev.scultech.client.silt.FabricatorScreen;
import dev.scultech.form.Implanting;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModAttachments;
import dev.scultech.silt.FabricatorBlockEntity;
import dev.scultech.silt.FabricatorMenu;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;

/** The host is implanted, gets a module and has it taken out again; the guest stands beside the table with its screen open, then watches: bash lan.sh lanSilt lanSiltGuest */
public final class LanSilt {
    /** Where the host stood: the foot of the table is three blocks north of it. */
    private static final BlockPos TABLE = new BlockPos(0, -60, -3);

    public static Script create() {
        Script script = new Script().hud(true).command("tp @s 0.5 -60 0.5 180 0").run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, 25599)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> players() == 2).ticks(60).server("the guest beside", player -> {
            Fabricator.build(player);
            Fabricator.stock(player);
            ServerPlayer guest = guest(player);
            guest.teleportTo(player.level(), 3.2, -60, -1.2, java.util.Set.of(), 125F, 18F, true);
        }).ticks(20).server("the guest looks into the table", player -> guest(player).openMenu(Fabricator.table(player))).ticks(20);
        Implant.lie(script).ticks(20).server("the guest wants to lie down too", player -> {
            ServerPlayer guest = guest(player);
            if (Implanting.lieDown(guest, TABLE, Fabricator.table(player))) throw new IllegalStateException("two on one table");
        }).until("implanted", 500, () -> Implanting.hosts(Minecraft.getInstance().player)).ticks(20).server("beside", player -> Fabricator.stand(player, -2, 0)).ticks(10)
                .server("a module", player -> Fabricator.table(player).fitted(player, SuitModule.GYRO_FRAME)).ticks(80);
        return Implant.lie(script).until("out", 300, () -> !Implanting.hosts(Minecraft.getInstance().player)).until("the guest leaves", 1_200, () -> players() == 1);
    }

    static Script watch() {
        return new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).look(125, 18)
                .until("the table is open", 900, () -> Minecraft.getInstance().gui.screen() instanceof FabricatorScreen).ticks(3).shot("lan_ready")
                .until("sees them lie", 200, () -> in(SceneType.IMPLANT) && host().getPose() == Pose.SLEEPING).ticks(6).shot("lan_busy")
                .check("the table is busy", () -> ((FabricatorMenu) Minecraft.getInstance().player.containerMenu).status() == Implanting.Answer.BUSY).run("close", mc -> mc.player.closeContainer()).ticks(50).film("lan_in", 12, 25)
                .until("sees them get up", 200, () -> !in(SceneType.IMPLANT) && host().getPose() == Pose.STANDING).ticks(2).shot("lan_up")
                .until("sees the module", 200, () -> table().fitted != null).film("lan_fit", 12, 5)
                .until("sees them lie again", 300, () -> in(SceneType.EXTRACT)).ticks(15).film("lan_out", 8, 20).until("sees the implant in the table", 200, () -> table().view().implant()).ticks(5).shot("lan_end");
    }

    private static boolean in(SceneType type) {
        return Minecraft.getInstance().level.players().size() == 2 && ModAttachments.form(host()).scene().filter(scene -> scene.type() == type).isPresent();
    }

    private static AbstractClientPlayer host() {
        var mc = Minecraft.getInstance();
        return mc.level.players().stream().filter(player -> player != mc.player).findFirst().orElseThrow();
    }

    private static FabricatorBlockEntity table() {
        return (FabricatorBlockEntity) Minecraft.getInstance().level.getBlockEntity(TABLE);
    }

    private static ServerPlayer guest(ServerPlayer host) {
        return host.level().getServer().getPlayerList().getPlayers().stream().filter(other -> other != host).findFirst().orElseThrow();
    }

    private static int players() {
        return Minecraft.getInstance().getSingleplayerServer().getPlayerCount();
    }

    private LanSilt() {}
}
