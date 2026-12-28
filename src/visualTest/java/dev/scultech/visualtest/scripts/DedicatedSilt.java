package dev.scultech.visualtest.scripts;

import dev.scultech.client.silt.FabricatorScreen;
import dev.scultech.form.Implanting;
import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModAttachments;
import dev.scultech.silt.FabricatorBlockEntity;
import dev.scultech.silt.FabricatorMenu;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Implanted on a real dedicated server, with parts out of the inventory; then death and the Nether, and out again: bash server.sh dedicatedSilt 0 */
public final class DedicatedSilt {
    private static Script script;

    public static Script create() {
        script = new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).check("not singleplayer", () -> Minecraft.getInstance().getSingleplayerServer() == null);
        say("gamerule advance_time false");
        say("time set day");
        say("gamemode survival");
        say("tp @s 0.5 -60 0.5 180 0");
        say("setblock 0 -60 -3 scultech:nanobot_fabricator[facing=north,part=foot] strict");
        say("setblock 0 -60 -4 scultech:nanobot_fabricator[facing=north,part=head] strict");
        for (String item : new String[] {"silt_core", "nanobot_canister 4", "cindersteel_plate 8", "thruster 4"}) say("give @s scultech:" + item);
        open();
        for (int i = 0; i < 4; i++) {
            int slot = 6 + 27 + i;
            script.run("part", mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, ContainerInput.QUICK_MOVE, mc.player)).ticks(4);
        }
        script.check("no power", () -> menu().status() == Implanting.Answer.NO_POWER);
        say("data merge block 0 -60 -3 {energy:4000000}");
        script.ticks(5).check("ready", () -> menu().status() == Implanting.Answer.READY).shot("dedicated_silt_ready");
        lie(SceneType.IMPLANT);
        script.ticks(180).shot("dedicated_silt").until("implanted", 400, () -> Implanting.hosts(Minecraft.getInstance().player)).ticks(5).check("used up", () -> table().view().canisters() == 0 && table().view().charge() == 0);
        say("kill @s");
        script.until("dead", 60, () -> Minecraft.getInstance().player.isDeadOrDying()).run("respawn", mc -> {
            mc.player.respawn();
            mc.gui.setScreen(null);
        }).until("alive", 100, () -> Minecraft.getInstance().player.isAlive()).ticks(20).check("still in them", () -> Implanting.hosts(Minecraft.getInstance().player));
        say("execute in minecraft:the_nether run tp @s 0 100 0");
        script.until("in the Nether", 200, () -> Minecraft.getInstance().level.dimension() == Level.NETHER).ticks(20).check("still in them", () -> Implanting.hosts(Minecraft.getInstance().player));
        say("execute in minecraft:overworld run tp @s 0.5 -60 0.5 180 0");
        script.until("back", 200, () -> Minecraft.getInstance().level.dimension() == Level.OVERWORLD).ticks(20);
        modules();
        open();
        lie(SceneType.EXTRACT);
        script.until("out", 300, () -> !Implanting.hosts(Minecraft.getInstance().player)).ticks(5).check("in the table", () -> table().view().implant()).shot("dedicated_silt_out");
        return script.run("/stop", mc -> mc.player.connection.sendCommand("stop")); // the last step: there is no player afterwards
    }

    /** Put in at the table by clicks, then used: what other classes a server has shows here. */
    private static void modules() {
        say("give @s scultech:nano_combat");
        say("give @s scultech:swarm");
        say("data merge block 0 -60 -3 {energy:4000000}");
        open();
        for (int i = 0; i < 2; i++) {
            int slot = 6 + 27 + i;
            script.run("module", mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, ContainerInput.QUICK_MOVE, mc.player)).ticks(4);
        }
        script.screen("none", () -> null).until("both in", 40, () -> form().modules().equals(java.util.List.of(SuitModule.NANO_COMBAT, SuitModule.SWARM))).ticks(70).shot("dedicated_modules");
        script.until("charged", 200, () -> ModAttachments.charge(Minecraft.getInstance().player) > 200_000).hold("key.scultech.form").ticks(14).release("key.scultech.form").until("on", 80, () -> form().ready() && form().wears(FormType.SILT));
        say("tp @s 0.5 -60 6.5 0 0");
        say("summon minecraft:husk 0.5 -60 9.0 {NoAI:1b}");
        script.look(0, 0).ticks(20).hold("key.use").until("shield", 40, () -> form().shield()).ticks(6).release("key.use").until("down", 40, () -> !form().shield())
                .hold("key.sneak").ticks(3).tap("key.scultech.strike").ticks(3).release("key.sneak").until("sent", 40, () -> ModAttachments.vitals(Minecraft.getInstance().player).nanobots() < 800).ticks(30).shot("dedicated_swarm")
                .hold("key.scultech.form").ticks(14).release("key.scultech.form").until("inside", 80, () -> form().asleep() && form().scene().isEmpty()).ticks(5);
        say("kill @e[type=husk]");
        say("tp @s 0.5 -60 0.5 180 0");
        script.look(180, 0).ticks(5);
    }

    private static dev.scultech.form.FormState form() {
        return ModAttachments.form(Minecraft.getInstance().player);
    }

    private static void open() {
        script.ticks(8).run("use", mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(0.5, -59.5, -2), Direction.SOUTH, new BlockPos(0, -60, -3), false)))
                .until("the screen", 60, () -> Minecraft.getInstance().gui.screen() instanceof FabricatorScreen).ticks(5);
    }

    private static void lie(SceneType type) {
        script.run("lie down", mc -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, FabricatorMenu.LIE_DOWN))
                .until("lies", 40, () -> ModAttachments.form(Minecraft.getInstance().player).scene().filter(scene -> scene.type() == type).isPresent());
    }

    private static FabricatorMenu menu() {
        return (FabricatorMenu) Minecraft.getInstance().player.containerMenu;
    }

    private static FabricatorBlockEntity table() {
        return (FabricatorBlockEntity) Minecraft.getInstance().level.getBlockEntity(new BlockPos(0, -60, -3));
    }

    private static void say(String command) {
        script.run("/" + command, mc -> mc.player.connection.sendCommand(command)).ticks(3);
    }

    private DedicatedSilt() {}
}
