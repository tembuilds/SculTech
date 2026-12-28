package dev.scultech.visualtest.scripts;

import dev.scultech.SculTech;
import dev.scultech.machine.CoreDrillBlockEntity;
import dev.scultech.machine.LaserFocuserBlockEntity;
import dev.scultech.machine.MachineBlockEntity;
import dev.scultech.machine.WorkBlockEntity;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Laser focuser and core drill: idle, at work from every side, at several points of the work, and their screens. */
public final class TechMachines {
    private static final int Y = -60;
    private static final BlockPos FOCUSER = new BlockPos(100, Y, 104), DRILL = new BlockPos(103, Y, 104), IDLE_FOCUSER = new BlockPos(108, Y, 104), IDLE_DRILL = new BlockPos(111, Y, 104);

    private static void at(Script s, BlockPos pos, float yaw, float pitch, double distance) {
        double h = Math.cos(Math.toRadians(pitch)) * distance;
        s.command(String.format(java.util.Locale.ROOT, "tp @s %.3f %.3f %.3f", pos.getX() + 0.5 + Math.sin(Math.toRadians(yaw)) * h, pos.getY() + 0.5 + Math.sin(Math.toRadians(pitch)) * distance - 1.62,
                pos.getZ() + 0.5 - Math.cos(Math.toRadians(yaw)) * h)).firstPerson(yaw, pitch).ticks(4);
    }

    private static MachineBlockEntity machine(BlockPos pos) {
        return (MachineBlockEntity) Minecraft.getInstance().getSingleplayerServer().overworld().getBlockEntity(pos);
    }

    private static Item item(String name) {
        return BuiltInRegistries.ITEM.getValue(SculTech.id(name));
    }

    private static WorkBlockEntity seen(BlockPos pos) {
        return (WorkBlockEntity) Minecraft.getInstance().level.getBlockEntity(pos);
    }

    private static void open(Script s, BlockPos pos, String shot) {
        s.server("open " + shot, player -> player.openMenu(machine(pos))).until(shot + " is open", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>)
                .ticks(5).shot(shot).run("close", mc -> mc.player.closeContainer()).ticks(3);
    }

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator").command("tp @s 103 -57 98").ticks(20).command("fill 90 -61 90 122 -61 120 smooth_stone")
                .command("fill 92 -60 110 120 -56 110 deepslate_tiles");
        String[] blocks = {"laser_focuser", "core_drill", "laser_focuser", "core_drill"};
        BlockPos[] places = {FOCUSER, DRILL, IDLE_FOCUSER, IDLE_DRILL};
        for (int i = 0; i < 4; i++) s.command("setblock " + places[i].getX() + " " + Y + " " + places[i].getZ() + " scultech:" + blocks[i] + "[facing=north]");
        s.command("setblock 113 -60 104 scultech:die_press[facing=north]").command("setblock 106 -60 104 scultech:thermal_dynamo[facing=north]");
        for (int i = 2; i < 4; i++) {
            at(s, places[i], 0, 15, 1.7);
            s.shot(blocks[i] + "_idle_front");
            at(s, places[i], 38, 28, 1.9);
            s.shot(blocks[i] + "_idle");
            at(s, places[i], -145, 28, 1.9);
            s.shot(blocks[i] + "_back");
            at(s, places[i], 25, 70, 1.9);
            s.shot(blocks[i] + "_above");
        }
        at(s, new BlockPos(110, Y, 104), 15, 25, 5);
        s.shot("family");
        s.server("fill", player -> {
            LaserFocuserBlockEntity focuser = (LaserFocuserBlockEntity) machine(FOCUSER);
            focuser.items.set(0, ItemResource.of(item("cindersteel_plate")), 4);
            focuser.items.set(1, ItemResource.of(item("flux_core")), 4);
            focuser.items.set(2, ItemResource.of(Items.NETHER_STAR), 1);
        });
        at(s, FOCUSER, 20, 25, 1.7);
        s.shot("focuser_waiting").server("power", player -> {
            for (BlockPos pos : new BlockPos[] {FOCUSER, DRILL}) machine(pos).energy.set(50_000);
        });
        s.command("setblock 100 -61 104 scultech:creative_energy_source").command("setblock 103 -61 104 scultech:creative_energy_source");
        for (int tick : new int[] {40, 200, 400}) focusing(s, tick);
        at(s, FOCUSER, 0, 8, 1.5);
        s.shot("focuser_front");
        at(s, FOCUSER, 75, 20, 1.7);
        s.shot("focuser_side");
        open(s, FOCUSER, "screen_focuser");
        at(s, DRILL, 0, 12, 1.5);
        s.film("drill", 6, 3);
        at(s, DRILL, 38, 28, 1.7);
        s.shot("drill_angle");
        at(s, DRILL, 90, 10, 1.6);
        s.shot("drill_side");
        at(s, new BlockPos(101, Y, 104), 10, 25, 4);
        s.shot("both");
        open(s, DRILL, "screen_drill");
        at(s, IDLE_DRILL, 0, 12, 2.5);
        open(s, IDLE_DRILL, "screen_drill_empty");
        open(s, IDLE_FOCUSER, "screen_focuser_idle");
        for (int tick : new int[] {800, 1200, 1470}) focusing(s, tick);
        open(s, FOCUSER, "screen_focuser_late");
        s.until("the star core is there", 100, () -> !((LaserFocuserBlockEntity) seen(FOCUSER)).shown(LaserFocuserBlockEntity.OUTPUT).isEmpty()).ticks(3).shot("focuser_done");
        s.server("an ore is there", player -> {
            if (machine(DRILL).items.getAmountAsInt(0) == 0) throw new IllegalStateException("no ore");
        });
        open(s, DRILL, "screen_drill_ores");
        s.hud(true).server("items", player -> {
            int slot = 0;
            for (String name : new String[] {"laser_focuser", "core_drill", "thermal_dynamo", "die_press"}) player.getInventory().setItem(slot++, new ItemStack(item(name)));
        }).command("gamemode creative").command("tp @s 100 -59 98").ticks(20).shot("items");
        // out of power: the drill comes to rest
        s.command("setblock 103 -61 104 smooth_stone").server("no power", player -> machine(DRILL).energy.set(0)).ticks(60).check("the drill rests", () -> ((CoreDrillBlockEntity) seen(DRILL)).height(1) == 1);
        return s;
    }

    private static void focusing(Script s, int tick) {
        at(s, FOCUSER, 20, 25, 1.7);
        s.until("focusing at " + tick, 700, () -> seen(FOCUSER).progress() >= tick).shot(String.format("focusing_%04d", tick));
    }
}
