package dev.scultech.visualtest.scripts;

import dev.scultech.client.render.symbiote.Limbs;
import dev.scultech.form.FormType;
import dev.scultech.form.Upgrade;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** The Grappler up a wall, along the ceiling, leaping off, and over the edge of a lower wall. */
public final class GrapplerClimb {
    private static double y;

    public static Script create() {
        Script script = new Script().look(0, 0).hud(false).command("gamemode survival").command("fill -4 -60 6 4 -50 8 stone_bricks").command("fill -4 -50 -4 4 -50 5 oak_planks");
        Strands.form(script, FormType.GRAPPLER, Grappler.ROSE, Upgrade.LONG_REACH, Upgrade.SWIFT_CLIMB);
        script.command("tp @s 0.5 -60 4.5 0 0").ticks(5).orbit(50, 10, 5).hold("key.forward").ticks(30).check("a wall alone does nothing", () -> !hangs() && me().onGround());
        Grappler.once(script).ticks(3).check("one tap at the wall is a jump", () -> !hangs() && me().getY() > -59.7).until("lands", 30, () -> me().onGround()).ticks(10).check("still nothing", () -> !hangs());
        Grappler.twice(script).until("grips the wall", 30, GrapplerClimb::hangs).film("climb", 9, 2)
                .until("up at the ceiling", 60, () -> me().getY() > -52.5).release("key.forward").ticks(6).run("remember", mc -> y = mc.player.getY()).shot("hang").ticks(20)
                .check("hangs still", () -> hangs() && Math.abs(me().getY() - y) < 0.05).orbit(-40, 5, 4).ticks(1).shot("hang_right").orbit(95, 5, 4).ticks(1).shot("hang_side")
                .hud(true).firstPerson(20, 5).ticks(5).shot("fp_hang")
                // Along the ceiling, away from the wall.
                .firstPerson(180, -10).hold("key.forward").ticks(12).shot("fp_ceiling").hud(false).orbit(60, -5, 5).film("ceiling", 5, 2).release("key.forward").ticks(5).check("still up there", () -> hangs() && me().getY() > -53)
                .firstPerson(180, 10).hold("key.forward").hold("key.jump").ticks(3).release("key.jump").check("leapt", () -> !hangs()).release("key.forward").until("caught again", 60, GrapplerClimb::hangs).ticks(5).check("unhurt", () -> me().getHealth() >= 20F);

        // Over the edge of a lower wall.
        script.command("tp @s 0.5 -60 0.5 0 0").ticks(5);
        Grappler.twice(script).until("let go", 40, () -> me().onGround() && !hangs());
        script.command("fill -4 -60 -4 4 -50 8 air").command("fill -4 -60 6 4 -56 12 stone_bricks").command("tp @s 0.5 -60 4.5 0 0").look(0, 0).ticks(5).orbit(50, 10, 6);
        Grappler.twice(script).hold("key.forward").ticks(5)
                .until("on top", 80, () -> Limbs.grip(me()) == 3 && me().getY() >= -55.01).release("key.forward").ticks(12).check("stays on top", () -> Limbs.grip(me()) == 3 && me().getY() >= -55.01).shot("on_top");
        Grappler.twice(script).until("stands on top", 40, () -> me().onGround() && !hangs());
        // Beside the wall in the air: only two taps grip, and two more let go.
        script.command("tp @s 0.5 -56.5 4.9 0 0").ticks(3).check("falls", () -> !hangs());
        Grappler.twice(script).check("grips in the air", GrapplerClimb::hangs).ticks(10).check("holds on", () -> hangs() && me().getY() > -59);
        Grappler.twice(script).until("falls again", 40, () -> me().onGround() && !hangs()).ticks(10).check("stays there", () -> !hangs()).command("tp @s 0.5 -56.5 4.9 0 0").ticks(3);
        Grappler.twice(script).check("grips once more", GrapplerClimb::hangs).ticks(4).look(0, 60).hold("key.forward").until("climbs down to the ground", 60, () -> Limbs.grip(me()) == 3 && me().getY() < -58).release("key.forward");
        return script;
    }

    private static LocalPlayer me() {
        return Minecraft.getInstance().player;
    }

    private static boolean hangs() {
        return Limbs.hangs(me());
    }

    private GrapplerClimb() {}
}
