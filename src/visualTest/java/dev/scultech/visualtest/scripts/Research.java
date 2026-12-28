package dev.scultech.visualtest.scripts;

import dev.scultech.form.Strain;
import dev.scultech.research.Boards;
import dev.scultech.research.Dish;
import dev.scultech.research.Law;
import dev.scultech.research.Researcher;
import dev.scultech.research.ResearcherBlock;
import dev.scultech.research.ResearcherBlockEntity;
import dev.scultech.research.ResearcherMenu;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/** The sculk researcher from outside, and one dish from the choice of the strand to the sample, played with the mouse. */
public final class Research {
    private static final BlockPos AT = new BlockPos(0, -60, 5), BARE = new BlockPos(2, -60, 5);

    public static Script create() {
        Script script = new Script().hud(false);
        script.server("two of them", player -> {
            for (BlockPos pos : new BlockPos[] {AT, BARE}) player.level().setBlock(pos, Researcher.BLOCK.get().defaultBlockState().setValue(ResearcherBlock.FACING, Direction.NORTH), 3);
        }).command("tp @s 1.5 -60 2.8").firstPerson(0, 25).ticks(20).shot("empty");
        open(script).ticks(8).shot("screen_empty").run("close", mc -> mc.player.closeContainer());
        script.server("vial", player -> researcher(player).insert(new ItemStack(Researcher.GENE_VIAL.get()))).ticks(10).shot("lit");
        open(script).ticks(8);
        for (Strain strain : Strain.values()) for (int turn = 0; turn < 3; turn++) script.run("wheel", mc -> mc.gui.screen().mouseScrolled((mc.gui.screen().width - 300) / 2.0 + 40, (mc.gui.screen().height - 232) / 2.0 + 60, 0, strain.ordinal() > 2 ? -1 : 1)).ticks(turn < 2 ? 1 : 8).run("look", mc -> click(mc, 40, 49 + strain.ordinal() * 18 - (strain.ordinal() > 2 ? Strain.values().length * 18 - 66 : 0), 1)).ticks(15).shot("browse_" + strain.getSerializedName());
        for (int i = 0; i < 3; i++) script.run("wheel back", mc -> mc.gui.screen().mouseScrolled((mc.gui.screen().width - 300) / 2.0 + 40, (mc.gui.screen().height - 232) / 2.0 + 60, 0, 1)).ticks(2);
        script.run("reaver", mc -> click(mc, 40, 49, 1)).ticks(4).run("start", mc -> click(mc, 40, 124, 1)).ticks(8).shot("screen_brief").check("begun", () -> menu().research() != null).run("got it", mc -> click(mc, 191, 120, 1)).ticks(5).shot("screen_begun").check("told once", () -> Researcher.briefed(Minecraft.getInstance().player));
        script.ticks(1);
        script.run("pulse", mc -> click(mc, 250, 84, 1)).film("pulse", 5, 6).ticks(60).shot("screen_failed");
        script.command("gamemode survival").command("xp set @s 3 levels").ticks(5).run("hint", mc -> click(mc, 250, 122, 1)).ticks(8).shot("screen_hint")
                .check("one step shown", () -> !menu().research().hints().equals(Dish.BARE) && Minecraft.getInstance().player.experienceLevel == 1)
                .run("hint", mc -> click(mc, 250, 122, 1)).ticks(8).shot("screen_poor").check("too poor for another", () -> Minecraft.getInstance().player.experienceLevel == 1)
                .run("close", mc -> mc.player.closeContainer()).ticks(3);
        open(script).ticks(8).check("still shown", () -> !menu().research().hints().equals(Dish.BARE)).command("gamemode creative");
        for (Strain strain : Strain.values()) both(script, strain);
        script.run("look again", mc -> click(mc, 40, 49, 1)).ticks(8).shot("browse_researched");
        return script.server("items", player -> {
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(Researcher.ITEM.get()));
            player.getInventory().add(new ItemStack(Researcher.GENE_VIAL.get()));
            for (Strain strain : Strain.values()) player.getInventory().add(Researcher.sample(strain));
        }).ticks(5).shot("items").run("close", mc -> mc.player.closeContainer()).hud(true).ticks(5).shot("hotbar");
    }

    /** A known dish, solved through the screen: every organ with a click. */
    private static void both(Script script, Strain strain) {
        Boards.Board board = Boards.all().stream().filter(b -> b.dish().law() == Law.of(strain)).findFirst().orElseThrow();
        String name = strain.getSerializedName();
        script.server("dish " + name, player -> {
            ItemStack vial = new ItemStack(Researcher.GENE_VIAL.get());
            vial.set(Researcher.RESEARCH, new dev.scultech.research.Research(strain, board.dish(), Dish.BARE, Dish.BARE));
            researcher(player).preRemoveSideEffects(AT, researcher(player).getBlockState());
            researcher(player).insert(vial);
        }).ticks(8).shot(name + "_dish");
        for (int i = 0; i < Dish.CELLS; i++) {
            int organ = Dish.organ(board.solution(), i), cell = i;
            if (organ == Dish.NONE) continue;
            script.run("hold", mc -> hold(mc, organ)).run("place", mc -> click(mc, 102 + cell % 7 * 16, 28 + cell / 7 * 16, 1)).ticks(3);
        }
        script.check(name + " as planned", () -> menu().research().layout().equals(board.solution())).shot(name + "_ready").run("pulse", mc -> click(mc, 250, 84, 1)).ticks(10).shot(name + "_growing")
                .until(name + " solved", 200, () -> menu().vial().is(Researcher.DNA_SAMPLE)).ticks(80).shot(name + "_after");
    }

    private static int held = Dish.BONE, facing;

    /** Clicking the throat again turns it. */
    private static void hold(Minecraft mc, int organ) {
        int kind = Math.min(organ, Dish.THROAT);
        do {
            if (kind == held && kind == Dish.THROAT) facing = (facing + 1) % 4;
            held = kind;
            click(mc, 40, 65 + (kind - 1) * 22, 1);
        } while (kind == Dish.THROAT && facing != organ - Dish.THROAT);
    }

    private static Script open(Script script) {
        return script.server("open", player -> player.openMenu(researcher(player)));
    }

    private static ResearcherBlockEntity researcher(net.minecraft.server.level.ServerPlayer player) {
        return (ResearcherBlockEntity) player.level().getBlockEntity(AT);
    }

    private static ResearcherMenu menu() {
        return (ResearcherMenu) Minecraft.getInstance().player.containerMenu;
    }

    private static void click(Minecraft mc, int x, int y, int button) {
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) throw new IllegalStateException("no screen");
        double left = (screen.width - 300) / 2.0 + x, top = (screen.height - 232) / 2.0 + y;
        screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(left, top, new net.minecraft.client.input.MouseButtonInfo(button, 0)), false);
    }

    private Research() {}
}
