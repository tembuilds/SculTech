package dev.scultech.visualtest.scripts;

import dev.scultech.client.logistics.ResonatorView;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Network;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeThings;
import dev.scultech.logistics.Nodes;
import dev.scultech.visualtest.Script;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Nodes on blocks of every shape, the waves between them, and what only a resonator shows. */
public final class NodeSight {
    private static int ores, power, feed;

    private static void put(ServerPlayer player, int x, int y, int z, Direction face, Object... links) {
        BlockPos pos = new BlockPos(x, y, z);
        Map<Integer, Link> on = new HashMap<>();
        for (int i = 0; i < links.length; i += 2) on.put((Integer) links[i], Link.OFF.withMode((Mode) links[i + 1]));
        Nodes.put(player.level(), new Node(pos, face, player.level().getBlockState(pos).getBlock(), DyeColor.CYAN, player.getUUID(), on));
    }

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode creative").command("time set day").command("time set noon").command("tp @s 104 -60 100").ticks(20)
                .command("fill 90 -61 90 118 -61 118 smooth_stone");
        String[] blocks = {"chest[facing=north]", "smooth_stone_slab", "smooth_stone_slab[type=top]", "hopper", "brewing_stand", "shulker_box", "cauldron", "decorated_pot", "scultech:sculk_coil", "trapped_chest[facing=north]"};
        for (int i = 0; i < blocks.length; i++) s.command("setblock " + (99 + i) + " -60 104 " + blocks[i]);
        s.server("nodes on shapes", player -> {
            for (int i = 0; i < blocks.length; i++) {
                put(player, 99 + i, -60, 104, Direction.UP, 1, Mode.INSERT);
                put(player, 99 + i, -60, 104, Direction.NORTH, 1, Mode.INSERT);
            }
        }).command("tp @s 101 -59.6 101.6").firstPerson(0, 38).ticks(10).shot("shapes_a").command("tp @s 104 -59.6 101.6").ticks(10).shot("shapes_b").command("tp @s 107 -59.6 101.6").ticks(10).shot("shapes_c")
                .command("setblock 100 -60 104 smooth_stone_slab[type=double]").server("open", player -> {
                    BlockEntity box = player.level().getBlockEntity(new BlockPos(104, -60, 104));
                    ((net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity) box).startOpen(player);
                }).command("tp @s 102.5 -59.6 101.6").ticks(20).shot("shapes_changed");
        s.command("fill 90 -60 104 118 -60 104 air").ticks(5).command("kill @e[type=item]")
                .command("setblock 100 -60 106 chest").command("setblock 105 -60 106 chest").command("setblock 108 -60 104 barrel").command("setblock 103 -60 110 chest").command("setblock 100 -57 110 barrel")
                .command("fill 101 -60 108 102 -58 108 stone")
                .server("network", player -> {
                    Networks networks = Networks.of(player.level().getServer());
                    Network network = networks.of(player);
                    ores = networks.addChannel(network, "Ores", DyeColor.CYAN, Kind.ITEM).id();
                    power = networks.addChannel(network, "Overflow", DyeColor.ORANGE, Kind.ITEM).id();
                    feed = networks.addChannel(network, "Feed", DyeColor.MAGENTA, Kind.ICHOR).id();
                    var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) player.level().getBlockEntity(new BlockPos(100, -60, 106));
                    for (int i = 0; i < 27; i++) chest.setItem(i, new ItemStack(Items.RAW_IRON, 64));
                    put(player, 100, -60, 106, Direction.UP, ores, Mode.EXTRACT, power, Mode.INSERT, feed, Mode.BOTH);
                    put(player, 105, -60, 106, Direction.UP, ores, Mode.INSERT, power, Mode.INSERT, feed, Mode.BOTH);
                    put(player, 108, -60, 104, Direction.WEST, ores, Mode.INSERT);
                    put(player, 103, -60, 110, Direction.UP, power, Mode.INSERT);
                    put(player, 100, -57, 110, Direction.DOWN, power, Mode.INSERT, feed, Mode.INSERT);
                }).command("setblock 102 -58 101 minecraft:glass").command("tp @s 102.5 -57 101.5").firstPerson(0, 35).ticks(15).film("wave", 24, 2).command("setblock 102 -58 101 minecraft:air")
                .check("nothing without a resonator", () -> ResonatorView.view().nodes().isEmpty())
                .server("resonator", player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NodeThings.RESONATOR.get()))).ticks(15).shot("view")
                .check("five nodes, three channels", () -> ResonatorView.view().nodes().size() == 5 && ResonatorView.view().channels().size() == 3)
                .command("tp @s 101 -59.5 104.4").firstPerson(-20, 28).ticks(10).shot("view_near").command("tp @s 104 -50 84").firstPerson(0, 25).ticks(10).shot("view_far")
                .command("time set midnight").command("tp @s 103.5 -59 101").firstPerson(0, 18).ticks(10).shot("view_night").command("time set noon")
                .server("put away", player -> player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)).ticks(5).check("gone", () -> ResonatorView.view().nodes().isEmpty()).shot("without");
        return s;
    }

    private NodeSight() {}
}
