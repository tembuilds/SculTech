package dev.scultech.visualtest.scripts;

import dev.scultech.cradle.CradleBlock;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.cradle.Culture;
import dev.scultech.form.Genome;
import dev.scultech.form.Strain;
import dev.scultech.visualtest.Script;
import dev.scultech.form.SymbioteData;
import dev.scultech.registry.ModComponents;
import dev.scultech.research.Researcher;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** The screen of the cradle in its main states. */
public final class CradleScreens {
    public static Script create() {
        Script script = new Script().hud(false);
        script.server("room", player -> Cradle.place(player, new BlockPos(0, Cradle.GROUND, 5), Direction.NORTH));
        // The screen. Always the cradle right in front.
        Cradle.stand(script, 0.5, 3.5, 0, 10);
        Cradle.screen(script, "empty", 0, null);
        Cradle.screen(script, "growing", 2_400, new Culture(1_700, Genome.DEFAULT_COLOUR, Set.of()));
        Cradle.screen(script, "asleep", 5_600, new Culture(3_000, Genome.DEFAULT_COLOUR, Set.of()));
        script.server("sample", player -> ((CradleBlockEntity) player.level().getBlockEntity(new BlockPos(0, Cradle.GROUND, 5))).insertSample(Researcher.sample(Strain.STALKER))).film("reveal", 14, 3).ticks(5).shot("screen_sample")
                .run("close", mc -> mc.player.closeContainer()).ticks(5).server("open", player -> player.openMenu((CradleBlockEntity) player.level().getBlockEntity(new BlockPos(0, Cradle.GROUND, 5))))
                .film("opened_with_sample", 3, 2)
                .server("no sample", player -> player.containerMenu.quickMoveStack(player, dev.scultech.cradle.CradleMenu.SAMPLE)).film("fade", 6, 3).ticks(5).shot("screen_faded");
        Cradle.screen(script, "both_awake", 8_000, new Culture(3_000, Cradle.VIOLET, Set.of(Strain.REAVER, Strain.STALKER)));
        script.run("choose the other", mc -> Cradle.click(mc, 200, 60)).ticks(50).shot("screen_chosen");
        // A culture asks first, a symbiote comes at once.
        over(script, 53, 60).ticks(3).shot("tank_culture").run("click", mc -> Cradle.click(mc, 53, 60)).ticks(3).shot("tank_question").run("yes", mc -> Cradle.click(mc, 93, 100)).ticks(10).shot("tank_empty")
                .check("one symbiote", () -> held() == 1);
        script.server("back in", player -> {
            ItemStack stack = player.getInventory().getItem(slot(player.getInventory()));
            ((CradleBlockEntity) player.level().getBlockEntity(new BlockPos(0, Cradle.GROUND, 5))).insert(stack);
        }).ticks(20).check("in the tank", () -> held() == 0);
        over(script, 53, 60).ticks(3).shot("tank_symbiote").run("click", mc -> Cradle.click(mc, 53, 60)).ticks(5).check("taken with one click", () -> held() == 1).shot("tank_taken");

        return script;
    }

    private static int slot(net.minecraft.world.entity.player.Inventory inventory) {
        for (int i = 0; i < 36; i++) if (inventory.getItem(i).is(dev.scultech.cradle.Cradle.SYMBIOTE)) return i;
        return -1;
    }

    private static int held() {
        return slot(Minecraft.getInstance().player.getInventory()) < 0 ? 0 : 1;
    }

    private static Script over(Script script, int x, int y) {
        return script.run("mouse", mc -> {
            double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
            var screen = mc.gui.screen();
            for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), ((screen.width - 248) / 2.0 + x) * scale + i, ((screen.height - 223) / 2.0 + y) * scale, 1, 0);
        });
    }

    private CradleScreens() {}
}
