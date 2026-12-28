package dev.scultech.visualtest.scripts;

import dev.scultech.ability.Grapple;
import dev.scultech.client.render.symbiote.Limbs;
import dev.scultech.form.FormType;
import dev.scultech.visualtest.Script;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** A Grappler carried over the ground: level, stairs, steps, a door, a gap, up a wall and over its edge. Every tick is written down, and nothing may jump. */
public final class GrapplerWalk {
    private record At(Vec3 at, int grip) {}

    private static final List<At> WAY = new ArrayList<>();
    private static boolean writing;
    private static int lastTick = -1;

    public static Script create() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Post.class, event -> {
            if (writing && me() != null && me().tickCount != lastTick) {
                lastTick = me().tickCount;
                WAY.add(new At(me().position(), Limbs.grip(me())));
            }
        });
        Script script = new Script().look(0, 0).hud(false).command("gamemode survival").command("fill -6 -61 -6 6 -61 80 smooth_stone");
        // Stairs up to a floor, down again in steps, a hut with a door, a trench, a wall.
        script.command("fill -3 -60 8 3 -60 8 stone_brick_stairs[facing=south]").command("fill -3 -60 9 3 -60 9 stone_bricks").command("fill -3 -59 9 3 -59 9 stone_brick_stairs[facing=south]")
                .command("fill -3 -60 10 3 -59 13 stone_bricks").command("fill -3 -60 14 3 -60 15 stone_bricks")
                .command("fill -3 -60 21 3 -57 24 oak_planks").command("fill 0 -60 21 0 -59 24 air")
                .command("fill -6 -63 31 6 -61 32 air").command("fill -6 -60 40 6 -56 46 stone_bricks");
        Strands.form(script, FormType.GRAPPLER, Grappler.ROSE);
        script.command("tp @s 0.5 -60 0.5 0 0").ticks(10).orbit(70, 12, 5).hold("key.forward").ticks(12).release("key.forward").ticks(8).check("never by themselves", () -> !Limbs.hangs(me()) && me().onGround());
        Grappler.once(script).ticks(2).check("one tap is a jump", () -> !Limbs.hangs(me()) && me().getY() > -59.7).until("lands", 30, () -> me().onGround()).ticks(10).check("and nothing more", () -> !Limbs.hangs(me()) && me().onGround());
        script.command("tp @s 0.5 -60 0.5 0 0").ticks(5);
        Grappler.twice(script).until("lifted", 20, () -> grip() == Grapple.STRIDE).ticks(15).check("holds still", () -> grip() == Grapple.STRIDE && !me().onGround()).run("write", mc -> start()).hold("key.forward")
                .film("lift", 5, 2).until("level", 40, () -> me().getZ() > 5).check("carried", () -> me().getY() > -59.1 && !me().onGround()).shot("level")
                .until("on the stairs", 60, () -> me().getZ() > 9).film("stairs", 4, 3).until("on top", 60, () -> me().getZ() > 12).shot("top").until("down", 60, () -> me().getZ() > 16.5).film("down", 3, 2)
                .until("in the door", 80, () -> me().getZ() > 21.5).shot("door").until("through", 80, () -> me().getZ() > 26).check("lifted again soon", () -> grip() == Grapple.STRIDE)
                .until("over the trench", 80, () -> me().getZ() > 31.5).check("did not fall", () -> me().getY() > -60.2).shot("trench").until("at the wall", 80, () -> me().getZ() > 39.3).film("wall", 8, 3)
                .until("over the edge", 60, () -> me().getZ() > 41.5).shot("edge").check("on the top", () -> me().getY() > -55.2).ticks(8).release("key.forward").run("stop", mc -> writing = false)
                .ticks(20).check("waits up there", () -> grip() == Grapple.STRIDE);
        Grappler.twice(script).until("set down", 40, () -> me().onGround() && !Limbs.hangs(me())).ticks(20).check("stays down", () -> me().onGround() && !Limbs.hangs(me())).shot("down_again").run("smooth?", mc -> judge("walk", 0.3, 0.34, 6));
        // In the eyes, around a corner, jumping, and sneaking.
        script.command("tp @s -4.5 -60 0.5 0 15").ticks(10).hud(true).firstPerson(0, 25).ticks(3).shot("fp_hint_on");
        Grappler.twice(script).until("lifted", 20, () -> grip() == Grapple.STRIDE).shot("fp_hint_off").hold("key.forward").ticks(16).shot("fp_walk").hold("key.jump").ticks(2).release("key.jump").check("jumped", () -> !Limbs.hangs(me()) && me().getDeltaMovement().y > 0)
                .until("caught again", 40, () -> grip() == Grapple.STRIDE).check("without the ground", () -> !me().onGround()).ticks(6).hold("key.sneak").until("on their feet", 30, () -> me().onGround() && !Limbs.hangs(me())).ticks(8)
                .check("sneaks as usual", () -> me().onGround()).release("key.sneak").release("key.forward").ticks(5);
        // What lies below is picked up all the same.
        script.command("summon item -4.5 -60 14.5 {Item:{id:\"diamond\",count:3},PickupDelay:0}").command("tp @s -4.5 -60 8.5 0 15").ticks(5).hold("key.forward").until("picked up", 60, () -> me().getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 3)
                .check("from above", () -> grip() == Grapple.STRIDE).release("key.forward").ticks(3);
        // A wall and a ceiling, all four surfaces in one go.
        script.command("fill -6 -60 66 6 -53 66 stone_bricks").command("fill -6 -53 56 6 -53 66 oak_planks").command("tp @s 0.5 -60 60.5 0 0").look(0, 0).ticks(10).hud(false).orbit(60, 5, 6)
                .run("write", mc -> start()).hold("key.forward").until("up the wall", 60, () -> me().getY() > -57 && grip() == 1).film("up", 3, 4).until("under the ceiling", 60, () -> me().getY() > -55.3).look(180, -20).ticks(12).film("ceiling", 4, 4)
                .look(180, 50).until("back to the ground", 120, () -> grip() == Grapple.STRIDE).film("back", 4, 3).ticks(6).release("key.forward").run("stop", mc -> writing = false).run("smooth?", mc -> judge("surfaces", 0.32, 0.36, 8));
        // In creative two taps still mean flying, and sneaking calls the tentacles.
        script.command("tp @s 0.5 -60 0.5 0 0").ticks(5);
        Grappler.twice(script).until("set down", 40, () -> me().onGround() && !Limbs.hangs(me())).command("gamemode creative").ticks(10).firstPerson(0, 25);
        Grappler.twice(script).ticks(4).check("flies", () -> me().getAbilities().flying && !Limbs.hangs(me())).ticks(10);
        Grappler.twice(script).ticks(4).check("flies no more", () -> !me().getAbilities().flying).until("lands", 60, () -> me().onGround()).ticks(10).check("no tentacles", () -> !Limbs.hangs(me())).shot("fp_hint_creative").hold("key.sneak").ticks(3);
        Grappler.twice(script).release("key.sneak").until("lifted in creative", 30, () -> grip() == Grapple.STRIDE).check("not flying", () -> !me().getAbilities().flying).ticks(10).hold("key.sneak").ticks(3);
        Grappler.twice(script).release("key.sneak").until("let go in creative", 40, () -> me().onGround() && !Limbs.hangs(me())).check("still not flying", () -> !me().getAbilities().flying);
        return script;
    }

    private static void start() {
        WAY.clear();
        writing = true;
    }

    /** The speed may change only so much from one tick to the next, up and down, and level; and the tentacles may not change their mind again and again. */
    private static void judge(String name, double up, double level, int changes) {
        double worstUp = 0, worstLevel = 0;
        int changed = 0, atUp = 0, atLevel = 0;
        StringBuilder all = new StringBuilder();
        for (int i = 2; i < WAY.size(); i++) {
            Vec3 now = WAY.get(i).at.subtract(WAY.get(i - 1).at), before = WAY.get(i - 1).at.subtract(WAY.get(i - 2).at), jerk = now.subtract(before);
            if (Math.abs(jerk.y) > worstUp) worstUp = Math.abs(jerk.y); 
            if (Math.abs(jerk.y) == worstUp) atUp = i;
            if (jerk.horizontalDistance() > worstLevel) atLevel = i;
            worstLevel = Math.max(worstLevel, jerk.horizontalDistance());
            if (WAY.get(i).grip != WAY.get(i - 1).grip) changed++;
            all.append(String.format(Locale.ROOT, "%d g%d z%.2f y%.2f | ", i, WAY.get(i).grip, WAY.get(i).at.z, WAY.get(i).at.y));
        }
        String result = String.format(Locale.ROOT, "%s: %d ticks, most up/down %.3f at %d, level %.3f at %d, %d changes of grip", name, WAY.size(), worstUp, atUp, worstLevel, atLevel, changed);
        System.out.println("SMOOTH " + result + "\nWAY " + all);
        if (worstUp > up || worstLevel > level || changed > changes) throw new IllegalStateException(result);
    }

    private static int grip() {
        return Limbs.grip(me());
    }

    private static LocalPlayer me() {
        return Minecraft.getInstance().player;
    }

    private GrapplerWalk() {}
}
