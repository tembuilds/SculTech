package dev.scultech.visualtest.scripts;

import dev.scultech.logistics.Ichor;
import dev.scultech.machine.Harvester;
import dev.scultech.visualtest.Script;
import java.util.Locale;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.core.BlockPos;

/** The top of a Spawner Harvester, open and under glass, from near and far with the eye moving a little each time: whatever flickers changes its pattern. */
public final class HarvesterTop {
    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator").command("fill 90 -61 80 125 -61 130 smooth_stone").command("setblock 104 -60 104 spawner{SpawnData:{entity:{id:\"zombie\"}},SpawnCount:0s}")
                .command("setblock 108 -60 104 spawner{SpawnData:{entity:{id:\"zombie\"}},SpawnCount:0s}").command("setblock 108 -59 104 glass").command("setblock 100 -60 104 spawner{SpawnData:{entity:{id:\"zombie\"}},SpawnCount:0s}");
        s.server("attach", player -> {
            for (int x : new int[] {100, 104, 108}) Harvester.attach(player.level(), (SpawnerBlockEntity) player.level().getBlockEntity(new BlockPos(x, -60, 104)));
            Harvester.on(player.level().getBlockEntity(new BlockPos(104, -60, 104))).tank.set(Ichor.resource().toStack(1_000));
        }).ticks(30);
        for (int x : new int[] {100, 104, 108}) for (double far : new double[] {1.5, 6, 25}) for (int i = 0; i < 3; i++) {
            double pitch = Math.toRadians(50), nudge = i * 0.013 * far;
            s.command(String.format(Locale.ROOT, "tp @s %.4f %.4f %.4f", x + 0.5 + nudge, -59 + Math.sin(pitch) * far - 1.62, 104.5 - Math.cos(pitch) * far)).firstPerson(0, 50).ticks(4)
                    .shot(String.format(Locale.ROOT, "%s_%02d_%d", x == 100 ? "empty" : x == 104 ? "open" : "glass", (int) far, i));
        }
        return s;
    }

    private HarvesterTop() {}
}
