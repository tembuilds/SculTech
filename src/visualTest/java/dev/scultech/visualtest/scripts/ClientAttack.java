package dev.scultech.visualtest.scripts;

import com.mojang.blaze3d.platform.InputConstants;
import dev.scultech.client.logistics.NodeClient;
import dev.scultech.client.logistics.NodeScreen;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeMenu;
import dev.scultech.logistics.NodeThings;
import dev.scultech.logistics.Nodes;
import dev.scultech.visualtest.Script;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Everything a player does with nodes, by real clicks and keys only, and what others can do to them meanwhile. */
public final class ClientAttack {
    private static final BlockPos A = new BlockPos(100, -60, 104), B = new BlockPos(103, -60, 104);
    private static final int ENTER = 40, ESC = 41;
    private static Script s;

    private static NodeMenu menu() {
        return Minecraft.getInstance().player.containerMenu instanceof NodeMenu menu ? menu : null;
    }

    private static boolean open() {
        return Minecraft.getInstance().gui.screen() instanceof NodeScreen;
    }

    private static Object field(Class<?> type, Object of, String name) {
        try {
            var field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(of);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean page(String name) {
        return open() && field(NodeScreen.class, Minecraft.getInstance().gui.screen(), "page").toString().equals(name);
    }

    private static String typed() {
        return (String) field(NodeScreen.class, Minecraft.getInstance().gui.screen(), "typed");
    }

    private static int near() {
        return ((List<?>) field(NodeClient.class, null, "near")).size();
    }

    private static void hover(int x, int y) {
        s.run("hover " + x + " " + y, mc -> {
            if (!(mc.gui.screen() instanceof NodeScreen screen)) return;
            double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
            for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), (screen.getLeftPos() + x) * scale + i, (screen.getTopPos() + y) * scale, 1, 0);
        }).ticks(3);
    }

