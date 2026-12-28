package dev.scultech.visualtest.scripts;

import dev.scultech.client.logistics.SculkCoilScreen;
import dev.scultech.creative.CreativeSources;
import dev.scultech.form.FormState;
import dev.scultech.form.Wardrobe;
import dev.scultech.logistics.Channel;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.Nodes;
import dev.scultech.logistics.SculkCoil;
import dev.scultech.logistics.SculkCoilBlock;
import dev.scultech.machine.Machines;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The Sculk Coil in its three states, with a real network, and a conduit that does not connect to it. */
public final class Coil {
    private static BlockPos at;

    public static Script create() {
        Script script = new Script().hud(true).server("build", player -> {
            at = player.blockPosition().north(3);
            var level = player.level();
            level.setBlockAndUpdate(at, SculkCoil.BLOCK.get().defaultBlockState());
            level.setBlockAndUpdate(at.west(2), CreativeSources.ENERGY.get().defaultBlockState());
            level.setBlockAndUpdate(at.east(), Machines.FLUX_CONDUIT.get().defaultBlockState());
            level.setBlockAndUpdate(at.east(2), Machines.DIE_PRESS.get().defaultBlockState());
            player.getInventory().setItem(0, new ItemStack(SculkCoil.ITEM.get()));
            wear(player, 200_000);
        }).firstPerson(180, 28).ticks(15).shot("coil_disconnected").check("disconnected", () -> state() == SculkCoil.State.DISCONNECTED)
                .server("nodes", player -> {
                    int channel = Networks.of(player.level().getServer()).addChannel(Networks.of(player.level().getServer()).of(player), "coil", DyeColor.CYAN, Kind.ENERGY).id();
                    for (int i = 0; i < 12; i++) Networks.of(player.level().getServer()).addChannel(Networks.of(player.level().getServer()).of(player), "Reactor " + i, DyeColor.byId(i), Kind.ENERGY);
                    node(player, at.west(2), Direction.UP, CreativeSources.ENERGY.get(), channel, Mode.EXTRACT);
                })
                .run("full screen of nothing yet", mc -> use(mc)).until("screen", 40, () -> screen() != null).ticks(5).shot("menu_disconnected")
                .run("connect", mc -> click(mc, 60, 36)).ticks(3)
                .until("idle", 100, () -> state() == SculkCoil.State.IDLE).ticks(5).shot("menu_idle").run("close", mc -> mc.player.closeContainer()).ticks(3).shot("coil_idle")
                .server("drained", player -> wear(player, 0)).until("active", 100, () -> state() == SculkCoil.State.ACTIVE).ticks(12).shot("coil_active")
                .run("open", Coil::use).until("screen", 40, () -> screen() != null).ticks(25).shot("menu_active").run("close", mc -> mc.player.closeContainer())
                .command("time set midnight").server("drained", player -> wear(player, 0)).ticks(25).shot("coil_night")
                .until("rests again", 300, () -> state() == SculkCoil.State.IDLE).ticks(3)
                .hud(false).command("time set noon");
        corners(script, "idle", 200_000);
        corners(script, "active", 0);
        return script.hud(true)
                .server("back", player -> player.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 3.5)).firstPerson(180, 28).ticks(5)
                .run("open", Coil::use).until("screen", 40, () -> screen() != null).ticks(5).run("disconnect", mc -> click(mc, 60, 36)).ticks(3)
                .until("disconnected again", 40, () -> state() == SculkCoil.State.DISCONNECTED).ticks(3).shot("menu_off_again")
                .server("upgrades", player -> {
                    player.getInventory().setItem(9, new ItemStack(SculkCoil.INFINITE_RANGE_UPGRADE.get()));
                    player.getInventory().setItem(10, new ItemStack(SculkCoil.DIMENSIONAL_UPGRADE.get()));
                    player.getInventory().setItem(11, new ItemStack(SculkCoil.INFINITE_RANGE_UPGRADE.get()));
                }).ticks(3).run("hover empty", mc -> hover(mc, 218, 174)).ticks(3).shot("upgrade_empty").ticks(30).shot("upgrade_empty_other")
                .run("shift", mc -> click(mc, 14 + 18 + 8, 153, 1)).run("connect", mc -> click(mc, 60, 36)).ticks(20)
                .check("works alone", () -> screen().getMenu().upgraded() && screen().getMenu().known().reach() == SculkCoil.Reach.EVERYWHERE).shot("upgrade_dimensional")
                .run("take the other", mc -> click(mc, 14 + 8, 153)).ticks(3).run("swap", mc -> click(mc, 218, 174)).ticks(3).run("put away", mc -> click(mc, 14 + 8, 153)).ticks(4).run("aside", mc -> hover(mc, 40, 140)).ticks(4)
                .check("swapped", () -> screen().getMenu().known().reach() == SculkCoil.Reach.DIMENSION).shot("upgrade_infinite");
    }

    /** From all four corners, near and far, so that faces that flicker would show. */
    private static void corners(Script script, String name, int energy) {
        for (int i = 0; i < 4; i++) {
            int x = i == 0 || i == 3 ? 1 : -1, z = i < 2 ? 1 : -1;
            for (int far = 1; far <= 2; far++) {
                double away = far == 1 ? 1.6 : 9;
                script.server("corner", player -> {
                    wear(player, energy);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                    player.teleportTo(at.getX() + 0.5 + x * away, at.getY() + (away == 9 ? 5 : 0.6), at.getZ() + 0.5 + z * away);
                }).firstPerson(x > 0 ? z > 0 ? 135 : 45 : z > 0 ? 225 : 315, far == 1 ? 36 : 25).ticks(8).until(name, 60, () -> state().getSerializedName().equals(name)).shot(name + "_" + (far == 1 ? "near" : "far") + i);
            }
        }
    }

    private static void use(Minecraft mc) {
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
    }

    private static SculkCoilScreen screen() {
        return Minecraft.getInstance().gui.screen() instanceof SculkCoilScreen screen ? screen : null;
    }

    /** In pixels of the screen's own picture. */
    private static void hover(Minecraft mc, int x, int y) {
        double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
        for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), (screen().getLeftPos() + x) * scale + i, (screen().getTopPos() + y) * scale, 1, 0);
    }

    private static void click(Minecraft mc, int x, int y) {
        click(mc, x, y, 0);
    }

    private static void click(Minecraft mc, int x, int y, int modifiers) {
        hover(mc, x, y);
        var left = new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, modifiers);
        mc.mouseHandler.onButton(mc.getWindow().handle(), left, 1);
        mc.mouseHandler.onButton(mc.getWindow().handle(), left, 0);
    }

    private static SculkCoil.State state() {
        return Minecraft.getInstance().level.getBlockState(at).getValue(SculkCoilBlock.STATE);
    }

    private static void wear(ServerPlayer player, int energy) {
        ItemStack suit = Gantry.item(4);
        suit.set(ModComponents.SUIT, dev.scultech.gantry.Gantry.data(suit).withEnergy(energy));
        ModAttachments.setWardrobe(player, new Wardrobe(suit, List.of()));
        ModAttachments.setForm(player, FormState.NONE.withSuit(suit, true));
    }

    private static void node(ServerPlayer player, BlockPos pos, Direction face, Block host, int channel, Mode mode) {
        Nodes.put(player.level(), new Node(pos, face, host, DyeColor.CYAN, player.getUUID(), Map.of(channel, Link.OFF.withMode(mode))));
    }

    private Coil() {}
}
