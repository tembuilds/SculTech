package dev.scultech.visualtest.scripts;

import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.visualtest.Script;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;

/** Where pipes and nodes touch a block, seen from the side of the block, each from two places close to each other: what flickers looks different in the two. */
public final class Joints {
    private static final String[] PIPES = {"item_pipe", "fluid_pipe", "flux_conduit"}, HOSTS = {"chest[facing=north]", "cauldron", "scultech:thermal_dynamo[facing=north]"};

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator").command("tp @s 103 -57 98").ticks(20).command("fill 90 -61 90 120 -61 130 smooth_stone");
        for (int i = 0; i < 3; i++) {
            int x = 100 + i * 4;
            s.command("setblock " + x + " -60 104 " + HOSTS[i]).command("fill " + x + " -60 105 " + x + " -60 107 scultech:" + PIPES[i]);
        }
        s.ticks(10);
        for (int i = 0; i < 3; i++) twice(s, "pipe_" + PIPES[i], 100 + i * 4 + 0.5, 103.0, 0, 42);
        s.server("cradle", player -> Cradle.place(player, new BlockPos(112, -60, 104), Direction.NORTH)).command("setblock 116 -60 104 scultech:thermal_dynamo[facing=south]").command("setblock 118 -60 104 glass")
                .server("nodes", player -> {
                    put(player, new BlockPos(112, -60, 104), Direction.WEST);
                    put(player, new BlockPos(112, -59, 104), Direction.WEST);
                    put(player, new BlockPos(116, -60, 104), Direction.NORTH);
                    put(player, new BlockPos(100, -60, 104), Direction.NORTH);
                }).ticks(20);
        twice(s, "node_cradle", 110.6, 103.4, -60, 25);
        twice(s, "node_dynamo", 116.9, 102.4, 12, 32);
        twice(s, "node_dynamo_far", 118, 94, 10, 6);
        twice(s, "node_chest", 100.9, 102.4, 12, 32);
        return s;
    }

    private static void twice(Script s, String name, double x, double z, float yaw, float pitch) {
        for (int i = 0; i < 2; i++) s.command(String.format(java.util.Locale.ROOT, "tp @s %.3f -60 %.3f", x + i * 0.02, z + i * 0.015)).firstPerson(yaw, pitch).ticks(6).shot(name + "_" + (i + 1));
    }

    private static void put(ServerPlayer player, BlockPos pos, Direction face) {
        Networks.of(player.level().getServer()).of(player);
        dev.scultech.logistics.Nodes.put(player.level(), new Node(pos, face, player.level().getBlockState(pos).getBlock(), DyeColor.CYAN, player.getUUID(), Map.of(1, Link.OFF.withMode(Mode.BOTH))));
    }

    private Joints() {}
}
