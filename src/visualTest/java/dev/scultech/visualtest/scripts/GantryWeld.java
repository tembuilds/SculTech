package dev.scultech.visualtest.scripts;

import dev.scultech.gantry.GantryPadBlock;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.machine.Machines;
import dev.scultech.visualtest.Script;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** From nothing to a finished suit, with the screen, the marks for missing arms and the item icons. */
public final class GantryWeld {
    private static void supply(ServerPlayer player, net.minecraft.world.item.Item item, int count) {
        try (Transaction transaction = Transaction.openRoot()) {
            Gantry.pad(player).supply.insert(ItemResource.of(item), count, transaction);
            transaction.commit();
        }
    }

    public static Script create() {
        Script script = Gantry.begin(0).server("no arms", player -> {
            for (boolean left : new boolean[] {true, false}) {
                player.level().destroyBlock(GantryPadBlock.armPos(Gantry.at(), player.level().getBlockState(Gantry.at()), left), false);
            }
            Gantry.stand(player, 0, 3.6);
        }).firstPerson(180, 8).ticks(30).shot("marks").server("screen", player -> player.openMenu(Gantry.pad(player))).ticks(5).shot("screen_no_arms")
                .run("close", mc -> mc.player.closeContainer()).ticks(3)
                .server("arms", player -> {
                    Gantry.arm(player, true);
                    Gantry.arm(player, false);
                    Gantry.pad(player).energy.set(140_000);
                    supply(player, Machines.IRON_PLATE.get(), 30);
                    supply(player, Machines.SERVO.get(), 10);
                    supply(player, Items.GLASS_PANE, 1);
                    for (int sections = 0; sections <= 4; sections++) player.getInventory().setItem(sections, Gantry.item(sections));
                    player.getInventory().setItem(5, new ItemStack(dev.scultech.gantry.Gantry.PAD_ITEM.get()));
                    player.getInventory().setItem(6, new ItemStack(dev.scultech.gantry.Gantry.ARM_ITEM.get()));
                }).firstPerson(180, 4).film("weld", 48, 5).server("screen", player -> player.openMenu(Gantry.pad(player))).ticks(5).shot("screen_welding")
                .run("close", mc -> mc.player.closeContainer()).film("later", 58, 10)
                .server("screen", player -> player.openMenu(Gantry.pad(player))).ticks(5).shot("screen_done");
        return script;
    }
}
