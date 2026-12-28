package dev.scultech.visualtest.scripts;

import dev.scultech.form.SuitModule;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;

/** The host is dust for ten seconds and flies up and down, then mines with the Nano Multitool; the guest watches: bash lan.sh lanDust lanDustGuest */
public final class LanDust {
    public static Script create() {
        Script s = new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, 25599)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> players() == 2).ticks(60).server("the guest beside", player -> player.level().getServer().getPlayerList().getPlayers().stream().filter(other -> other != player).findFirst().orElseThrow()
                .teleportTo(player.level(), 6.5, -60, 1.5, java.util.Set.of(), 90F, 5F, true)).command("setblock 0 -59 2 minecraft:obsidian").ticks(40);
        s.server("dust", player -> AbilityCards.silt(player, SuitModule.DUST_FORM, SuitModule.NANO_MULTITOOL)).firstPerson(0, 10).ticks(20);
        AbilityCards.press(s).ticks(40).hold("key.jump").ticks(5).release("key.jump").ticks(15).hold("key.sneak").ticks(5).release("key.sneak").ticks(170).command("tp @s 0.5 -60 0.5 0 10").firstPerson(0, 10).ticks(10)
                .run("mouse", SiltModules::grab).hold("key.attack").ticks(45).release("key.attack");
        return s.until("the guest leaves", 1_200, () -> players() == 1);
    }

    private static int players() {
        return Minecraft.getInstance().getSingleplayerServer().getPlayerCount();
    }

    private LanDust() {}
}
