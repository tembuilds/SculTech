package dev.scultech.visualtest.scripts;

import dev.scultech.client.cradle.ExtractionScreen;
import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.ExtractionPayloads.Round;
import dev.scultech.visualtest.Script;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The spawner game, won once and lost twice: by missing and by closing the screen. */
public final class Extraction {
    private static final BlockPos AT = new BlockPos(100, -60, 104);
    private static Script s;

    public static Script create() {
        s = new Script().hud(true).command("gamemode survival").command("fill 90 -61 90 110 -61 110 sculk").command("tp @s 100.5 -60 101.5 0 25");
        open();
        s.shot("warning");
        s.run("cancel", mc -> mc.gui.screen().onClose()).ticks(5).check("cancel is free", () -> spawner());
        open();
        begin();
        s.ticks(6).shot("ready");
        for (int[] at : new int[][] {{1, 1280, 720}, {2, 1280, 720}, {3, 1366, 768}, {2, 1015, 603}}) s.run("scale", mc -> size(mc, at[1], at[2], at[0])).ticks(3).shot("scale" + at[0] + "_" + at[1]);
        s.run("back", mc -> size(mc, 1280, 720, 3)).ticks(3).shot("running");
        for (int i = 0; i < 4; i++) {
            int root = i;
            s.until("the light", 200, () -> screen() == null || onLight()).run("cut", mc -> key(InputConstants.KEY_SPACE));
            if (i == 0) s.film("hit", 8, 1);
            if (i < 3) s.ticks(3).shot("cut" + root).until("next", 60, () -> round().cut() == root + 1);
        }
        s.ticks(8).shot("won").until("closed", 60, () -> screen() == null).check("one spawner", () -> count() == 1 && !spawner()).ticks(5).shot("after");
        open();
        begin();
        s.ticks(26).run("miss", mc -> key(InputConstants.KEY_SPACE)).film("missed", 6, 2).shot("miss").until("again", 60, () -> round().misses() == 1).ticks(16).shot("second").run("miss", mc -> key(InputConstants.KEY_SPACE)).ticks(10).shot("lost")
                .until("closed", 60, () -> screen() == null).check("destroyed", () -> count() == 1 && !spawner()).shot("lost_after");
        open();
        begin();
        s.ticks(20).run("close", mc -> key(InputConstants.KEY_ESCAPE)).ticks(5).check("closing destroys it", () -> screen() == null && !spawner()).shot("closed");
        return s;
    }

    private static void size(Minecraft mc, int width, int height, int scale) {
        mc.getWindow().setWindowed(width, height);
        mc.options.guiScale().set(scale);
        mc.resizeGui();
    }

    private static boolean onLight() {
        // Pressing takes a frame, so not at the very edge.
        return screen().onLight();
    }

    private static boolean spawner() {
        return Minecraft.getInstance().level.getBlockState(AT).is(Blocks.SPAWNER);
    }

    private static int count() {
        return Minecraft.getInstance().player.getInventory().countItem(Cradle.LIFTED_SPAWNER.get());
    }

    private static ExtractionScreen screen() {
        return Minecraft.getInstance().gui.screen() instanceof ExtractionScreen screen ? screen : null;
    }

    private static Round round() {
        return screen().round();
    }

    private static void key(int key) {
        Minecraft.getInstance().gui.screen().keyPressed(new KeyEvent(key, 0, 0, false));
    }

    private static void open() {
        s.command("setblock 100 -60 104 spawner{SpawnData:{entity:{id:\"cave_spider\"}}}").command("item replace entity @s weapon.mainhand with scultech:biopsy_probe").ticks(10)
                .run("probe", mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(AT), Direction.NORTH, AT, false))).until("the screen", 60, () -> screen() != null).ticks(5);
    }

    private static void begin() {
        s.run("start", mc -> screen().begin()).until("begun", 60, () -> round() != null);
    }

    private Extraction() {}
}
