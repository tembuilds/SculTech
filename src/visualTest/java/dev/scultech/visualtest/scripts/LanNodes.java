package dev.scultech.visualtest.scripts;

import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeMenu;
import dev.scultech.logistics.NodeMenus;
import dev.scultech.logistics.NodeThings;
import dev.scultech.logistics.Nodes;
import dev.scultech.visualtest.Script;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** Two players and one network over LAN. This one owns it, {@link LanNodesGuest} may use it only after they are in one team. */
public final class LanNodes {
    private static final BlockPos FROM = new BlockPos(100, -60, 104), TO = new BlockPos(103, -60, 104);

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static int players() {
        return mc().getSingleplayerServer().getPlayerCount();
    }

    private static ServerPlayer guest() {
        return mc().getSingleplayerServer().getPlayerList().getPlayers().stream().filter(player -> !player.getUUID().equals(mc().player.getUUID())).findFirst().orElseThrow();
    }

    private static int iron(ServerPlayer player, BlockPos pos) {
        return mc().getSingleplayerServer().submit(() -> ((Container) player.level().getBlockEntity(pos)).countItem(Items.IRON_INGOT)).join(); // blocks can only be read on their own thread
    }

    private static Node seen(BlockPos pos) {
        return Nodes.at(mc().level, pos, Direction.UP);
    }

    private static boolean open() {
        return mc().gui.screen() instanceof dev.scultech.client.logistics.NodeScreen;
    }

    public static Script create() {
        return new Script().hud(true).command("gamemode survival").command("tp @s 98.5 -60 101.5 -20 25").ticks(20).run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, 25598)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> players() == 2).ticks(40).server("two barrels, one set up", player -> {
            guest().teleportTo(player.level(), 103.5, -60, 102.3, Set.of(), 0F, 38F, true);
            Networks networks = Networks.of(player.level().getServer());
            int channel = networks.addChannel(networks.of(player), "Iron", DyeColor.ORANGE, Kind.ITEM).id();
            for (BlockPos pos : new BlockPos[] {FROM, TO}) {
                player.level().setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
                Nodes.put(player.level(), new Node(pos, Direction.UP, Blocks.BARREL, Node.DEFAULT_COLOUR, player.getUUID(), pos == FROM ? Map.of(channel, Link.OFF.withMode(Mode.EXTRACT)) : Map.of()));
            }
            ((Container) player.level().getBlockEntity(FROM)).setItem(0, new ItemStack(Items.IRON_INGOT, 64));
            guest().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NodeThings.RESONATOR.get()));
            guest().getInventory().setItem(9, NodeThings.upgrade(1));
        }).until("the guest was refused", 600, () -> guest().isShiftKeyDown())
                .check("nothing moved yet", () -> iron(guest(), FROM) == 64 && guest().containerMenu == guest().inventoryMenu)
                .command("team add crew").command("team join crew @a").until("the guest opened it", 400, () -> guest().containerMenu instanceof NodeMenu)
                .server("me too", player -> NodeMenus.open(player, Nodes.at(player.level(), TO, Direction.UP)))
                .until("the iron arrived", 400, () -> iron(guest(), TO) == 64 && iron(guest(), FROM) == 0).ticks(5)
                .until("I see the upgrade of the guest", 200, () -> mc().player.containerMenu instanceof NodeMenu menu && menu.tier() == 1)
                .check("I see what the guest did", () -> mc().player.containerMenu instanceof NodeMenu menu && menu.link(menu.channels().iterator().next().id()).mode() == Mode.INSERT)
                .shot("lan_node_host").ticks(20)
                .server("red", player -> Nodes.put(player.level(), Nodes.at(player.level(), TO, Direction.UP).withColour(DyeColor.RED)))
                .until("the guest saw it", 400, () -> guest().containerMenu == guest().inventoryMenu).ticks(20)
                .check("my screen is still open", LanNodes::open)
                .server("away with the barrel", player -> player.level().destroyBlock(TO, true)).until("closed by itself", 40, () -> !open())
                .until("the guest leaves", 1_200, () -> players() == 1);
    }

    static Script asGuest() {
        Script script = new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false)
                .until("sees both nodes", 600, () -> seen(FROM) != null && seen(TO) != null && seen(FROM).active() && !seen(TO).active())
                .until("has the Resonator", 100, () -> mc().player.getMainHandItem().is(NodeThings.RESONATOR.get())).ticks(20).shot("lan_node_seen")
                .tap("key.use").ticks(12).shot("lan_node_refused").check("no screen", () -> !open())
                .hold("key.sneak").ticks(10).release("key.sneak").until("in the team", 400, () -> mc().player.getTeam() != null).ticks(5)
                .tap("key.use").until("the screen", 60, LanNodes::open).ticks(10);
        click(script, 195, 45); // Insert
        click(script, 272, 45); // Connect
        click(script, 84, 153); // take the upgrade
        click(script, 275, 171); // and put it in
        return script.ticks(10).shot("lan_node_guest").check("upgraded", () -> mc().player.containerMenu instanceof NodeMenu menu && menu.tier() == 1 && menu.getCarried().isEmpty()).until("active", 40, () -> seen(TO).active()).until("red", 400, () -> seen(TO).colour() == DyeColor.RED)
                .run("close", mc -> mc.player.closeContainer()).ticks(10).shot("lan_node_red")
                .until("gone with its barrel", 400, () -> seen(TO) == null).ticks(5).shot("lan_node_gone");
    }

    private static void click(Script script, int x, int y) {
        script.run("point at " + x + ", " + y, mc -> {
            var screen = (dev.scultech.client.logistics.NodeScreen) mc.gui.screen();
            double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
            for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), (screen.getLeftPos() + x) * scale + i, (screen.getTopPos() + y) * scale, 1, 0);
        }).ticks(3).run("click", mc -> {
            var left = new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0);
            mc.mouseHandler.onButton(mc.getWindow().handle(), left, 1);
            mc.mouseHandler.onButton(mc.getWindow().handle(), left, 0);
        }).ticks(8);
    }

    private LanNodes() {}
}
