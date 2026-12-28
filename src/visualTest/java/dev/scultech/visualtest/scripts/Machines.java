package dev.scultech.visualtest.scripts;

import dev.scultech.machine.DiePressBlockEntity;
import dev.scultech.machine.MachineBlockEntity;
import dev.scultech.machine.ThermalDynamoBlockEntity;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** A small working plant, each machine idle and running, the ram in its cycle, and the screens. */
public final class Machines {
    private static final int Y = -60;
    private static final BlockPos WATERED = new BlockPos(100, Y, 104), ICED = new BlockPos(103, Y, 104), PRESS = new BlockPos(106, Y, 104);
    private static final BlockPos IDLE_DYNAMO = new BlockPos(100, Y, 124), IDLE_PRESS = new BlockPos(103, Y, 124);

    private static void put(Script s, BlockPos pos, String block) {
        s.command("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + block);
    }

    /** The eye looks at a point from this far away. As a spectator, so that floor and blocks are no obstacle. */
    private static void at(Script s, double x, double y, double z, float yaw, float pitch, double distance) {
        double h = Math.cos(Math.toRadians(pitch)) * distance;
        s.command(String.format(java.util.Locale.ROOT, "tp @s %.3f %.3f %.3f", x + Math.sin(Math.toRadians(yaw)) * h, y + Math.sin(Math.toRadians(pitch)) * distance - 1.62,
                z - Math.cos(Math.toRadians(yaw)) * h)).firstPerson(yaw, pitch).ticks(4);
    }

    private static void at(Script s, BlockPos pos, float yaw, float pitch, double distance) {
        at(s, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, yaw, pitch, distance);
    }

    private static MachineBlockEntity machine(BlockPos pos) {
        return (MachineBlockEntity) Minecraft.getInstance().getSingleplayerServer().overworld().getBlockEntity(pos);
    }

    private static void open(Script s, BlockPos pos, String shot, int wait) {
        s.server("open " + shot, player -> player.openMenu(machine(pos)))
                .until(shot + " is open", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>)
                .ticks(wait).shot(shot).run("close", mc -> mc.player.closeContainer()).ticks(3);
    }

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator").command("tp @s 103 -57 98").ticks(20).command("fill 90 -61 90 116 -61 130 smooth_stone")
                .command("fill 96 -60 110 112 -56 110 deepslate_tiles").command("fill 96 -60 129 112 -56 129 deepslate_tiles");
        // the plant: two dynamos, a line of conduits behind them, a press fed by a hopper
        put(s, WATERED, "scultech:thermal_dynamo[facing=north]");
        put(s, WATERED.west(), "water");
        s.command("fill 98 -60 103 99 -60 105 stone_brick_slab[type=bottom,waterlogged=false]");
        put(s, WATERED.west(), "stone_brick_slab[type=bottom,waterlogged=true]");
        put(s, ICED, "scultech:thermal_dynamo[facing=north]");
        put(s, ICED.east(), "blue_ice");
        put(s, PRESS, "scultech:die_press[facing=north]");
        put(s, PRESS.above(), "hopper[facing=down]");
        s.command("fill 100 -60 105 106 -60 105 scultech:flux_conduit").command("fill 108 -60 105 108 -58 105 scultech:flux_conduit")
                .command("setblock 107 -60 105 scultech:flux_conduit").command("fill 105 -58 105 107 -58 105 scultech:flux_conduit")
                .command("fill 105 -60 106 105 -60 108 scultech:flux_conduit");
        put(s, new BlockPos(105, Y, 109), "scultech:die_press[facing=west]");
        put(s, IDLE_DYNAMO, "scultech:thermal_dynamo[facing=north]");
        put(s, IDLE_PRESS, "scultech:die_press[facing=north]");
        s.command("fill 106 -60 124 108 -60 124 scultech:flux_conduit").command("fill 110 -60 124 110 -58 124 scultech:flux_conduit").command("setblock 111 -59 124 scultech:flux_conduit");
        at(s, 104, -59.3, 104.5, 0, 25, 6);
        s.ticks(20).shot("plant_idle").server("fuel", player -> {
            for (BlockPos pos : new BlockPos[] {WATERED, ICED}) machine(pos).items.set(0, ItemResource.of(Items.COAL), 32);
            machine(PRESS).energy.set(8_000);
            machine(PRESS).items.set(DiePressBlockEntity.INPUT, ItemResource.of(Items.IRON_INGOT), 40);
        }).ticks(130);
        s.shot("plant_running");
        at(s, 104.5, -59.5, 105, 40, 30, 7);
        s.shot("plant_side");
        // close-ups
        at(s, IDLE_DYNAMO, 0, 15, 1.7);
        s.shot("dynamo_idle");
        at(s, IDLE_DYNAMO, 40, 25, 1.9);
        s.shot("dynamo_idle_angle");
        at(s, IDLE_PRESS, 0, 15, 1.7);
        s.shot("press_idle_front");
        at(s, IDLE_PRESS, 35, 25, 1.9);
        s.shot("press_idle");
        at(s, 109, -59, 124.5, 15, 20, 3);
        s.shot("conduit_idle");
        at(s, WATERED, -30, 20, 1.9);
        s.film("dynamo_water", 3, 3);
        at(s, ICED, 35, 25, 1.9);
        s.shot("dynamo_ice");
        at(s, 105.5, -59.5, 105.5, 150, 25, 2);
        s.shot("conduit_running");
        at(s, ICED, -145, 25, 2.2);
        s.shot("dynamo_back");
        // the ram: from the start of a cycle
        at(s, PRESS, 0, 12, 1.6);
        for (int tick : new int[] {2, 20, 40, 47, 49, 50, 52, 57}) {
            s.until("cycle at " + tick, 130, () -> Minecraft.getInstance().level.getBlockEntity(PRESS) instanceof DiePressBlockEntity press && (int) press.cycle(0) == tick)
                    .shot(String.format("ram_%02d", tick));
        }
        s.hud(true).command("gamemode creative");
        at(s, IDLE_DYNAMO, 0, 15, 3);
        open(s, IDLE_DYNAMO, "screen_dynamo_idle", 5);
        at(s, WATERED, 0, 15, 3);
        open(s, WATERED, "screen_dynamo_water", 5);
        open(s, ICED, "screen_dynamo_ice", 5);
        at(s, IDLE_PRESS, 0, 15, 3);
        open(s, IDLE_PRESS, "screen_press_idle", 5);
        at(s, PRESS, 0, 15, 3);
        open(s, PRESS, "screen_press_working", 25);
        s.server("items", player -> {
            int slot = 0;
            for (var item : new net.minecraft.world.item.Item[] {dev.scultech.machine.Machines.THERMAL_DYNAMO_ITEM.get(), dev.scultech.machine.Machines.FLUX_CONDUIT_ITEM.get(),
                    dev.scultech.machine.Machines.DIE_PRESS_ITEM.get(), dev.scultech.machine.Machines.IRON_PLATE.get(), dev.scultech.machine.Machines.SERVO.get()}) {
                player.getInventory().setItem(slot++, new net.minecraft.world.item.ItemStack(item, 3));
            }
        }).ticks(20).shot("items");
        s.server("the plant works", player -> {
            if (machine(PRESS).items.getAmountAsInt(DiePressBlockEntity.OUTPUT) == 0) throw new IllegalStateException("no plates");
            for (BlockPos pos : new BlockPos[] {WATERED, ICED}) if (!((ThermalDynamoBlockEntity) machine(pos)).isRunning()) throw new IllegalStateException("dynamo stands still");
        });
        return s;
    }
}
