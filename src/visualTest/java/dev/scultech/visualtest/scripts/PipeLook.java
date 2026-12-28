package dev.scultech.visualtest.scripts;

import dev.scultech.logistics.NodeThings;
import dev.scultech.machine.PipeBlockEntity;
import dev.scultech.machine.PipeEnd;
import dev.scultech.visualtest.Script;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** The pipes in every shape: straight, corners, a crossing, alone, and all ends, also two next to each other; and in the hand. */
public final class PipeLook {
    private static Script s;

    private static void at(double x, double y, double z, float yaw, float pitch, double distance) {
        double h = Math.cos(Math.toRadians(pitch)) * distance;
        s.command(String.format(java.util.Locale.ROOT, "tp @s %.3f %.3f %.3f", x + Math.sin(Math.toRadians(yaw)) * h, y + Math.sin(Math.toRadians(pitch)) * distance - 1.62,
                z - Math.cos(Math.toRadians(yaw)) * h)).firstPerson(yaw, pitch).ticks(6);
    }

    private static void line(int x0, int y0, int z0, int x1, int y1, int z1) {
        s.command("fill " + x0 + " " + y0 + " " + z0 + " " + x1 + " " + y1 + " " + z1 + " scultech:item_pipe");
    }

    public static Script create() {
        s = new Script().hud(false).command("gamemode spectator").command("tp @s 103 -57 98").ticks(20).command("fill 90 -61 90 120 -61 130 smooth_stone").command("fill 92 -60 112 116 -52 112 deepslate_tiles");
        // straight, corner up, corner to the front; a crossing of all six; a single one
        line(96, -60, 108, 100, -60, 108);
        line(100, -60, 108, 100, -57, 108);
        line(100, -57, 105, 100, -57, 108);
        line(104, -58, 108, 108, -58, 108);
        line(106, -60, 108, 106, -56, 108);
        line(106, -58, 106, 106, -58, 110);
        line(111, -60, 108, 111, -60, 108);
        // two ends side by side on one pipe, in every combination: chest, barrel, furnace
        s.command("setblock 97 -60 104 barrel").command("setblock 96 -60 103 chest").command("setblock 97 -59 103 hopper");
        line(97, -60, 103, 97, -60, 103);
        s.command("setblock 101 -60 104 barrel").command("setblock 102 -60 103 barrel");
        line(101, -60, 103, 101, -60, 103);
        s.command("setblock 105 -60 104 barrel");
        line(103, -60, 103, 107, -60, 103);
        s.ticks(10).server("ends", player -> {
            pipe(player, 97, Direction.WEST, PipeEnd.OUT);
            pipe(player, 101, Direction.SOUTH, PipeEnd.OUT);
            pipe(player, 101, Direction.EAST, PipeEnd.OUT);
            pipe(player, 105, Direction.SOUTH, PipeEnd.OUT);
        }).ticks(10);
        at(98.6, -58.5, 108, 0, 20, 6);
        s.shot("p_corner");
        at(106.5, -57.5, 108.5, 25, 30, 4.5);
        s.shot("p_crossing");
        at(98.5, -59.5, 108.5, -20, 35, 2.2);
        s.shot("p_straight");
        at(111.5, -59.5, 108.5, 25, 30, 2);
        s.shot("p_single");
        at(97.5, -59.4, 103.5, 30, 35, 2.4);
        s.shot("p_ends_in");
        at(101.5, -59.4, 103.5, -30, 35, 2.4);
        s.shot("p_ends_out");
        at(105.5, -59.4, 103.5, 20, 30, 2.6);
        s.shot("p_out");
        s.command("setblock 105 -60 104 air").ticks(3).command("setblock 105 -60 104 barrel").server("off", player -> {
            pipe(player, 105, Direction.SOUTH, PipeEnd.OFF);
            pipe(player, 97, Direction.SOUTH, PipeEnd.OFF);
            for (int x : new int[] {105, 97}) player.level().setBlockAndUpdate(new BlockPos(x, -60, 103), player.level().getBlockState(new BlockPos(x, -60, 103))
                    .setValue(net.minecraft.world.level.block.PipeBlock.SOUTH, false));
        }).ticks(10);
        at(105.5, -59.4, 103.6, 160, 40, 2);
        s.shot("p_off_behind");
        at(105.5, -59.4, 103.9, 35, 55, 1.8);
        s.shot("p_off");
        s.command("setblock 97 -59 103 air").ticks(3);
        at(97.5, -59.4, 103.9, -35, 55, 1.8);
        s.shot("p_off_node");
        // beside the other two kinds, by night, from far away
        s.command("fill 94 -60 100 110 -60 100 scultech:item_pipe").command("fill 94 -60 98 110 -60 98 scultech:fluid_pipe").command("fill 94 -60 96 110 -60 96 scultech:flux_conduit");
        at(102.5, -59.5, 99, 0, 35, 9);
        s.shot("p_kinds").command("time set midnight").ticks(20);
        at(101.5, -59.4, 103.5, -30, 35, 3.5);
        s.shot("p_night").command("time set noon").ticks(10);
        // the other two kinds close up: a crossing each, the conduit dark, with a trickle and with plenty
        s.command("tick freeze").command("fill 90 -60 90 120 -50 101 air").command("fill 96 -58 96 100 -58 96 scultech:fluid_pipe").command("fill 98 -60 96 98 -56 96 scultech:fluid_pipe").command("fill 98 -58 94 98 -58 98 scultech:fluid_pipe");
        // frozen, or the network would switch off light that no energy stands for
        for (int flow = 0; flow < 3; flow++) {
            int x = 103 + flow * 4;
            s.command("fill " + x + " -60 96 " + (x + 2) + " -60 96 scultech:flux_conduit[flow=" + flow + "]").command("fill " + (x + 2) + " -59 96 " + (x + 2) + " -58 96 scultech:flux_conduit[flow=" + flow + "]");
        }
        s.ticks(5);
        at(98.5, -57.5, 96.5, 25, 30, 4.5);
        s.shot("p_fluid_crossing");
        at(108.5, -59, 96.5, 15, 25, 6);
        s.shot("p_flow").command("time set midnight").ticks(20).shot("p_flow_night").command("time set noon").command("tick unfreeze").ticks(10);
        s.hud(true).server("in hand", player -> {
            player.setGameMode(GameType.CREATIVE);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dev.scultech.logistics.Pipes.ITEM_PIPE_ITEM.get(), 8));
            player.getInventory().setItem(1, new ItemStack(dev.scultech.logistics.Pipes.FLUID_PIPE_ITEM.get(), 8));
            player.getInventory().setItem(2, new ItemStack(dev.scultech.machine.Machines.FLUX_CONDUIT_ITEM.get(), 8));
            player.getInventory().setItem(3, new ItemStack(NodeThings.RESONATOR.get()));
        }).command("tp @s 101.5 -60 101.6").firstPerson(0, 42).ticks(20).shot("p_hand");
        return s;
    }

    private static void pipe(net.minecraft.server.level.ServerPlayer player, int x, Direction side, PipeEnd end) {
        ((PipeBlockEntity<?>) player.level().getBlockEntity(new BlockPos(x, -60, 103))).setEnd(side, end);
    }

    private PipeLook() {}
}
