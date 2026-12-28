package dev.scultech.visualtest.scripts;

import dev.scultech.form.Forms;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModComponents;
import dev.scultech.silt.FabricatorBlock;
import dev.scultech.silt.FabricatorBlockEntity;
import dev.scultech.silt.FabricatorBlockEntity.Part;
import dev.scultech.silt.FabricatorMenu;
import dev.scultech.silt.Silt;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** The nanobot fabricator: the table itself, all of its screen, and modules that go into an implant and into a player. */
public final class Fabricator {
    private static BlockPos at;

    /** The table three blocks north of the player, its head to the north. */
    static Script begin() {
        return new Script().hud(false).look(180, 20).server("build", Fabricator::build).ticks(4);
    }

    static void build(ServerPlayer player) {
        at = player.blockPosition().north(3);
        BlockState foot = Silt.FABRICATOR.get().defaultBlockState().setValue(FabricatorBlock.FACING, Direction.NORTH);
        player.level().setBlock(at, foot, 2 | 16);
        player.level().setBlock(at.north(), foot.setValue(FabricatorBlock.PART, BedPart.HEAD), 2 | 16);
    }

    static FabricatorBlockEntity table(ServerPlayer player) {
        return (FabricatorBlockEntity) player.level().getBlockEntity(at);
    }

    static void stock(ServerPlayer player) {
        for (Part part : Part.values()) table(player).items.set(part.ordinal(), ItemResource.of(part.item()), part.count);
        table(player).energy.set(FabricatorBlockEntity.CAPACITY);
    }

    /** Beside the middle of the table: x to the east, z to the south. */
    static void stand(ServerPlayer player, double x, double z) {
        player.teleportTo(at.getX() + 0.5 + x, at.getY(), at.getZ() + z);
    }

    static ItemStack implant(int energy, SuitModule... modules) {
        ItemStack implant = new ItemStack(Silt.IMPLANT.get());
        implant.set(ModComponents.SUIT, dev.scultech.gantry.Gantry.data(implant).withSections(0).withModules(List.of(modules)).withEnergy(energy));
        return implant;
    }

    public static Script create() {
        Script script = begin().server("side", player -> stand(player, 2.2, 1.6)).firstPerson(125, 30).ticks(8).shot("table_empty")
                .server("stock", Fabricator::stock).ticks(8).shot("table_full").server("other side", player -> stand(player, -1.9, -1.9)).firstPerson(-45, 28).ticks(8).shot("table_head")
                .server("above", player -> stand(player, 0, 2.6)).firstPerson(180, 35).ticks(8).shot("table_foot");
        script.hud(true).server("open", player -> player.openMenu(table(player))).until("screen", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>).ticks(4).shot("screen_new")
                .server("little", player -> {
                    table(player).energy.set(1_300_000);
                    table(player).items.set(Part.CANISTER.ordinal(), ItemResource.of(Silt.CANISTER.get()), 2);
                    table(player).items.set(Part.CORE.ordinal(), ItemResource.EMPTY, 0);
                }).ticks(4).shot("screen_missing")
                .server("implant", player -> {
                    table(player).energy.set(FabricatorBlockEntity.CAPACITY);
                    table(player).items.set(FabricatorBlockEntity.IMPLANT, ItemResource.of(implant(3_000_000, SuitModule.FOCUS_LENS, SuitModule.GYRO_FRAME)), 1);
                    for (SuitModule module : List.of(SuitModule.SHOCK_PLATING, SuitModule.RESERVE_CELL, SuitModule.SEALED_HELMET, SuitModule.SERVO_BOOSTERS, SuitModule.OVERDRIVE_THRUSTERS, SuitModule.LONG_ARM)) {
                        player.getInventory().add(new ItemStack(dev.scultech.gantry.Gantry.MODULES.get(module).get()));
                    }
                }).ticks(5).shot("screen_implant").run("paint", mc -> click(259, 27)).ticks(3).run("pick", mc -> click(270, 90)).ticks(4).shot("screen_paint")
                .run("modules", mc -> click(287, 27)).ticks(3).run("in", mc -> shift(6 + 27)).film("screen_drink", 8, 2);
        for (int i = 1; i < 5; i++) {
            int slot = i;
            script.run("in", mc -> shift(6 + 27 + slot)).ticks(3);
        }
        script.ticks(20).shot("screen_seven").server("all in", player -> require(dev.scultech.gantry.Gantry.data(table(player).implant()).modules().size() == 7, "modules: " + table(player).implant()))
                .run("close", mc -> mc.player.closeContainer()).ticks(3).hud(false);
        // Into the implant in the table, then into the one in the player.
        script.server("side", player -> stand(player, 2.4, 1.4)).firstPerson(118, 12).ticks(60).server("fit", player -> table(player).fitted(player, SuitModule.RESERVE_CELL)).ticks(2).film("fit_table", 20, 3);
        script.server("host", player -> {
            table(player).items.set(FabricatorBlockEntity.IMPLANT, ItemResource.EMPTY, 0);
            Forms.clear(player);
            Forms.host(player, FormType.SILT, 0);
        }).ticks(5).orbit(150, 14, 4).ticks(5).server("fit", player -> table(player).fitted(player, SuitModule.GYRO_FRAME)).ticks(2).film("fit_player", 20, 3);
        return script.hud(true).server("open", player -> player.openMenu(table(player))).until("screen", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>).ticks(4).shot("screen_yours")
                .run("close", mc -> mc.player.closeContainer()).ticks(3);
    }

    private static void click(int x, int y) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) Minecraft.getInstance().gui.screen();
        MouseButtonEvent event = new MouseButtonEvent((screen.width - FabricatorMenu.WIDTH) / 2 + x, (screen.height - FabricatorMenu.HEIGHT) / 2 + y, new MouseButtonInfo(1, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }

    private static void shift(int index) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gameMode.handleContainerInput(minecraft.player.containerMenu.containerId, index, 0, ContainerInput.QUICK_MOVE, minecraft.player);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private Fabricator() {}
}
