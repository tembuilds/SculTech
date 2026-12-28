package dev.scultech.visualtest.scripts;

import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeThings;
import dev.scultech.visualtest.Script;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

/** Sculk nodes on all six faces, on several blocks, by day and night, and one placed and taken off with real clicks. */
public final class Nodes {
    private static void put(ServerPlayer player, int x, int y, int z, Direction face, DyeColor colour, boolean active) {
        BlockPos pos = new BlockPos(x, y, z);
        Networks.of(player.level().getServer()).of(player);
        dev.scultech.logistics.Nodes.put(player.level(), new Node(pos, face, player.level().getBlockState(pos).getBlock(), colour, player.getUUID(),
                active ? Map.of(1, Link.OFF.withMode(Mode.BOTH)) : Map.of()));
    }

    private static boolean has(int x, int y, int z, Direction face) {
        return dev.scultech.logistics.Nodes.at(net.minecraft.client.Minecraft.getInstance().level, new BlockPos(x, y, z), face) != null;
    }

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode creative").command("time set day").command("time set noon").command("tp @s 103 -57 98").ticks(20)
                .command("fill 96 -61 96 112 -61 112 smooth_stone")
                .command("setblock 100 -60 104 chest[facing=north]").command("setblock 102 -60 104 barrel[facing=up]").command("setblock 104 -60 104 furnace[facing=north]")
                .command("setblock 106 -60 104 scultech:thermal_dynamo").command("setblock 108 -60 104 hopper")
                .command("setblock 103 -57 104 barrel[facing=up]").command("setblock 101 -57 104 chest[facing=north]")
                .server("nodes", player -> {
                    put(player, 100, -60, 104, Direction.UP, DyeColor.CYAN, true);
                    put(player, 100, -60, 104, Direction.NORTH, DyeColor.RED, true);
                    put(player, 102, -60, 104, Direction.UP, DyeColor.LIME, true);
                    put(player, 102, -60, 104, Direction.NORTH, DyeColor.LIME, false);
                    put(player, 104, -60, 104, Direction.UP, DyeColor.ORANGE, true);
                    put(player, 104, -60, 104, Direction.EAST, DyeColor.BLACK, true);
                    put(player, 106, -60, 104, Direction.UP, DyeColor.PURPLE, true);
                    put(player, 106, -60, 104, Direction.WEST, DyeColor.WHITE, true);
                    put(player, 108, -60, 104, Direction.NORTH, DyeColor.YELLOW, true);
                    int i = 0;
                    for (Direction face : Direction.values()) put(player, 103, -57, 104, face, DyeColor.byId(new int[] {9, 14, 4, 5, 2, 1}[i++]), true);
                    put(player, 101, -57, 104, Direction.DOWN, DyeColor.CYAN, false);
                }).command("tp @s 104 -60 100.2").firstPerson(0, 25).ticks(30).shot("row_day")
                .command("tp @s 100.9 -60 102.2").firstPerson(15, 48).ticks(10).shot("chest_day")
                .command("tp @s 103.2 -60 102").firstPerson(20, 50).ticks(10).shot("barrel_day")
                .command("tp @s 105.6 -60 102.4").firstPerson(10, 45).ticks(10).shot("machine_day")
                .command("setblock 104 -58 102 barrier").command("setblock 102 -58 106 barrier")
                .command("tp @s 105 -57 102").firstPerson(40, 30).ticks(10).shot("six_a")
                .command("tp @s 102.0 -60 106.2").firstPerson(-150, -40).ticks(10).shot("six_b")
                .command("tp @s 101.6 -57 106.4").firstPerson(-140, 30).ticks(10).shot("six_c")
                .command("time set midnight").command("tp @s 104 -60 100.2").firstPerson(0, 25).ticks(30).shot("row_night")
                .film("pulse", 4, 14)
                .command("tp @s 100.9 -60 102.2").firstPerson(15, 48).ticks(10).shot("chest_night")
                .command("time set noon").command("gamemode survival").server("empty hands", player -> player.getInventory().clearContent()).command("setblock 100 -60 108 chest[facing=north]").command("tp @s 100.5 -60 106.2").firstPerson(0, 19)
                .server("node in hand", player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NodeThings.SCULK_NODE.get(), 4))).hud(true).ticks(20)
                .tap("key.use").ticks(15).check("placed by click", () -> has(100, -60, 108, Direction.UP))
                .check("no screen", () -> net.minecraft.client.Minecraft.getInstance().gui.screen() == null).shot("placed")
                .check("one used", () -> net.minecraft.client.Minecraft.getInstance().player.getMainHandItem().getCount() == 3)
                .tap("key.use").ticks(5).shot("refused")
                .check("still no screen", () -> net.minecraft.client.Minecraft.getInstance().gui.screen() == null)
                .server("resonator in hand", player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NodeThings.RESONATOR.get()))).ticks(15).shot("resonator")
                .hold("key.sneak").ticks(5).tap("key.use").ticks(3).shot("taken_off").ticks(8).release("key.sneak")
                .check("gone on the client", () -> !has(100, -60, 108, Direction.UP))
                .server("node and break", player -> {
                    put(player, 100, -60, 108, Direction.UP, DyeColor.CYAN, true);
                    player.level().destroyBlock(new BlockPos(100, -60, 108), true);
                }).ticks(4).shot("broken").check("fell off", () -> !has(100, -60, 108, Direction.UP))
                .server("open inventory items", player -> {
                    player.getInventory().add(new ItemStack(NodeThings.SCULK_NODE.get(), 4));
                    player.getInventory().add(new ItemStack(NodeThings.RESONATOR.get()));
                }).screen("inventory", () -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player)).ticks(5).shot("inventory");
        return s;
    }
}
