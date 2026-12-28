package dev.scultech.visualtest.scripts;

import dev.scultech.cradle.Cradle;
import dev.scultech.logistics.Ichor;
import dev.scultech.machine.Harvester;
import dev.scultech.machine.Machines;
import dev.scultech.visualtest.Script;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Spawner Harvester: a spawner before and after, filling up, one whole beat, with pipes, nodes and tanks, at night, taken off again. And a spawner as an item. */
public final class Harvesters {
    private static final int Y = -60;
    private static final BlockPos BARE = new BlockPos(100, Y, 104), NEW = new BlockPos(104, Y, 104), FULL = new BlockPos(108, Y, 104), JOINED = new BlockPos(112, Y, 104);

    private static void at(Script s, BlockPos pos, float yaw, float pitch, double distance) {
        double h = Math.cos(Math.toRadians(pitch)) * distance;
        s.command(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f", pos.getX() + 0.5 + Math.sin(Math.toRadians(yaw)) * h, pos.getY() + 0.6 + Math.sin(Math.toRadians(pitch)) * distance - 1.62,
                pos.getZ() + 0.5 - Math.cos(Math.toRadians(yaw)) * h)).firstPerson(yaw, pitch).ticks(4);
    }

    private static SpawnerBlockEntity spawner(net.minecraft.server.level.ServerPlayer player, BlockPos pos) {
        return (SpawnerBlockEntity) player.level().getBlockEntity(pos);
    }

    private static void click(net.minecraft.server.level.ServerPlayer player, ItemStack with, BlockPos pos, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, with);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false));
    }

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator").command("tp @s 104 -57 98").ticks(20).command("fill 90 -61 90 125 -61 120 smooth_stone");
        String[] mobs = {"zombie", "zombie", "cave_spider", "blaze"};
        BlockPos[] places = {BARE, NEW, FULL, JOINED};
        for (int i = 0; i < 4; i++) s.command("setblock " + places[i].getX() + " " + Y + " 104 spawner{SpawnData:{entity:{id:\"" + mobs[i] + "\"}},SpawnCount:0s}");
        s.command("setblock 111 -60 104 scultech:ichor_tank").command("setblock 113 -60 104 scultech:fluid_pipe").command("setblock 114 -60 104 scultech:ichor_tank").command("setblock 112 -59 104 scultech:fluid_pipe");
        s.server("attach", player -> {
            for (BlockPos pos : new BlockPos[] {NEW, FULL, JOINED}) Harvester.attach(player.level(), spawner(player, pos));
            Harvester.on(spawner(player, FULL)).tank.set(Ichor.resource().toStack(2_600));
        }).ticks(60);
        at(s, BARE, 25, 20, 2.4);
        s.shot("bare");
        at(s, NEW, 25, 20, 2.4);
        s.shot("new_corner");
        int[] yaws = {0, 40, 90, 180};
        for (int i = 0; i < yaws.length; i++) {
            at(s, FULL, yaws[i], i % 2 == 0 ? 8 : 28, 2.4);
            s.shot("at_work_" + yaws[i]);
        }
        at(s, FULL, 20, 65, 2.4);
        s.shot("at_work_top");
        at(s, FULL, 0, 5, 1.6);
        s.shot("mouth");
        at(s, FULL, 25, 18, 2.2);
        s.film("beat", 8, 6);
        at(s, JOINED, 20, 30, 3.4);
        s.shot("joined");
        s.server("full", player -> Harvester.on(spawner(player, FULL)).tank.set(Ichor.resource().toStack(4_000))).ticks(50);
        at(s, FULL, 25, 20, 2.4);
        s.shot("full");
        at(s, new BlockPos(106, Y, 104), 0, 14, 10);
        s.shot("row");
        s.command("time set midnight");
        at(s, FULL, 25, 20, 2.4);
        s.shot("night");
        s.command("time set noon").hud(true).command("gamemode survival").command("tp @s 108.5 -60 101.5 0 25").ticks(5).server("wrench", player -> {
            player.getInventory().setItem(4, new ItemStack(Machines.SPAWNER_HARVESTER.get(), 3));
            click(player, new ItemStack(dev.scultech.logistics.NodeThings.RESONATOR.get()), FULL, Direction.NORTH);
        }).ticks(4).shot("resonator").server("take off", player -> {
            player.setShiftKeyDown(true);
            click(player, player.getMainHandItem(), FULL, Direction.NORTH);
            player.setShiftKeyDown(false);
        }).ticks(6).shot("taken_off").check("gone on the client too", () -> Harvester.on(Minecraft.getInstance().level.getBlockEntity(FULL)) == null)
                .check("the others are still there", () -> Harvester.on(Minecraft.getInstance().level.getBlockEntity(NEW)) != null);
        s.server("probe", player -> {
            player.getInventory().setSelectedSlot(1);
            click(player, new ItemStack(Cradle.BIOPSY_PROBE.get()), FULL, Direction.NORTH);
            if (player.getInventory().countItem(Cradle.LIFTED_SPAWNER.get()) != 1) throw new IllegalStateException("not lifted");
        }).ticks(4).shot("lifted").screen("inventory", () -> new InventoryScreen(Minecraft.getInstance().player)).ticks(4);
        s.run("hover", mc -> hover(mc, Cradle.LIFTED_SPAWNER.get())).ticks(5).shot("tooltip_spawner").run("hover", mc -> hover(mc, Machines.SPAWNER_HARVESTER.get())).ticks(5).shot("tooltip_harvester")
                .run("hover", mc -> hover(mc, Cradle.BIOPSY_PROBE.get())).ticks(5).shot("tooltip_probe").screen("none", () -> null);
        for (String page : new String[] {"spawner_harvester", "ichor_geode", "spore"}) {
            s.screen(page, () -> new dev.scultech.client.guide.GuideScreen(dev.scultech.guide.Guide.PAGES.stream().filter(any -> any.id().equals(page)).findFirst().orElseThrow())).ticks(6).shot("guide_" + page);
        }
        return s.screen("none", () -> null);
    }

    private static void hover(Minecraft mc, net.minecraft.world.item.Item item) {
        var screen = (InventoryScreen) mc.gui.screen();
        var slot = screen.getMenu().slots.stream().filter(any -> any.getItem().is(item)).findFirst().orElseThrow();
        double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
        for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), (screen.getLeftPos() + slot.x + 8) * scale + i, (screen.getTopPos() + slot.y + 8) * scale, 1, 0);
    }

    private Harvesters() {}
}
