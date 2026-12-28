package dev.scultech.visualtest.scripts;

import dev.scultech.cradle.Cradle;
import dev.scultech.machine.Harvester;
import dev.scultech.machine.Machines;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Harvester and lifted spawners as the client of a real dedicated server sees them: bash server.sh dedicatedSpawners 0 */
public final class DedicatedSpawners {
    private static final BlockPos AT = new BlockPos(0, -60, 3);
    private static Script script;

    public static Script create() {
        script = new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).check("not singleplayer", () -> Minecraft.getInstance().getSingleplayerServer() == null);
        say("time set day");
        say("gamemode survival");
        say("tp @s 0.5 -60 0.5 0 20");
        say("setblock 0 -60 3 spawner{SpawnData:{entity:{id:\"cave_spider\"}},MinSpawnDelay:123s}");
        hold("scultech:spawner_harvester");
        click(AT).until("the client sees the harvester", 60, () -> harvester() != null).until("used up", 40, () -> hand().isEmpty()).until("it works", 60, () -> harvester().working())
                .until("ichor", 200, () -> harvester().fill(1) > 0).ticks(20).shot("server_harvester");
        hold("scultech:resonator");
        click(AT).ticks(5).shot("server_resonator");
        hold("scultech:biopsy_probe");
        click(AT).until("the game", 60, () -> game() != null).run("start", mc -> game().begin());
        for (int i = 0; i < 4; i++) {
            int root = i;
            script.until("the next root", 100, () -> game().round() != null && game().round().cut() == root).until("the light", 200, () -> game().onLight()).run("cut", mc -> game().keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE, 0, 0, false)));
        }
        script.until("lifted", 60, () -> count(Cradle.LIFTED_SPAWNER.get()) == 1).until("closed", 100, () -> mc().gui.screen() == null).check("the block is gone", () -> mc().level.getBlockState(AT).isAir())
                .until("the harvester is picked up", 200, () -> count(Machines.SPAWNER_HARVESTER.get()) == 1 || mc().level.getEntities(null, new net.minecraft.world.phys.AABB(AT).inflate(3)).size() > 1).shot("server_lifted")
                .run("into the hand", mc -> {
                    for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(Cradle.LIFTED_SPAWNER)) mc.player.getInventory().setSelectedSlot(i);
                }).ticks(5).check("name", () -> hand().getHoverName().getString().equals("Cave Spider Spawner"));
        click(AT.below()).until("placed", 60, () -> mc().level.getBlockState(AT).is(Blocks.SPAWNER)).until("used up", 40, () -> count(Cradle.LIFTED_SPAWNER.get()) == 0)
                .until("the same mob", 60, () -> mc().level.getBlockEntity(AT) instanceof SpawnerBlockEntity spawner && spawner.getSpawner().getOrCreateDisplayEntity(mc().level, AT) != null
                        && spawner.getSpawner().getOrCreateDisplayEntity(mc().level, AT).getType() == EntityTypes.CAVE_SPIDER).check("no harvester", () -> harvester() == null).shot("server_placed");
        return script.run("/stop", mc -> mc.player.connection.sendCommand("stop"));
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static dev.scultech.client.cradle.ExtractionScreen game() {
        return mc().gui.screen() instanceof dev.scultech.client.cradle.ExtractionScreen screen ? screen : null;
    }

    private static Harvester harvester() {
        return Harvester.on(mc().level.getBlockEntity(AT));
    }

    private static ItemStack hand() {
        return mc().player.getMainHandItem();
    }

    private static int count(net.minecraft.world.item.Item item) {
        return mc().player.getInventory().countItem(item);
    }

    private static void hold(String item) {
        say("item replace entity @s weapon.mainhand with " + item);
        script.ticks(5);
    }

    private static Script click(BlockPos pos) {
        Direction face = pos.equals(AT) ? Direction.NORTH : Direction.UP;
        return script.run("click", mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false)));
    }

    private static void say(String command) {
        script.run("/" + command, mc -> mc.player.connection.sendCommand(command)).ticks(3);
    }

    private DedicatedSpawners() {}
}
