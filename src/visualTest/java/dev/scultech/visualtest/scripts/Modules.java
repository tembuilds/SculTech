package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import dev.scultech.gantry.GantryMenu;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Modules put in by clicks of a real client, a leap in mid-air with the real keys, ore seen through rock. */
public final class Modules {
    private static final int SHIFT = 1;
    private static double ground, highest;

    public static Script create() {
        Script script = Gantry.begin(4).hud(true).server("items", player -> {
            Gantry.away(player, 4);
            for (SuitModule module : java.util.List.of(SuitModule.values()).subList(0, 10)) player.getInventory().add(new ItemStack(dev.scultech.gantry.Gantry.MODULES.get(module).get()));
        }).ticks(5).server("open", player -> player.openMenu(Gantry.pad(player)))
                .until("screen", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>).ticks(4).shot("parts")
                .run("modules", mc -> click(287, 27, 0)).ticks(3).shot("empty")
                .run("shift click", mc -> slot(47 - 9, SHIFT)).ticks(4).run("pick up", mc -> slot(47 - 9 + 4, 0)).ticks(3).run("put in", mc -> slot(47 + 1, 0)).ticks(3)
                .run("pick up", mc -> slot(11, 0)).ticks(3).run("put in", mc -> slot(47 + 2, 0)).film("flash", 8, 1).check("everybody is told", () -> ((dev.scultech.gantry.GantryPadBlockEntity) Minecraft.getInstance().level.getBlockEntity(Gantry.at())).fitted != null)
                .ticks(16).shot("full")
                .server("installed", player -> require(dev.scultech.gantry.Gantry.data(Gantry.pad(player).suit()).modules().size() == 3, "modules: " + dev.scultech.gantry.Gantry.data(Gantry.pad(player).suit())))
                .run("take out", mc -> slot(47, SHIFT)).ticks(4).shot("two_left").run("paint", mc -> {
                    click(259, 27, 0);
                    click(259, 27, 0);
                }).ticks(3).shot("picker").run("close", mc -> mc.player.closeContainer()).ticks(3);
        script.server("wear", player -> {
            ItemStack suit = Gantry.pad(player).suit();
            suit.set(dev.scultech.registry.ModComponents.SUIT, dev.scultech.gantry.Gantry.data(suit).withModules(java.util.List.of(SuitModule.LEAP_JETS, SuitModule.ORE_SCANNER, SuitModule.RESERVE_CELL)).withEnergy(290_000));
            Gantry.pad(player).release(player);
            Forms.clear(player);
            ModAttachments.setWardrobe(player, new dev.scultech.form.Wardrobe(suit, java.util.List.of()));
            ModAttachments.setForm(player, ModAttachments.form(player).withSuit(suit, true));
            Forms.wear(player, FormType.RIVET);
            Gantry.stand(player, 0, 12);
        }).firstPerson(0, 30).ticks(10).shot("worn");
        script.run("ground", mc -> ground = highest = mc.player.getY()).hold("key.scultech.move").ticks(17).release("key.scultech.move").ticks(9).hold("key.scultech.move").ticks(6).release("key.scultech.move");
        for (int i = 0; i < 14; i++) script.run("height", mc -> highest = Math.max(highest, mc.player.getY())).ticks(1);
        script.check("leapt twice", () -> highest - ground > 7.5).ticks(40);
        script.server("ores", player -> {
            BlockPos at = player.blockPosition();
            for (int x = -5; x <= 5; x++) for (int z = 4; z <= 9; z++) for (int y = 0; y <= 5; y++) player.level().setBlockAndUpdate(at.offset(x, y, z), Blocks.STONE.defaultBlockState());
            for (int i = 0; i < 6; i++) player.level().setBlockAndUpdate(at.offset(-4 + i * 3 / 2, i % 4, 6 + i % 3), Blocks.DIAMOND_ORE.defaultBlockState());
        }).firstPerson(0, 0).ticks(10).hold("key.sneak").ticks(3).tap("key.scultech.strike").ticks(10).shot("ore_sight").release("key.sneak").ticks(5);
        return script;
    }

    /** At a point of the pad's screen. */
    private static void click(int x, int y, int modifiers) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) Minecraft.getInstance().gui.screen();
        MouseButtonEvent event = new MouseButtonEvent((screen.width - GantryMenu.WIDTH) / 2 + x, (screen.height - GantryMenu.HEIGHT) / 2 + y, new MouseButtonInfo(1, modifiers));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }

    private static void slot(int index, int modifiers) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gameMode.handleContainerInput(minecraft.player.containerMenu.containerId, index, 0, modifiers == SHIFT ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP, minecraft.player);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private Modules() {}
}
