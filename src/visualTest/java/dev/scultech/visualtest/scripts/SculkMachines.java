package dev.scultech.visualtest.scripts;

import dev.scultech.cradle.Cradle;
import dev.scultech.form.Genome;
import dev.scultech.form.Strain;
import dev.scultech.form.SymbioteData;
import dev.scultech.logistics.Ichor;
import dev.scultech.machine.IchorGeodeBlockEntity;
import dev.scultech.machine.MachineBlockEntity;
import dev.scultech.machine.Machines;
import dev.scultech.machine.SymbioteGeneratorBlockEntity;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Symbiote Generator and Ichor Crystallarium: every side, empty and at work, what grows and how, and both screens. */
public final class SculkMachines {
    private static final int Y = -60;
    private static final BlockPos EMPTY = new BlockPos(100, Y, 104), FED = new BlockPos(103, Y, 104), HUNGRY = new BlockPos(106, Y, 104), BARE = new BlockPos(100, Y, 114);

    private static void at(Script s, BlockPos pos, float yaw, float pitch, double distance) {
        double h = Math.cos(Math.toRadians(pitch)) * distance;
        s.command(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f", pos.getX() + 0.5 + Math.sin(Math.toRadians(yaw)) * h, pos.getY() + 0.5 + Math.sin(Math.toRadians(pitch)) * distance - 1.62,
                pos.getZ() + 0.5 - Math.cos(Math.toRadians(yaw)) * h)).firstPerson(yaw, pitch).ticks(4);
    }

    private static MachineBlockEntity machine(BlockPos pos) {
        return (MachineBlockEntity) Minecraft.getInstance().getSingleplayerServer().overworld().getBlockEntity(pos);
    }

    /** The crystals 0 to 7 stand side by side. */
    private static BlockPos geode(int i) {
        return new BlockPos(98 + i * 2, Y, 124);
    }

    private static ItemStack symbiote(int colour) {
        ItemStack stack = new ItemStack(Cradle.SYMBIOTE.get());
        stack.set(ModComponents.SYMBIOTE, new SymbioteData(new Genome(Strain.values()[0], 1, colour), 1_000));
        return stack;
    }

    private static void gem(IchorGeodeBlockEntity geode, int i) {
        var all = dev.scultech.machine.CrystalRecipe.all(Minecraft.getInstance().getSingleplayerServer().getRecipeManager().recipeMap());
        geode.items.set(IchorGeodeBlockEntity.GEM, ItemResource.of(all.get(i).value().result().create()), 1);
    }

    private static void around(Script s, BlockPos pos, String name) {
        int[] yaws = {0, 40, 90, 180, 140};
        for (int i = 0; i < yaws.length; i++) {
            at(s, pos, yaws[i], i % 4 == 0 ? 12 : 25, 1.8);
            s.shot(name + "_" + new String[] {"front", "corner", "side", "back", "back_corner"}[i]);
        }
        at(s, pos, 0, 65, 1.8);
        s.shot(name + "_top");
    }

    private static void open(Script s, BlockPos pos, String shot) {
        s.server("open " + shot, player -> player.openMenu(machine(pos)))
                .until(shot + " is open", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>).ticks(15).shot(shot);
    }

    private static void close(Script s) {
        s.run("close", mc -> mc.player.closeContainer()).ticks(3);
    }

    /** A place on the panel, in its own pixels. */
    private static void mouse(Minecraft mc, int x, int y) {
        var screen = (AbstractContainerScreen<?>) mc.gui.screen();
        double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
        for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), (screen.getLeftPos() + x) * scale + i, (screen.getTopPos() + y) * scale, 1, 0);
    }

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator").command("tp @s 103 -57 98").ticks(20).command("fill 90 -61 90 120 -61 130 smooth_stone").server("build", player -> {
                    var level = player.level();
                    for (BlockPos pos : new BlockPos[] {EMPTY, FED, HUNGRY}) level.setBlockAndUpdate(pos, Machines.SYMBIOTE_GENERATOR.get().defaultBlockState());
                    level.setBlockAndUpdate(BARE, Machines.ICHOR_GEODE.get().defaultBlockState());
                    for (int i = 0; i < 8; i++) level.setBlockAndUpdate(geode(i), Machines.ICHOR_GEODE.get().defaultBlockState());
                    machine(FED).items.set(0, ItemResource.of(symbiote(Genome.DEFAULT_COLOUR)), 1);
                    machine(HUNGRY).items.set(0, ItemResource.of(symbiote(0xE0403A)), 1);
                    ((SymbioteGeneratorBlockEntity) machine(FED)).ichor.set(Ichor.resource().toStack(6_000));
                    for (int i = 0; i < 8; i++) {
                        IchorGeodeBlockEntity geode = (IchorGeodeBlockEntity) machine(geode(i));
                        geode.ichor.set(Ichor.resource().toStack(1_000 * (i + 1)));
                        gem(geode, i);
                    }
                }).ticks(50);
        around(s, EMPTY, "generator_empty");
        around(s, FED, "generator_fed");
        at(s, FED, 0, 12, 1.4);
        s.film("generator_run", 4, 2);
        at(s, HUNGRY, 20, 15, 1.5);
        s.shot("generator_unfed");
        around(s, BARE, "geode_empty");
        // Growing: one crystal at five moments, then all of them grown.
        for (int part : new int[] {5, 25, 50, 75, 99}) {
            s.server("grow " + part, player -> player.level().getServer().getCommands().performPrefixedCommand(player.level().getServer().createCommandSourceStack(),
                    "data merge block 98 -60 124 {progress:" + part * 12 + "}")).ticks(3);
            at(s, geode(0), 20, 30, 1.6);
            s.shot(String.format("grow_%02d", part));
        }
        s.server("grown", player -> {
            for (int i = 0; i < 8; i++) player.level().getServer().getCommands().performPrefixedCommand(player.level().getServer().createCommandSourceStack(),
                    "data merge block " + (98 + i * 2) + " -60 124 {progress:" + ((IchorGeodeBlockEntity) machine(geode(i))).total() * 9 / 10 + "}");
        }).ticks(3);
        for (int i = 0; i < 8; i++) {
            at(s, geode(i), 20, 30, 1.6);
            s.shot("crystal_" + i);
        }
        at(s, new BlockPos(105, Y, 124), 0, 25, 7);
        s.shot("crystals");
        around(s, geode(6), "geode_working");
        s.hud(true).command("gamemode creative");
        at(s, FED, 0, 15, 3);
        open(s, EMPTY, "screen_generator_empty");
        close(s);
        open(s, HUNGRY, "screen_generator_unfed");
        close(s);
        s.server("use the energy", player -> machine(FED).energy.set(20_000));
        open(s, FED, "screen_generator_fed");
        s.run("point", mc -> mouse(mc, 158, 50)).ticks(5).shot("screen_generator_tip");
        close(s);
        at(s, BARE, 0, 15, 3);
        open(s, BARE, "screen_geode_empty");
        // six from the hotbar with one click: only one goes in
        s.server("six diamonds", player -> player.getInventory().setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 6))).ticks(3);
        for (int[] at : new int[][] {{16, 160}, {32, 49}}) {
            s.run("click", mc -> {
                mouse(mc, at[0], at[1]);
                var left = new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0);
                mc.mouseHandler.onButton(mc.getWindow().handle(), left, 1);
                mc.mouseHandler.onButton(mc.getWindow().handle(), left, 0);
            }).ticks(5);
        }
        s.shot("screen_geode_dry").server("one gem", player -> {
            if (machine(BARE).items.getAmountAsInt(0) != 1 || player.containerMenu.getCarried().getCount() != 5) throw new IllegalStateException("in the slot " + machine(BARE).items.getAmountAsInt(0) + ", in the hand " + player.containerMenu.getCarried());
        });
        close(s);
        at(s, geode(6), 0, 15, 3);
        open(s, geode(6), "screen_geode_working");
        close(s);
        s.server("items", player -> {
            player.getInventory().setItem(0, new ItemStack(Machines.SYMBIOTE_GENERATOR_ITEM.get()));
            player.getInventory().setItem(1, new ItemStack(Machines.ICHOR_GEODE_ITEM.get()));
        }).ticks(20).shot("items");
        // Pipes on every side that takes or gives something.
        s.hud(false).command("gamemode spectator").command("fill 104 -60 104 104 -60 104 scultech:fluid_pipe").command("setblock 103 -59 104 scultech:fluid_pipe").command("setblock 103 -60 105 scultech:flux_conduit")
                .command("setblock 99 -60 114 scultech:fluid_pipe").command("setblock 100 -60 115 scultech:item_pipe").ticks(10);
        at(s, FED, 140, 25, 2.5);
        s.shot("generator_pipes");
        at(s, BARE, 140, 25, 2.5);
        s.shot("geode_pipes");
        return s;
    }

    private SculkMachines() {}
}
