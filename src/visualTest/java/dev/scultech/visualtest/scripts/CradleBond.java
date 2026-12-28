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

/** What a player does through the screen of the cradle. */
public final class CradleBond {
    public static Script create() {
        Script script = new Script().hud(false);
        script.server("room", player -> Cradle.place(player, new BlockPos(0, Cradle.GROUND, 5), Direction.NORTH));
        Cradle.stand(script, 0.5, 3.5, 0, 10);
        Cradle.screen(script, "ready", 8_000, new Culture(3_000, Cradle.VIOLET, Set.of(Strain.STALKER)));
        script.run("bond", mc -> Cradle.click(mc, 100, 119)).ticks(5).shot("screen_question");

        // Everything through the screen, as a player would: bond, be refused at a second one, let go.
        script.orbit(65, 12, 4).ticks(2).run("yes", mc -> Cradle.click(mc, 93, 100)).film("bond", 9, 2);
        script.ticks(85).orbit(65, 12, 4).server("a second one", player -> {
            CradleBlockEntity cradle = (CradleBlockEntity) player.level().getBlockEntity(new BlockPos(0, Cradle.GROUND, 5));
            Cradle.insert(cradle, new Culture(Culture.GROWN, 0xFF8A1F, Set.of(Strain.REAVER)));
            player.openMenu(cradle);
        }).ticks(20).shot("screen_occupied").run("bond again", mc -> Cradle.click(mc, 100, 119)).ticks(3).run("yes", mc -> Cradle.click(mc, 93, 100)).film("refused", 6, 4);
        script.ticks(30).server("empty the glass", player -> {
            CradleBlockEntity cradle = (CradleBlockEntity) player.level().getBlockEntity(new BlockPos(0, Cradle.GROUND, 5));
            cradle.take(player, Strain.REAVER);
        }).server("call it back", dev.scultech.form.Forms::toggle).ticks(40).server("open", player -> player.openMenu((CradleBlockEntity) player.level().getBlockEntity(new BlockPos(0, Cradle.GROUND, 5))))
                .ticks(10).run("let go", mc -> Cradle.click(mc, 215, 119)).ticks(3).shot("screen_let_go").orbit(65, 12, 4).run("yes", mc -> Cradle.click(mc, 93, 100))
                .ticks(30).film("sever", 8, 10).ticks(10);
        script.server("open", player -> player.openMenu((CradleBlockEntity) player.level().getBlockEntity(new BlockPos(0, Cradle.GROUND, 5)))).ticks(15).shot("screen_returned")
                .run("close", mc -> mc.player.closeContainer());
        return script;
    }

    private CradleBond() {}
}