    private static void press() {
        s.run("click", mc -> {
            var left = new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0);
            mc.mouseHandler.onButton(mc.getWindow().handle(), left, 1);
            mc.mouseHandler.onButton(mc.getWindow().handle(), left, 0);
        }).ticks(5);
    }

    private static void click(int x, int y) {
        hover(x, y);
        press();
    }

    private static void key(int code) {
        s.run("key " + code, mc -> {
            for (int action = 1; action >= 0; action--) mc.keyboardHandler.keyPress(mc.getWindow().handle(), action, new KeyEvent(code, 0, 0, false));
        }).ticks(5);
    }

    /** Down, the letter, held for a while, up: as the real keyboard does it. */
    private static void letter(char c, int held) {
        int scan = c >= 'a' ? c - 'a' + 4 : c - '1' + 30;
        s.run("type " + c, mc -> {
            mc.keyboardHandler.keyPress(mc.getWindow().handle(), 1, new KeyEvent(scan, c, 0, false));
            mc.keyboardHandler.charTyped(mc.getWindow().handle(), new CharacterEvent(c));
        }).ticks(held).run("up " + c, mc -> mc.keyboardHandler.keyPress(mc.getWindow().handle(), 0, new KeyEvent(scan, c, 0, false)));
    }

    private static void size(int scale, int width, int height) {
        s.run("size " + scale + " " + width, mc -> {
            mc.getWindow().setWindowed(width, height);
            mc.options.guiScale().set(scale);
        }).ticks(12);
    }

    private static void hand(java.util.function.Supplier<? extends net.minecraft.world.item.Item> item) {
        s.server("hand", player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item.get()))).ticks(8);
    }

    private static void at(BlockPos chest) {
        s.command("tp @s " + (chest.getX() + 0.5) + " -60 101.5").firstPerson(0, 20).ticks(8);
    }

    private static Link link(int index) {
        return menu().link(channel(index).id());
    }

    private static dev.scultech.logistics.Channel channel(int index) {
        return menu().channels().stream().skip(index).findFirst().orElseThrow();
    }

    private static void check(String name, BooleanSupplier condition) {
        s.check(name, () -> {
            try {
                return condition.getAsBoolean();
            } catch (RuntimeException e) {
                return false;
            }
        });
    }

    private static int count(ServerPlayer player, BlockPos chest) {
        ChestBlockEntity box = (ChestBlockEntity) player.level().getBlockEntity(chest);
        int all = 0;
        for (int i = 0; i < 27; i++) all += box.getItem(i).getCount();
        return all;
    }

    private static final int[] SEEN = new int[2];

    public static Script create() {
        s = new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).command("fill 94 -61 96 112 -61 112 smooth_stone")
                .command("setblock 100 -60 104 chest[facing=north]").command("setblock 103 -60 104 chest[facing=north]").command("gamemode survival")
                .server("iron", player -> {
                    player.getInventory().clearContent();
                    ((ChestBlockEntity) player.level().getBlockEntity(A)).setItem(0, new ItemStack(Items.RAW_IRON, 40));
                    ((ChestBlockEntity) player.level().getBlockEntity(A)).setItem(1, new ItemStack(Items.DIRT, 30));
                    player.getInventory().setItem(9, new ItemStack(Items.RAW_IRON, 20));
                    player.getInventory().setItem(10, new ItemStack(NodeThings.SCULK_NODE.get(), 3));
                });
        size(3, 1280, 720);
        for (BlockPos chest : List.of(A, B)) {
            at(chest);
            hand(NodeThings.SCULK_NODE);
            s.tap("key.use").ticks(8).check("a node on " + chest.toShortString(), () -> Nodes.at(Minecraft.getInstance().level, chest, Direction.NORTH) != null);
        }
        s.shot("at_a_nodes");
        at(A);
        hand(NodeThings.RESONATOR);
        s.tap("key.use").ticks(10);
        check("the resonator opens it", ClientAttack::open);
        s.shot("at_b_jei");

        // two channels, the letters that mean something elsewhere, with the mouse on an item that has a page in the guide
        click(26, 126);
        check("new", () -> page("NEW"));
        click(60, 104);
        check("back", () -> page("LIST"));
        click(26, 126);
        click(60, 39);
        check("name", () -> page("NAME"));
        hover(76 + 18 + 8, 145 + 8);
        letter('g', 20);
        check("g types", () -> typed().equals("g"));
        for (char c : new char[] {'e', 'q', 'r', 'u', 'a', 'f', '1', '2'}) letter(c, 3);
        s.shot("at_c_typed");
        check("all letters typed", () -> page("NAME") && typed().equals("geqruaf12"));
        key(ENTER);
        check("named", () -> page("LIST") && channel(0).name().equals("geqruaf12"));
        click(26, 126);
        click(60, 55);
        click(86, 71);
        check("a second one, with the name it got", () -> menu().channels().size() == 2 && channel(1).kind() == Kind.FLUID && channel(1).name().equals("Fluid"));

        // the settings
        click(60, 27);
        click(150, 45);
        click(197, 64);
        click(197, 64);
        check("extract, -2", () -> link(0).mode() == Mode.EXTRACT && link(0).priority() == -2);
        click(76 + 8, 145 + 8);
        click(144, 84);
        check("raw iron shown, still in the hand", () -> link(0).filter().getFirst().isPresent() && menu().getCarried().getCount() == 20);
        click(76 + 8, 145 + 8);
        click(267, 104);
        check("all but", () -> !link(0).only());
        click(195, 104);
        check("only", () -> link(0).only());
        s.shot("at_d_set");
        key(ESC);
        check("closed", () -> Minecraft.getInstance().gui.screen() == null);
        at(B);
        s.tap("key.use").ticks(10);
        click(60, 27);
        click(194, 45);
        s.ticks(60).server("count", player -> {
            SEEN[0] = count(player, A);
            SEEN[1] = count(player, B);
        });
        check("only the iron arrived", () -> SEEN[0] == 30 && SEEN[1] == 40);
        s.shot("at_e_insert");
        key(ESC);
        at(A);
        s.tap("key.use").ticks(10);
        click(144, 84);
        check("picture cleared", () -> link(0).filter().getFirst().isEmpty());
        s.ticks(50).server("count", player -> SEEN[0] = count(player, A));
        check("now the dirt went too", () -> SEEN[0] == 0);
        click(71, 126);
        click(10 + 4 + 2 * 24 + 11, 19 + 14 + 3 * 15 + 7); // 14: red
        check("red", () -> page("LIST") && channel(0).colour() == DyeColor.RED);
        click(89, 126);
        click(60, 39 + 32);
        check("energy", () -> channel(0).kind() == Kind.ENERGY);
        s.shot("at_f_energy");
        click(89, 126);
        click(60, 39);

        // somebody else deletes the channel between the two clicks on "delete"
        click(60, 40);
        click(107, 126);
        s.shot("at_g_sure").server("somebody else deletes it", player -> {
            var networks = Networks.of(player.level().getServer());
            networks.removeChannel(networks.of(player), networks.of(player).channels().stream().skip(1).findFirst().orElseThrow().id());
        }).ticks(5).shot("at_h_gone_meanwhile");
        press();
        check("the click that was meant for the deleted channel leaves the other one alone", () -> menu().channels().size() == 1);
        s.server("two again", player -> {
            var networks = Networks.of(player.level().getServer());
            var network = networks.of(player);
            if (network.channels().isEmpty()) networks.addChannel(network, "First", DyeColor.RED, Kind.ITEM);
            networks.addChannel(network, "Second", DyeColor.LIME, Kind.ITEM);
        }).ticks(65);

        // and while it is being renamed
        click(60, 40);
        click(53, 126);
        letter('x', 2);
        s.server("deleted while renaming", player -> {
            var networks = Networks.of(player.level().getServer());
            networks.removeChannel(networks.of(player), networks.of(player).channels().stream().skip(1).findFirst().orElseThrow().id());
        }).ticks(5);
        check("back to the list", () -> page("LIST"));
        key(ENTER);
        check("the other one keeps its name", () -> menu().channels().size() == 1 && !channel(0).name().equals("x"));
        click(107, 126);
        press();
        check("the second click deletes", () -> menu().channels().isEmpty());
        s.shot("at_i_empty");

        // a picture of one of our items: its tooltip promises the guide
        s.server("again", player -> {
            var networks = Networks.of(player.level().getServer());
            networks.addChannel(networks.of(player), "WWWWWWWWWWWWWWWWWWWWWWWW", DyeColor.ORANGE, Kind.ITEM);
        }).ticks(5);
        click(76 + 18 + 8, 145 + 8);
        click(144, 84);
        click(76 + 18 + 8, 145 + 8);
        hover(144, 84);
        s.shot("at_j_picture_tooltip").run("g down", mc -> mc.keyboardHandler.keyPress(mc.getWindow().handle(), 1, new KeyEvent(10, 'g', 0, false))).ticks(20);
        check("holding the key does what the tooltip says", () -> Minecraft.getInstance().gui.screen() instanceof dev.scultech.client.guide.GuideScreen);
        s.shot("at_k_guide").run("g up", mc -> mc.keyboardHandler.keyPress(mc.getWindow().handle(), 0, new KeyEvent(10, 'g', 0, false)))
                .run("back", mc -> { if (!open()) mc.gui.screen().onClose(); }).ticks(3);
        check("the node again", ClientAttack::open);

        // sizes
        int[][] sizes = {{1, 1280, 720}, {2, 1280, 720}, {3, 1280, 720}, {4, 1280, 960}, {0, 1280, 720}, {0, 1920, 1080}, {3, 1281, 720}, {2, 854, 480}};
        for (int[] size : sizes) {
            size(size[0], size[1], size[2]);
            hover(267, 104);
            s.shot("at_s" + size[0] + "_" + size[1]);
        }
        size(2, 1280, 720);
        key(ESC);

        // worlds and distances
        s.command("tp @s 100.5 -60 101.5").ticks(5);
        check("two nodes near", () -> near() == 2);
        s.command("execute in minecraft:the_nether run tp @s 100.5 100 101.5").until("nether", 400, () -> Minecraft.getInstance().level.dimension() == net.minecraft.world.level.Level.NETHER).ticks(3);
        check("none in the nether", () -> near() == 0);
        s.command("execute in minecraft:overworld run tp @s 100.5 -60 101.5").until("back", 400, () -> Minecraft.getInstance().level.dimension() == net.minecraft.world.level.Level.OVERWORLD)
                .until("they are back", 200, () -> near() == 2).command("gamemode creative").command("tp @s 3000 0 3000").ticks(40);
        check("none far away", () -> near() == 0);
        s.command("tp @s 100.5 -60 101.5").until("they are back again", 400, () -> near() == 2).command("kill @s").ticks(30).run("respawn", mc -> {
            if (mc.player.isDeadOrDying()) mc.player.respawn();
        }).ticks(40).run("close", mc -> mc.gui.setScreen(null)).command("gamemode creative").command("tp @s 100.5 -60 101.5").ticks(40);
        check("they are there after a respawn", () -> near() == 2);

        s.run("no world, as after leaving one", mc -> {
            var level = mc.level;
            mc.level = null;
            try {
                tick();
                if (near() != 0) throw new IllegalStateException("nodes of a world that was left");
            } finally {
                mc.level = level;
            }
        });
        many();
        return s;
    }

    private static long start;
    private static int frames;

    private static void frames(String name) {
        s.ticks(30).run("from", mc -> {
            start = System.nanoTime();
            frames = 0;
        }).ticks(100).run("to", mc -> org.slf4j.LoggerFactory.getLogger("ATTACK").info("ATTACK {}: {} us per frame, {} frames, near {}", name, (System.nanoTime() - start) / 1000 / Math.max(1, frames), frames, near()));
    }

    /** 2,000 nodes in view. */
    private static void many() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Post.class, event -> frames++);
        s.run("as fast as possible", mc -> {
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(260);
        }).command("fill 200 -60 200 219 -56 219 barrel[facing=up] hollow").command("setblock 209 -47 190 barrier").command("tp @s 209.5 -46 190.5").firstPerson(0, 40).ticks(60);
        frames("no nodes");
        s.server("2,000 nodes", player -> {
            for (int x = 200; x < 220; x++) for (int z = 200; z < 220; z++) for (int y = -60; y < -55; y++) for (Direction face : Direction.values()) {
                BlockPos pos = new BlockPos(x, y, z);
                if (player.level().getBlockState(pos).is(Blocks.BARREL) && player.level().getBlockState(pos.relative(face)).isAir())
                    Nodes.put(player.level(), new Node(pos, face, Blocks.BARREL, DyeColor.byId((x + z) % 16), player.getUUID(), Map.of(1, Link.OFF.withMode(Mode.BOTH))));
            }
        }).ticks(40);
        frames("with nodes");
        s.shot("at_t_many").command("setblock 209 -40 170 barrier").command("tp @s 209.5 -39 170.5").firstPerson(0, 25);
        frames("with nodes, far");
        s.shot("at_t_many_far").run("tick time", mc -> {
            for (int round = 0; round < 3; round++) {
                long from = System.nanoTime();
                for (int i = 0; i < 100; i++) tick();
                org.slf4j.LoggerFactory.getLogger("ATTACK").info("ATTACK tick with {} nodes: {} us", near(), (System.nanoTime() - from) / 100_000);
            }
        });
    }

    private static void tick() {
        try {
            var tick = NodeClient.class.getDeclaredMethod("tick", net.neoforged.neoforge.client.event.ClientTickEvent.Post.class);
            tick.setAccessible(true);
            tick.invoke(null, new Object[] {null});
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private ClientAttack() {}
}
