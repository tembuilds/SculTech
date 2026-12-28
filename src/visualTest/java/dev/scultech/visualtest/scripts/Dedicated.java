package dev.scultech.visualtest.scripts;

import dev.scultech.client.ability.CutterBeam;
import dev.scultech.client.flight.FlightControl;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The only player of a real dedicated server, where no client class exists: bash server.sh dedicated 0 */
public final class Dedicated {
    private static final String R = "key.scultech.strike", V = "key.scultech.move", G = "key.scultech.form";
    private static Script script;

    public static Script create() {
        script = new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).check("not singleplayer", () -> Minecraft.getInstance().getSingleplayerServer() == null)
                .check("gems of the crystallarium", () -> dev.scultech.client.RecipesFromServer.get().byType(dev.scultech.machine.Machines.CRYSTAL_GROWING.get()).size() == 9 && dev.scultech.machine.CrystalRecipe.all(dev.scultech.client.RecipesFromServer.get()).size() == 9)
                .check("recipes of the machines", () -> !dev.scultech.client.RecipesFromServer.get().byType(dev.scultech.machine.Machines.PRESSING.get()).isEmpty());
        say("gamerule advance_time false");
        say("time set day");
        say("tp @s 0.5 -60 0.5 0 0");
        for (String block : new String[] {"sculk_researcher", "incubation_cradle", "die_press", "gantry_pad", "symbiote_generator", "laser_focuser", "ichor_geode", "core_drill"}) {
            say("setblock 0 -60 3 scultech:" + block + " replace");
            script.ticks(8).run("use " + block, mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(0.5, -59.5, 3), Direction.NORTH, new BlockPos(0, -60, 3), false)))
                    .until("screen of " + block, 60, () -> Minecraft.getInstance().gui.screen() != null).ticks(5).shot("dedicated_" + block).run("close", mc -> mc.player.closeContainer()).ticks(3);
        }
        for (String tank : new String[] {"ichor_tank", "fluid_tank"}) {
            say("setblock 0 -60 3 scultech:" + tank + " replace");
            script.ticks(8).shot("dedicated_" + tank);
        }
        say("setblock 0 -60 3 air");
        for (FormType form : FormType.values()) {
            if (form.implanted()) continue; // see DedicatedSilt
            say("scultech form " + form.getSerializedName());
            script.until("wears " + form, 60, () -> me().ready() && me().wears(form)).orbit(150, 10, 4).ticks(3).shot("dedicated_" + form.getSerializedName()).firstPerson(0, 0).ticks(3)
                    .hold(R).ticks(25).release(R).ticks(10).tap(V).ticks(30);
            if (form == FormType.STARLING) script.check("flies", () -> FlightControl.mode(Minecraft.getInstance().player) == FlightMode.HOVER).hold(R).ticks(8).check("laser", () -> CutterBeam.on(Minecraft.getInstance().player)).release(R)
                    .hold("key.forward").hold("key.sprint").ticks(20).release("key.sprint").release("key.forward");
            if (form == FormType.STARLING) {
                say("execute in minecraft:the_nether run tp @s 0 100 0");
                script.until("in the Nether", 200, () -> Minecraft.getInstance().level.dimension() == Level.NETHER).ticks(40).check("still worn", () -> me().wears(FormType.STARLING));
                say("execute in minecraft:overworld run tp @s 0.5 -60 0.5 0 0");
                script.until("back", 200, () -> Minecraft.getInstance().level.dimension() == Level.OVERWORLD).ticks(40).check("still worn", () -> me().wears(FormType.STARLING));
            }
            say("scultech form none");
            script.until("wears nothing", 60, () -> me().worn().isEmpty() && me().scene().isEmpty()).ticks(5);
            say("tp @s 0.5 -60 0.5 0 0");
        }
        say("clear @s");
        say("scultech form starling");
        script.until("worn", 60, () -> me().ready());
        say("kill @s");
        script.until("dead", 60, () -> Minecraft.getInstance().player.isDeadOrDying()).run("respawn", mc -> {
            mc.player.respawn();
            mc.gui.setScreen(null);
        }).until("alive", 100, () -> Minecraft.getInstance().player.isAlive()).ticks(20).check("the Starling waits with them", () -> me().carries(FormType.STARLING)).hold(G).ticks(30).release(G)
                .until("comes back on", 200, () -> me().ready() && me().wears(FormType.STARLING)).shot("dedicated_again");
        return script.run("/stop", mc -> mc.player.connection.sendCommand("stop")); // the last step: there is no player afterwards
    }

    /** A copy of an old world, with its own player's things. */
    static Script old() {
        script = new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).ticks(40).run("what is there", mc -> {
            StringBuilder found = new StringBuilder("OLDWORLD form " + me() + "\nOLDWORLD vitals " + ModAttachments.vitals(mc.player) + "\n");
            for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
                var stack = mc.player.getInventory().getItem(i);
                if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("scultech")) found.append("OLDWORLD item ").append(stack).append(' ').append(dev.scultech.gantry.Gantry.isSuit(stack) ? dev.scultech.gantry.Gantry.data(stack) : "").append('\n');
            }
            int range = 8;
            for (int x = -range; x <= range; x++) for (int z = -range; z <= range; z++) {
                var chunk = mc.level.getChunk(mc.player.chunkPosition().x() + x, mc.player.chunkPosition().z() + z);
                for (var entity : chunk.getBlockEntities().values()) {
                    var id = BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock());
                    if (id.getNamespace().equals("scultech")) found.append("OLDWORLD block ").append(id.getPath()).append(' ').append(entity.getBlockPos().toShortString()).append(entity instanceof dev.scultech.gantry.GantryPadBlockEntity pad && pad.view().suit() ? " " + pad.view() : "").append('\n');
                }
            }
            System.out.println(found);
        }).shot("old_first").orbit(150, 15, 5).ticks(5).shot("old_outside").ticks(100).check("still connected", () -> Minecraft.getInstance().getConnection() != null);
        say("save-all flush");
        script.ticks(20);
        return script.run("/stop", mc -> mc.player.connection.sendCommand("stop")); // the last step: there is no player afterwards
    }

    private static void say(String command) {
        script.run("/" + command, mc -> mc.player.connection.sendCommand(command)).ticks(3);
    }

    private static FormState me() {
        return ModAttachments.form(Minecraft.getInstance().player);
    }

    private Dedicated() {}
}
