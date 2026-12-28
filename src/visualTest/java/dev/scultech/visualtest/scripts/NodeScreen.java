package dev.scultech.visualtest.scripts;

import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Network;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeMenu;
import dev.scultech.logistics.NodeMenus;
import dev.scultech.logistics.Nodes;
import dev.scultech.visualtest.Script;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** The screen of a node: empty, made by mouse and keyboard, every kind, long names, a long list, small windows. */
public final class NodeScreen {
    private static final BlockPos CHEST = new BlockPos(100, -60, 104);
    private static final int ENTER = 40, ESC = 41, DOWN = 81, TAB = 43; // SDL scancodes; arrows and tab are read by their key code
    private static Script s;

    private static Node node(ServerPlayer player) {
        return Nodes.at(player.level(), CHEST, Direction.NORTH);
    }

    private static NodeMenu menu() {
        return (NodeMenu) Minecraft.getInstance().player.containerMenu;
    }

    private static void open() {
        s.server("open", player -> NodeMenus.open(player, node(player))).until("open", 40, () -> Minecraft.getInstance().gui.screen() instanceof dev.scultech.client.logistics.NodeScreen).ticks(4);
    }

    /** In pixels of the screen's own picture. */
    private static void hover(int x, int y) {
        s.run("hover " + x + " " + y, mc -> {
            var screen = (dev.scultech.client.logistics.NodeScreen) mc.gui.screen();
            double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
            for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), (screen.getLeftPos() + x) * scale + i, (screen.getTopPos() + y) * scale, 1, 0);
        }).ticks(3);
    }

    private static void click(int x, int y, int modifiers) {
        hover(x, y);
        s.run("click", mc -> {
            var left = new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, modifiers);
            mc.mouseHandler.onButton(mc.getWindow().handle(), left, 1);
            mc.mouseHandler.onButton(mc.getWindow().handle(), left, 0);
        }).ticks(5);
    }

    private static void click(int x, int y) {
        click(x, y, 0);
    }

    private static void key(int key) {
        s.run("key " + key, mc -> {
            mc.keyboardHandler.keyPress(mc.getWindow().handle(), 1, new KeyEvent(key, key == DOWN ? 1073741905 : key == TAB ? 9 : 0, 0, false));
            mc.keyboardHandler.keyPress(mc.getWindow().handle(), 0, new KeyEvent(key, key == DOWN ? 1073741905 : key == TAB ? 9 : 0, 0, false));
        }).ticks(5);
    }

    private static void size(int scale, int width, int height) {
        s.run("size " + width, mc -> {
            mc.getWindow().setWindowed(width, height);
            mc.options.guiScale().set(scale);
        }).ticks(10);
    }

    private static void network(String name, Consumer<ServerPlayer> action) {
        s.server(name, action).ticks(5);
    }

    private static void link(ServerPlayer player, int channel, Link link) {
        Nodes.put(player.level(), node(player).withLink(channel, link));
    }

    public static Script create() {
        s = new Script().hud(false).command("gamemode creative").command("tp @s 100.5 -60 101.5").ticks(20).command("setblock 100 -60 104 chest").firstPerson(0, 20);
        s.server("node", player -> {
            Networks.of(player.level().getServer()).of(player);
            Nodes.put(player.level(), new Node(CHEST, Direction.NORTH, Blocks.CHEST, Node.DEFAULT_COLOUR, player.getUUID(), Map.of()));
            player.getInventory().setItem(9, new ItemStack(Items.RAW_IRON, 20));
            player.getInventory().setItem(10, new ItemStack(Items.WATER_BUCKET));
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        });
        size(3, 1280, 720); // 427 x 240
        open();
        s.shot("node_a_empty");
        click(26, 126);
        s.shot("node_b_new");
        click(60, 40);
        s.shot("node_c_name").run("type", mc -> "Ores".chars().forEach(c -> mc.keyboardHandler.charTyped(mc.getWindow().handle(), new CharacterEvent(c)))).ticks(2);
        key(ENTER);
        s.check("named by keyboard", () -> menu().channels().iterator().next().name().equals("Ores"));
        hover(272, 45);
        s.check("on nothing yet", () -> !menu().link(menu().channels().iterator().next().id()).connected()).shot("node_c_not_connected");
        click(150, 45); // extract
        s.check("still not", () -> !menu().link(menu().channels().iterator().next().id()).connected());
        click(272, 45); // connect
        click(247, 64, 1); // more, with shift
        click(76 + 8, 145 + 8, 1); // shift and click on the iron
        s.check("extract, 10, iron", () -> {
            Link link = menu().link(menu().channels().iterator().next().id());
            return link.mode() == Mode.EXTRACT && link.priority() == 10 && link.filter().getFirst().isPresent();
        });
        network("more channels", player -> {
            Networks networks = Networks.of(player.level().getServer());
            Network network = networks.of(player);
            networks.addChannel(network, "Lava", DyeColor.ORANGE, Kind.FLUID);
            networks.addChannel(network, "Main power", DyeColor.YELLOW, Kind.ENERGY);
            networks.addChannel(network, "Feed", DyeColor.MAGENTA, Kind.ICHOR);
            int lava = network.channels().stream().filter(c -> c.kind() == Kind.FLUID).findFirst().orElseThrow().id();
            link(player, lava, Link.OFF.withMode(Mode.INSERT).withFilter(0, Optional.of(new ItemStackTemplate(Items.LAVA_BUCKET))));
        });
        s.shot("node_d_items");
        s.server("upgrades", player -> {
            ItemStack three = dev.scultech.logistics.NodeThings.upgrade(1);
            three.setCount(3);
            player.getInventory().setItem(11, three);
            player.getInventory().setItem(12, dev.scultech.logistics.NodeThings.upgrade(3));
        }).ticks(3);
        hover(275, 171);
        s.shot("node_d_no_upgrade");
        click(76 + 36 + 8, 153, 1); // shift and click
        s.check("one of three", () -> menu().tier() == 1);
        click(76 + 54 + 8, 153);
        click(275, 171);
        s.check("changed", () -> menu().tier() == 3 && dev.scultech.logistics.NodeThings.tier(menu().getCarried()) == 1);
        click(76 + 72 + 8, 153);
        hover(275, 171);
        s.shot("node_d_upgraded");
        click(60, 39);
        s.shot("node_e_fluid");
        click(84, 153, 1);
        s.shot("node_f_refused");
        click(60, 52);
        hover(170, 84);
        s.shot("node_g_energy");
        click(60, 65);
        click(195, 45);
        s.shot("node_h_ichor");
        click(72, 126);
        s.shot("node_i_colour");
        key(ESC);
        click(90, 126);
        s.shot("node_j_kind");
        key(ESC);
        click(60, 26);
        click(84, 153); // pick the iron up
        hover(190, 84);
        s.shot("node_k_carrying");
        click(190, 84);
        s.check("still carried, and shown", () -> menu().getCarried().getCount() == 20).shot("node_l_shown");
        click(84, 153);
        hover(144, 84);
        s.shot("node_m_item_tooltip");
        hover(195, 45);
        s.shot("node_n_mode_tooltip");
        click(108, 126);
        s.shot("node_o_delete");
        network("long names", player -> {
            Networks networks = Networks.of(player.level().getServer());
            Network network = networks.of(player);
            for (int i = 0; i < 24; i++) networks.addChannel(network, i % 5 == 0 ? "WWWWWWWWWWWWWWWWWWWWWWWW" : "Overflow storage no. " + i, DyeColor.byId(i % 16), Kind.values()[i % 4]);
            List.copyOf(network.channels()).forEach(c -> { if (c.id() % 3 == 0) link(player, c.id(), node(player).link(c.id()).withMode(Mode.BOTH)); });
            networks.addChannel(network, "Far", DyeColor.WHITE, Kind.ITEM);
        });
        click(60, 65);
        key(DOWN);
        s.shot("node_p_keyboard");
        for (int i = 0; i < 11; i++) key(DOWN);
        s.shot("node_q_scrolled");
        key(TAB);
        key(TAB);
        s.shot("node_r_tab");
        hover(40, 30);
        s.shot("node_s_row_tooltip");
        s.run("wheel", mc -> mc.gui.screen().mouseScrolled(mc.gui.screen().width / 2.0 - 110, mc.gui.screen().height / 2.0 - 60, 0, 30)).ticks(4).shot("node_t_top");
        s.command("forceload add 2000 2000").ticks(20).server("far node", player -> {
            BlockPos far = new BlockPos(2000, -60, 2000);
            player.level().setBlockAndUpdate(far, Blocks.CHEST.defaultBlockState());
            int first = Networks.of(player.level().getServer()).of(player).channels().iterator().next().id();
            Nodes.put(player.level(), new Node(far, Direction.UP, Blocks.CHEST, Node.DEFAULT_COLOUR, player.getUUID(), Map.of(first, Link.OFF.withMode(Mode.INSERT))));
        }).command("forceload remove all").until("one is not loaded", 400, () -> menu().count(menu().channels().iterator().next().id()).unloaded() == 1);
        click(60, 26);
        s.shot("node_t_unloaded");
        size(2, 960, 540); // 480 x 270
        s.shot("node_u_480");
        size(2, 1280, 720);
        s.shot("node_v_640");
        s.server("host gone", player -> player.level().setBlockAndUpdate(CHEST, Blocks.STONE.defaultBlockState())).until("the screen closes", 20, () -> Minecraft.getInstance().gui.screen() == null);
        return s;
    }
}
