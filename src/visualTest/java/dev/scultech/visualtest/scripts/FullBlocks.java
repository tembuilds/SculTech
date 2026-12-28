package dev.scultech.visualtest.scripts;

import dev.scultech.SculTech;
import dev.scultech.logistics.NodeSurface;
import dev.scultech.machine.ThermalDynamoBlockEntity;
import dev.scultech.visualtest.Script;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.shapes.Shapes;

/** The machines that fill their block: every side, at work, pipes on all sockets, side by side with full blocks. */
public final class FullBlocks {
    private static final BlockPos IDLE = new BlockPos(100, -60, 100), PIPED = new BlockPos(106, -59, 100), ROW = new BlockPos(112, -60, 100);

    private static void at(Script s, BlockPos pos, float yaw, float pitch, double distance) {
        double level = Math.cos(Math.toRadians(pitch)) * distance;
        s.command(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f", pos.getX() + 0.5 + Math.sin(Math.toRadians(yaw)) * level, pos.getY() + 0.5 + Math.sin(Math.toRadians(pitch)) * distance - 1.62,
                pos.getZ() + 0.5 - Math.cos(Math.toRadians(yaw)) * level)).firstPerson(yaw, pitch).ticks(4);
    }

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator").command("tp @s 104 -57 94").ticks(20).command("fill 92 -61 90 122 -61 110 smooth_stone");
        s.command("setblock 113 -60 100 iron_block").command("setblock 113 -59 100 iron_block");
        String[] pipes = {"105 -59 100", "107 -59 100", "106 -59 101", "106 -60 100", "106 -58 100", "106 -59 99"};
        for (int i = 0; i < pipes.length; i++) s.command("setblock " + pipes[i] + " scultech:" + (i % 2 == 0 ? "flux_conduit" : "fluid_pipe"));
        for (String name : new String[] {"die_press", "laser_focuser", "core_drill", "thermal_dynamo"}) { // the dynamo last: it is seen at work, by day and by night
            s.command("setblock 100 -60 100 scultech:" + name + "[facing=north]").command("setblock 106 -59 100 scultech:" + name + "[facing=north]").command("setblock 112 -60 100 scultech:" + name + "[facing=north]")
                    .command("setblock 111 -60 100 scultech:" + name + "[facing=west]").command("setblock 112 -59 100 scultech:" + name + "[facing=east]").ticks(5);
            s.check(name + " is a full block", () -> {
                var level = Minecraft.getInstance().level;
                var state = level.getBlockState(IDLE);
                for (Direction side : Direction.values()) if (!NodeSurface.of(level, IDLE, side).in(IDLE, side).equals(net.minecraft.world.phys.Vec3.atCenterOf(IDLE).relative(side, 0.5))) return false;
                return state.is(BuiltInRegistries.BLOCK.getValue(SculTech.id(name))) && Shapes.joinIsNotEmpty(state.getShape(level, IDLE), Shapes.block(), net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME) == false
                        && Shapes.joinIsNotEmpty(state.getCollisionShape(level, IDLE), Shapes.block(), net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME) == false;
            });
            at(s, IDLE, 0, 5, 1.6);
            s.ticks(10).shot(name + "_front");
            at(s, IDLE, 38, 28, 1.9);
            s.shot(name + "_angle");
            at(s, IDLE, -145, 28, 1.9);
            s.shot(name + "_back");
            at(s, IDLE, 90, 5, 1.6);
            s.shot(name + "_side");
            at(s, IDLE, 20, 75, 1.7);
            s.shot(name + "_top");
            at(s, PIPED, 35, 25, 2.6);
            s.shot(name + "_pipes");
            at(s, PIPED, -140, -20, 2.4);
            s.shot(name + "_pipes_below");
            at(s, ROW, 25, 20, 3);
            s.shot(name + "_row");
            if (!name.equals("thermal_dynamo")) continue;
            s.server("start", player -> {
                ThermalDynamoBlockEntity dynamo = (ThermalDynamoBlockEntity) player.level().getBlockEntity(IDLE);
                dynamo.items.set(0, net.neoforged.neoforge.transfer.item.ItemResource.of(Items.COAL), 8);
            }).command("setblock 99 -60 100 blue_ice").ticks(60);
            at(s, IDLE, 0, 5, 1.6);
            s.film(name + "_works", 3, 3);
            at(s, IDLE, -38, 28, 1.9);
            s.shot(name + "_works_angle");
            s.command("time set midnight").ticks(10);
            at(s, IDLE, 38, 28, 1.9);
            s.film(name + "_night", 3, 3);
            at(s, IDLE, 145, 28, 1.9);
            s.shot(name + "_night_back");
        }
        s.command("gamemode creative").command("tp @s 100 -60 95").command("item replace entity @s hotbar.0 with scultech:thermal_dynamo").command("item replace entity @s hotbar.1 with scultech:die_press").command("item replace entity @s hotbar.2 with scultech:laser_focuser").command("item replace entity @s hotbar.3 with scultech:core_drill").firstPerson(0, 10).hud(true).ticks(10).shot("held");
        return s;
    }

    private FullBlocks() {}
}
