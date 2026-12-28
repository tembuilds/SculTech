package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;

/** The host uses the modules of a SILT: blade, shield, swarm, and a blow that should have killed. The guest watches: bash lan.sh lanModules lanModulesGuest */
public final class LanModules {
    private static final String ATTACK = "key.attack", USE = "key.use";

    public static Script create() {
        Script script = new Script().hud(true).command("tp @s 0.5 -60 0.5 180 0").run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, 25599)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 2).ticks(60).command("gamemode survival")
                .server("wear", player -> SiltModules.wear(player, List.of(SuitModule.NANO_MULTITOOL, SuitModule.NANO_COMBAT, SuitModule.SWARM, SuitModule.RECONSTRUCTION)));
        SiltModules.husk(script, 0.5, -1.9);
        script.server("the guest at the side", player -> player.level().getServer().getPlayerList().getPlayers().stream().filter(other -> other != player).findFirst().orElseThrow()
                .teleportTo(player.level(), 4.4, -60, -0.8, java.util.Set.of(), 85F, 8F, true)).look(180, 0).firstPerson(180, 0).ticks(80);
        script.hold(ATTACK).tap(ATTACK).ticks(1).release(ATTACK).ticks(40)
                .hold(USE).until("shield", 40, () -> me().shield()).ticks(30)
                .server("a hit on it", player -> player.hurtServer(player.level(), player.damageSources().mobAttack(husk(player)), 5F)).ticks(20)
                .check("not hurt", () -> Minecraft.getInstance().player.getHealth() == 20F).look(90, 0).ticks(30).look(180, 0).ticks(5).release(USE).ticks(20)
                .hold("key.sneak").ticks(3).tap("key.scultech.strike").ticks(3).release("key.sneak").ticks(80).hold("key.scultech.strike").ticks(40).release("key.scultech.strike").ticks(10)
                .server("a deadly hit", player -> player.hurtServer(player.level(), player.damageSources().generic(), 1_000F)).ticks(5)
                .check("alive", () -> Minecraft.getInstance().player.isAlive());
        return script.until("the guest leaves", 1_200, () -> Minecraft.getInstance().getSingleplayerServer().getPlayerCount() == 1);
    }

    private static LivingEntity husk(net.minecraft.server.level.ServerPlayer player) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(6), e -> e instanceof net.minecraft.world.entity.monster.zombie.Husk).getFirst();
    }

    static Script watch() {
        return new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).look(85, 8)
                .until("sees it", 900, () -> two() && form().wears(FormType.SILT)).until("near", 200, () -> host().distanceTo(Minecraft.getInstance().player) < 6).look(85, 8)
                .until("sees the hit", 300, () -> host().isSwinging()).film("mod_blade", 6, 1)
                .until("sees the shield", 200, () -> form().shield()).ticks(8).shot("mod_shield").ticks(16).film("mod_struck", 5, 2)
                .until("sees them turn", 100, () -> Math.abs(net.minecraft.util.Mth.wrapDegrees(host().getYHeadRot() - 90F)) < 10F).ticks(8).shot("mod_shield_turned")
                .until("sees it go", 200, () -> !form().shield())
                .until("sees the swarm bite", 300, () -> form().swarm() < FormState.WHOLE - 1).film("mod_swarm", 8, 3)
                .until("sees the dust", 300, () -> form().cutting()).ticks(8).film("mod_dust", 3, 6)
                .until("sees it spent", 300, () -> form().swarm() <= 2).film("mod_rebuilt", 8, 2).check("alive", () -> host().isAlive());
    }

    private static boolean two() {
        return Minecraft.getInstance().level.players().size() == 2;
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

    private LanModules() {}
}
