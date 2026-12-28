package dev.scultech.visualtest.scripts;

import dev.scultech.logistics.NodeThings;
import dev.scultech.machine.PipeBlockEntity;
import dev.scultech.machine.PipeEnd;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The three kinds of pipe next to each other, with all looks of their ends. */
public final class Pipes {
    private static final String[] KINDS = {"item_pipe", "fluid_pipe", "flux_conduit"};
    private static final String[] BLOCKS = {"barrel", "cauldron", "scultech:die_press"};

    private static void at(Script s, double x, double y, double z, float yaw, float pitch, double distance) {
        double h = Math.cos(Math.toRadians(pitch)) * distance;
        s.command(String.format(java.util.Locale.ROOT, "tp @s %.3f %.3f %.3f", x + Math.sin(Math.toRadians(yaw)) * h, y + Math.sin(Math.toRadians(pitch)) * distance - 1.62,
                z - Math.cos(Math.toRadians(yaw)) * h)).firstPerson(yaw, pitch).ticks(6);
    }

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator").command("tp @s 103 -57 98").ticks(20).command("fill 90 -61 90 120 -61 130 smooth_stone")
                .command("fill 92 -60 118 116 -54 118 deepslate_tiles");
        for (int i = 0; i < 3; i++) {
            int z = 104 + i * 3;
            // three blocks behind the line: in, out, off; then a corner upwards
            for (int x : new int[] {100, 102, 104}) s.command("setblock " + x + " -60 " + (z + 1) + " " + BLOCKS[i]);
            s.command("fill 99 -60 " + z + " 106 -60 " + z + " scultech:" + KINDS[i]).command("fill 106 -59 " + z + " 106 -58 " + z + " scultech:" + KINDS[i]);
            s.command("fill 109 -60 " + z + " 111 -60 " + z + " scultech:" + KINDS[i]);
        }
        s.ticks(10).server("ends", player -> {
            for (int i = 0; i < 3; i++) {
                ((PipeBlockEntity<?>) player.level().getBlockEntity(new BlockPos(102, -60, 104 + i * 3))).setEnd(Direction.SOUTH, PipeEnd.OUT);
            }
        });
        // off by hand, from the server: a block and a neighbouring pipe
        s.server("off", player -> {
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            ItemStack wrench = new ItemStack(NodeThings.RESONATOR.get());
            for (int i = 0; i < 3; i++) {
                for (int click = 0; click < 2; click++) click(player, wrench, new BlockPos(104, -60, 104 + i * 3), Direction.SOUTH);
                click(player, wrench, new BlockPos(110, -60, 104 + i * 3), Direction.EAST);
            }
            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        }).ticks(10);
        at(s, 104.5, -59.5, 107.5, 0, 35, 8);
        s.shot("pipes_all");
        for (int i = 0; i < 3; i++) {
            at(s, 102.5, -59.6, 104.6 + i * 3, 15, 35, 3);
            s.shot("pipes_ends_" + KINDS[i]);
        }
        for (int i = 0; i < 3; i++) {
            at(s, 104.5, -59.5, 104.7 + i * 3, -35, 30, 2.2);
            s.shot("pipes_off_" + KINDS[i]);
        }
        at(s, 110.8, -59.5, 107.5, -30, 30, 4);
        s.shot("pipes_split");
        at(s, 108.5, -59, 107.5, -20, 25, 5);
        s.shot("pipes_corner");
        s.hud(true).server("items", player -> {
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            player.getInventory().setItem(0, new ItemStack(dev.scultech.logistics.Pipes.ITEM_PIPE_ITEM.get(), 8));
            player.getInventory().setItem(1, new ItemStack(dev.scultech.logistics.Pipes.FLUID_PIPE_ITEM.get(), 8));
            player.getInventory().setItem(2, new ItemStack(dev.scultech.machine.Machines.FLUX_CONDUIT_ITEM.get(), 8));
            click(player, new ItemStack(NodeThings.RESONATOR.get()), new BlockPos(100, -60, 104), Direction.SOUTH);
        }).ticks(5).shot("pipes_message");
        return s.check("block entity knows on the client", () -> Minecraft.getInstance().level.getBlockEntity(new BlockPos(100, -60, 104)) instanceof PipeBlockEntity<?> pipe
                && pipe.end(Direction.SOUTH) == PipeEnd.OUT);
    }

    private static void click(net.minecraft.server.level.ServerPlayer player, ItemStack stack, BlockPos pos, Direction side) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, player.level(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(0.4)), side, pos, false));
    }
}
