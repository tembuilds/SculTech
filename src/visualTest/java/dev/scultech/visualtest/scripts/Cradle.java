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

/** All stages of the culture, close up and from both sides, and the items. The screen: CradleScreens. */
public final class Cradle {
    static final int GROUND = -60;
    static final int VIOLET = 0xA65CF0;

    public static Script create() {
        Script script = new Script().hud(false);
        script.server("five stages in a row", player -> {
            for (int i = 0; i < 5; i++) {
                CradleBlockEntity cradle = place(player, new BlockPos(4 - i * 2, GROUND, 5), Direction.NORTH);
                cradle.fill(400 + i * 1_900);
                insert(cradle, new Culture(i == 4 ? Culture.GROWN : i * Culture.PER_STAGE + 40, Genome.DEFAULT_COLOUR, Set.of()));
            }
        });
        stand(script, 0.5, -1.5, 0, 8).ticks(50).shot("row_front");
        stand(script, 0.5, 11.5, 180, 8).ticks(20).shot("row_back");
        stand(script, 2.5, 2.9, 45, 20).ticks(20).shot("near_a");
        stand(script, -3.0, 3.1, 15, 15).ticks(30).shot("near_grown");
        stand(script, -3.5, 3.8, 0, 5).ticks(30).shot("close_grown");
        stand(script, -1.5, 3.8, 0, 15).ticks(30).shot("close_third");

        stand(script, -3.5, 3.6, 0, 5).ticks(25).orbit(60, 12, 3).ticks(5).shot("person_close");

        // Items: names, tooltips and tints, in an ordinary chest with the mouse resting on the lowest row.
        script.orbit(40, 20, 3).command("give @s dirt").command("clear @s");
        chest(script, "all", () -> ItemStack.EMPTY); // the first one opens before the mouse has a place
        chest(script, "symbiote", () -> symbiote(Strain.REAVER, 0xFF8A1F));
        chest(script, "spore", () -> spore(new Culture(1_700, VIOLET, Set.of(Strain.STALKER))));
        chest(script, "probe", () -> new ItemStack(dev.scultech.cradle.Cradle.BIOPSY_PROBE.get()));
        chest(script, "cradle", () -> new ItemStack(dev.scultech.cradle.Cradle.INCUBATION_CRADLE.get()));
        script.run("close", mc -> mc.player.closeContainer()).hud(true).command("tp @s 0.5 " + GROUND + " -8").firstPerson(180, 5)
                .server("cradle in hand", player -> player.getInventory().setItem(0, new ItemStack(dev.scultech.cradle.Cradle.INCUBATION_CRADLE.get()))).ticks(20).shot("item_in_hand")
                .orbit(180, 5, 3).ticks(3).shot("item_carried");
        return script;
    }

    /** The screen of a cradle with a strain to choose. */
    static void at(Script script) {
        screen(script, "clicks", 3_000, new Culture(3_000, VIOLET, Set.of()));
    }

    static void screen(Script script, String name, int ichor, Culture culture) {
        script.server("cradle " + name, player -> {
            BlockPos pos = new BlockPos(0, GROUND, 5);
            player.level().removeBlock(pos.above(), false);
            player.level().removeBlock(pos, false);
            CradleBlockEntity cradle = place(player, pos, Direction.NORTH);
            cradle.fill(ichor);
            if (culture != null) insert(cradle, culture);
            player.openMenu(cradle);
        });
        script.ticks(45).shot("screen_" + name);
    }

    static void chest(Script script, String name, Supplier<ItemStack> item) {
        script.server("chest " + name, player -> {
            SimpleContainer chest = new SimpleContainer(54);
            for (int i = 0; i < 4; i++) {
                chest.setItem(10 + i, symbiote(Strain.values()[i % 2], Culture.glow(DyeColor.byId(i * 3))));
                chest.setItem(19 + i, spore(new Culture(i * 750, Culture.glow(DyeColor.byId(i * 4 + 1)), Set.of())));
            }
            chest.setItem(15, new ItemStack(dev.scultech.cradle.Cradle.BIOPSY_PROBE.get()));
            chest.setItem(24, new ItemStack(dev.scultech.cradle.Cradle.INCUBATION_CRADLE.get()));
            chest.setItem(49, item.get());
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.sixRows(id, inventory, chest), Component.literal("Items")));
        }).ticks(10).shot("item_" + name);
    }

    static ItemStack symbiote(Strain strain, int colour) {
        ItemStack stack = new ItemStack(dev.scultech.cradle.Cradle.SYMBIOTE.get());
        stack.set(ModComponents.SYMBIOTE, new SymbioteData(new Genome(strain, 1, colour), 1_000));
        return stack;
    }

    private static ItemStack spore(Culture culture) {
        ItemStack spore = new ItemStack(dev.scultech.cradle.Cradle.SYMBIOTE_SPORE.get());
        spore.set(dev.scultech.cradle.Cradle.CULTURE, culture);
        return spore;
    }

    /** At a place in the picture of the screen. */
    static void click(Minecraft mc, int x, int y) {
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) throw new IllegalStateException("no screen");
        double left = (screen.width - 248) / 2.0 + x, top = (screen.height - 223) / 2.0 + y;
        screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(left, top, new net.minecraft.client.input.MouseButtonInfo(1, 0)), false);
    }

    static Script stand(Script script, double x, double z, float yaw, float pitch) {
        return script.command("tp @s " + x + " " + GROUND + " " + z).firstPerson(yaw, pitch);
    }

    static CradleBlockEntity place(ServerPlayer player, BlockPos pos, Direction facing) {
        BlockState state = dev.scultech.cradle.Cradle.INCUBATION_CRADLE.get().defaultBlockState().setValue(CradleBlock.FACING, facing);
        player.level().setBlock(pos, state, 2 | 16);
        player.level().setBlock(pos.above(), state.setValue(CradleBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        return (CradleBlockEntity) player.level().getBlockEntity(pos);
    }

    static void insert(CradleBlockEntity cradle, Culture culture) {
        cradle.insert(spore(culture));
    }

    private Cradle() {}
}
