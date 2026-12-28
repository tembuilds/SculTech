package dev.scultech.visualtest.scripts;

import dev.scultech.cradle.Culture;
import dev.scultech.form.Strain;
import dev.scultech.visualtest.Script;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** The Grappler in the cradle and in the guide. Its research: the script research. */
public final class GrapplerScreens {
    public static Script create() {
        Script script = new Script().hud(false);
        script.server("room", player -> Cradle.place(player, new BlockPos(0, Cradle.GROUND, 5), Direction.NORTH));
        Cradle.stand(script, 0.5, 3.5, 0, 10);
        Cradle.screen(script, "grappler", 8_000, new Culture(3_000, Grappler.ROSE, Set.of(Strain.GRAPPLER)));
        script.ticks(30).shot("cradle_later").run("close", mc -> mc.player.closeContainer()).ticks(3).hud(true);
        for (int scale : new int[] {2, 4}) {
            script.run("size", mc -> {
                mc.getWindow().setWindowed(1280, scale == 4 ? 960 : 720);
                mc.options.guiScale().set(scale);
            }).ticks(8);
            for (String id : new String[] {"grappler", "upgrades_grappler"}) NewPages.page(script, id, scale);
        }
        return script.run("close", mc -> Minecraft.getInstance().gui.setScreen(null)).ticks(3);
    }

    private GrapplerScreens() {}
}
