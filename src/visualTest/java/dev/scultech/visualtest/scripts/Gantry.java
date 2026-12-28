package dev.scultech.visualtest.scripts;

import dev.scultech.form.Forms;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitData;
import dev.scultech.gantry.GantryArmBlock;
import dev.scultech.gantry.GantryPadBlock;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Photos of the machine and the whole scene: front, side, first person. */
public final class Gantry {
    private static BlockPos at;

    static Script begin() {
        return begin(4);
    }

    static BlockPos at() {
        return at;
    }

    static Script begin(int sections) {
        return new Script().hud(false).look(0, 0).server("build", player -> build(player, sections)).ticks(4); // before the pad takes hold of whoever stands on it
    }

    /** Pad under the player, front to the south, two arms, a suit with this many sections. */
    static void build(ServerPlayer player, int sections) {
        at = player.blockPosition();
        var level = player.level();
        BlockState pad = dev.scultech.gantry.Gantry.PAD.get().defaultBlockState().setValue(GantryPadBlock.FACING, Direction.SOUTH);
        level.setBlockAndUpdate(at, pad);
        for (boolean left : new boolean[] {true, false}) arm(player, left);
        pad(player).energy.set(GantryPadBlockEntity.CAPACITY);
        pad(player).dock(item(sections));
        player.teleportTo(at.getX() + 0.5, at.getY() + 0.25, at.getZ() + 0.5);
    }

    static void arm(ServerPlayer player, boolean left) {
        var level = player.level();
        BlockPos pos = GantryPadBlock.armPos(at, level.getBlockState(at), left);
        BlockState arm = dev.scultech.gantry.Gantry.ARM.get().defaultBlockState().setValue(GantryArmBlock.FACING, left ? Direction.WEST : Direction.EAST);
        for (int part = 0; part < 3; part++) level.setBlock(pos.above(part), arm.setValue(GantryArmBlock.PART, part), 18);
    }

    static GantryPadBlockEntity pad(ServerPlayer player) {
        return (GantryPadBlockEntity) player.level().getBlockEntity(at);
    }

    static ItemStack item(int sections) {
        ItemStack suit = new ItemStack(dev.scultech.gantry.Gantry.RIVET_SUIT.get());
        suit.set(ModComponents.SUIT, SuitData.CORE.withSections(sections).withEnergy(sections == 4 ? FormType.RIVET.capacity : 0));
        return suit;
    }

    /** Off the pad, at the start of a script. On a busy computer it may have begun to dress the player by now: then the suit goes back on the hooks. */
    static void away(ServerPlayer player, double z) {
        stand(player, 0, z);
        if (!pad(player).suit().isEmpty()) return;
        Forms.clear(player);
        player.getInventory().clearContent();
        if (!pad(player).dock(item(4))) throw new IllegalStateException("no suit on the pad");
    }

    static void stand(ServerPlayer player, double x, double z) {
        player.teleportTo(at.getX() + 0.5 + x, at.getY(), at.getZ() + 0.5 + z);
    }

    /** Whole scene: in front of the machine. */
    public static Script create() {
        return begin().server("step on", player -> stand(player, 0, 0)).orbit(180, 8, 3.4F).ticks(20).shot("before")
                .server("toggle", Forms::toggle).ticks(1).film("dress", 41, 3);
    }
}
