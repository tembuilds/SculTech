package dev.scultech.visualtest.scripts;

import dev.scultech.SculTech;
import dev.scultech.client.guide.GuideClient;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Strain;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/** What the forms do to the body: shown in tooltips, book and settings, and really jumped and walked by a client. */
public final class Stats {
    private static double ground, highest;

    public static Script create() {
        Script script = new Script().hud(true).look(0, 0);
        jump(script, "bare", 1.1, 1.4);
        script.server("stalker", player -> Forms.wear(player, FormType.STALKER)).ticks(5);
        jump(script, "stalker", 2.1, 2.4);
        script.server("a wall of one block", player -> {
            for (int x = -2; x <= 2; x++) for (int z = 3; z <= 12; z++) player.level().setBlockAndUpdate(player.blockPosition().offset(x, 0, z), Blocks.STONE.defaultBlockState());
        }).ticks(5).run("ground", mc -> ground = mc.player.getY()).hold("key.forward").ticks(18).release("key.forward")
                .check("walked up a full block", () -> Minecraft.getInstance().player.getY() > ground + 0.9).ticks(5);
        script.server("off", player -> Forms.clear(player)).ticks(5);
        Cradle.chest(script, "none", () -> ItemStack.EMPTY); // the first one opens before the mouse has a place
        Cradle.chest(script, "stats_rivet", () -> Gantry.item(4));
        Cradle.chest(script, "stats_reaver", () -> Cradle.symbiote(Strain.REAVER, 0xFF8A1F));
        Cradle.chest(script, "stats_stalker", () -> Cradle.symbiote(Strain.STALKER, 0x29DFEB));
        script.run("close", mc -> mc.player.closeContainer()).ticks(3);
        for (String id : new String[] {"rivet_abilities", "reaver", "stalker"}) {
            script.run("page " + id, mc -> GuideClient.open(dev.scultech.guide.Guide.PAGES.stream().filter(page -> page.id().equals(id)).findFirst().orElseThrow())).ticks(3).shot("page_" + id + "_1")
                    .run("next", mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT, 0, 0, false))).ticks(3).shot("page_" + id + "_2");
        }
        return script.screen("config", () -> new ConfigurationScreen(ModList.get().getModContainerById(SculTech.MODID).orElseThrow(), null)).ticks(3)
                .run("balance", mc -> Hud.press(mc, "Balance")).ticks(3).run("stats", mc -> Hud.press(mc, "Change Stats")).ticks(3).shot("config_stats").screen("none", () -> null);
    }

    private static void jump(Script script, String who, double least, double most) {
        script.run("ground " + who, mc -> ground = highest = mc.player.getY()).hold("key.jump").ticks(2).release("key.jump");
        for (int i = 0; i < 20; i++) script.run("height", mc -> highest = Math.max(highest, mc.player.getY())).ticks(1);
        script.check("jump of " + who, () -> highest - ground > least && highest - ground < most);
    }

    private Stats() {}
}
