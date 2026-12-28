package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;
import net.minecraft.world.item.ItemStack;

/** Gantry pad, arms and fabricator beside a machine, off and with light, close enough to see the metal; and all of them as items. */
public final class Retexture {
    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator").command("tp @s 104 -57 94").ticks(20).command("fill 92 -61 90 116 -61 110 smooth_stone")
                .command("setblock 100 -60 100 scultech:gantry_pad[facing=north,light=2]").command("setblock 104 -60 100 scultech:gantry_pad[facing=north,light=0]")
                .command("setblock 107 -60 100 scultech:thermal_dynamo[facing=north]");
        for (int i = 0; i < 3; i++) {
            s.command("setblock 98 " + (i - 60) + " 100 scultech:gantry_arm[facing=east,part=" + i + "]");
            s.command("setblock 102 " + (i - 60) + " 100 scultech:gantry_arm[facing=west,part=" + i + "]");
        }
        for (int light = 0; light < 3; light++) s.command("setblock " + (109 + light * 2) + " -60 99 scultech:nanobot_fabricator[facing=north,part=head,light=" + light + "]").command("setblock " + (109 + light * 2) + " -60 100 scultech:nanobot_fabricator[facing=north,part=foot,light=" + light + "]");
        at(s, 100.5, -59, 100.5, 0, 12, 4).shot("gantry_front");
        at(s, 100.5, -59, 100.5, 40, 25, 4).shot("gantry_angle");
        at(s, 100.5, -59, 100.5, 180, 15, 4).shot("gantry_behind");
        at(s, 100.5, -59.7, 100.5, 0, 55, 1.6).film("pad_on", 3, 4);
        at(s, 104.5, -59.7, 100.5, 25, 35, 1.7).shot("pad_off");
        at(s, 98.5, -58.5, 100.5, -50, 10, 2.4).shot("arm");
        at(s, 98.5, -57.2, 100.5, -30, 15, 2).shot("arm_top");
        at(s, 98.5, -59.3, 100.5, 60, 20, 1.9).shot("arm_foot");
        at(s, 113.5, -59.6, 100, 40, 30, 2.6).film("table_on_head", 2, 6);
        at(s, 113.5, -59.6, 100, 145, 30, 2.6).shot("table_on_foot");
        at(s, 109.5, -59.6, 100, 145, 30, 2.6).shot("table_off_foot");
        at(s, 113.5, -59.6, 100, -20, 70, 2.4).shot("table_above");
        at(s, 108, -59.5, 100, 0, 25, 4.5).shot("side_by_side");
        return s.hud(true).command("gamemode creative").command("tp @s 100 -60 95").server("items", player -> {
            String[] names = {"thermal_dynamo", "die_press", "laser_focuser", "core_drill", "gantry_pad", "gantry_arm", "nanobot_fabricator"};
            for (int i = 0; i < names.length; i++) player.getInventory().setItem(i, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(dev.scultech.SculTech.id(names[i]))));
            player.getInventory().setItem(7, new ItemStack(net.minecraft.world.item.Items.FURNACE));
        }).firstPerson(0, 10).ticks(15).shot("held");
    }

    private static Script at(Script s, double x, double y, double z, float yaw, float pitch, double distance) {
        double level = Math.cos(Math.toRadians(pitch)) * distance;
        return s.command(String.format(java.util.Locale.ROOT, "tp @s %.3f %.3f %.3f", x + Math.sin(Math.toRadians(yaw)) * level, y + Math.sin(Math.toRadians(pitch)) * distance - 1.62,
                z - Math.cos(Math.toRadians(yaw)) * level)).firstPerson(yaw, pitch).ticks(8);
    }

    private Retexture() {}
}
