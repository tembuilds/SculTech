package dev.scultech.visualtest.scripts;

import dev.scultech.client.guide.GuideClient;
import dev.scultech.guide.Guide;
import dev.scultech.logistics.NodeThings;
import dev.scultech.machine.PipeBlockEntity;
import dev.scultech.machine.PipeEnd;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Ends of pipes after their chunk was away, after the neighbour changed, at the border of a section; then the pages of the chapter about all this. */
public final class PipeAttack {
    private static void click(ServerPlayer player, BlockPos pos, Direction side) {
        ItemStack stack = new ItemStack(NodeThings.RESONATOR.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, player.level(), stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(0.4)), side, pos, false));
    }

    private static PipeEnd end(int x, Direction side) {
        return Minecraft.getInstance().level.getBlockEntity(new BlockPos(x, -60, 111)) instanceof PipeBlockEntity<?> pipe ? pipe.end(side) : null;
    }

    public static Script create() {
        // z = 111 | 112 is the border of a chunk: pipes on one side, blocks on the other
        Script s = new Script().hud(false).command("gamemode creative").command("fill 94 -61 104 112 -61 116 smooth_stone").command("tp @s 98.5 -59 108.5").firstPerson(0, 35).ticks(20)
                .command("setblock 97 -60 112 barrel").command("setblock 99 -60 112 barrel").command("setblock 101 -60 112 barrel").command("fill 96 -60 111 102 -60 111 scultech:item_pipe").ticks(5)
                .server("in, out, off", player -> {
                    click(player, new BlockPos(99, -60, 111), Direction.SOUTH);
                    click(player, new BlockPos(101, -60, 111), Direction.SOUTH);
                    click(player, new BlockPos(101, -60, 111), Direction.SOUTH);
                }).ticks(8).shot("pa_before").command("tp @s 3000 0 3000").ticks(60).command("tp @s 98.5 -59 108.5").ticks(60).shot("pa_after_reload")
                .check("ends known after reload", () -> end(97, Direction.SOUTH) == PipeEnd.IN && end(99, Direction.SOUTH) == PipeEnd.OUT && end(101, Direction.SOUTH) == PipeEnd.OFF)
                .command("setblock 97 -60 112 stone").command("setblock 99 -60 112 stone").command("setblock 101 -60 112 stone").ticks(8).shot("pa_stone")
                .command("setblock 97 -60 112 scultech:item_pipe").command("setblock 99 -60 112 scultech:item_pipe").command("setblock 101 -60 112 scultech:item_pipe").ticks(8).shot("pa_pipes")
                .command("setblock 97 -60 112 barrel").command("setblock 99 -60 112 barrel").command("setblock 101 -60 112 barrel").ticks(8).shot("pa_barrels_again");
        int[][] sizes = {{2, 1280, 720}, {3, 1280, 720}, {4, 1280, 960}};
        for (int[] size : sizes) {
            s.run("size", mc -> {
                mc.getWindow().setWindowed(size[1], size[2]);
                mc.options.guiScale().set(size[0]);
            }).ticks(12);
            for (Guide.Page page : Guide.CHAPTERS.stream().filter(chapter -> chapter.id().equals("logistics")).findFirst().orElseThrow().pages()) {
                s.run("page", mc -> GuideClient.open(page)).ticks(3).shot("pg" + size[0] + "_" + page.id());
                if (size[0] == 4) for (int i = 1; i < 4; i++) {
                    int next = i;
                    s.run("next", mc -> {
                        var arrow = new net.minecraft.client.input.KeyEvent(79, 1073741903, 0, false);
                        mc.keyboardHandler.keyPress(mc.getWindow().handle(), 1, arrow);
                        mc.keyboardHandler.keyPress(mc.getWindow().handle(), 0, arrow);
                    }).ticks(3).shot("pg4_" + page.id() + "_" + next);
                }
            }
        }
        return s;
    }

    private PipeAttack() {}
}
