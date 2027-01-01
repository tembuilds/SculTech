package dev.scultech.visualtest.scripts;

import com.mojang.blaze3d.platform.InputConstants;
import dev.scultech.ModConfig;
import dev.scultech.form.Host;
import dev.scultech.fusion.Balance;
import dev.scultech.fusion.Chamber;
import dev.scultech.fusion.ChamberShape;
import dev.scultech.fusion.ChamberShape.Cell;
import dev.scultech.fusion.HeartBlock;
import dev.scultech.fusion.HeartBlockEntity;
import dev.scultech.fusion.HeartBlockEntity.Ingredient;
import dev.scultech.fusion.HeartMenu;
import dev.scultech.logistics.Ichor;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The fusion chamber: outline, all blocks, the screen, a whole fusion with both valves, going in and coming out. */
public final class FusionChamber {
    private static BlockPos at;

    /** The heart five blocks north of the player, open to the south, where they stand. */
    static void heart(ServerPlayer player) {
        at = player.blockPosition().north(5);
        player.level().setBlock(at, Chamber.HEART.get().defaultBlockState().setValue(HeartBlock.FACING, Direction.SOUTH), 3);
    }

    static void build(ServerPlayer player, int blocks) {
        for (Cell cell : ChamberShape.CELLS.subList(0, blocks)) player.level().setBlock(cell.at(at, Direction.SOUTH), cell.part().block().defaultBlockState(), 3);
    }

    static HeartBlockEntity table(ServerPlayer player) {
        return (HeartBlockEntity) player.level().getBlockEntity(at);
    }

    static void stock(ServerPlayer player) {
        HeartBlockEntity heart = table(player);
        for (Ingredient each : Ingredient.values()) heart.items.set(each.ordinal(), ItemResource.of(each.example()), each.count);
        heart.energy.set(HeartBlockEntity.CAPACITY);
        try (Transaction transaction = Transaction.openRoot()) {
            heart.ichor.insert(Ichor.resource(), 16_000, transaction);
            transaction.commit();
        }
    }

    /** From the heart: x to the east, z to the south. */
    static void stand(ServerPlayer player, double x, double z) {
        player.teleportTo(at.getX() + 0.5 + x, at.getY() + (Math.abs(x) < 3 && Math.abs(z) < 2 ? 1 : 0), at.getZ() + 0.5 + z);
    }

    static Script open(Script script) {
        return script.server("open", player -> player.openMenu(table(player))).until("screen", 40, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>).ticks(4);
    }

    static HeartMenu menu() {
        return (HeartMenu) Minecraft.getInstance().player.containerMenu;
    }

    static void press(int button) {
        Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu().containerId, button);
    }

    /** Somebody who looks at the needles. */
    static void balance(boolean sculk) {
        if (!menu().fuses()) return;
        float mine = Math.max(0.05F, menu().pressure(sculk)), other = Math.max(0.05F, menu().pressure(!sculk));
        press(HeartMenu.VALVES + (sculk ? Balance.OPEN + 1 : 0) + Math.round(100 * Math.min(mine, other) / mine));
    }

    private static void work(Script script, int times) {
        for (int i = 0; i < times; i++) script.run("valves", mc -> {
            balance(false);
            balance(true);
        }).ticks(3);
    }

    private static void key(int key) {
        Minecraft.getInstance().gui.screen().keyPressed(new KeyEvent(key, 0, 0, false));
    }

    /** The screen is not in the way, but still open for the server. */
    private static void look(Script script, String name) {
        script.run("aside", mc -> mc.gui.setScreen(null)).ticks(2).shot(name);
    }

    public static Script create() {
        Script script = new Script().hud(false).look(180, 10).server("heart", FusionChamber::heart).ticks(6).firstPerson(180, 0).ticks(4).shot("outline")
                .server("half", player -> {
                    build(player, 16);
                    player.level().setBlock(at.above(4), Blocks.STONE.defaultBlockState(), 3);
                }).ticks(8).shot("outline_half");
        open(script.hud(true)).shot("screen_missing").run("close", mc -> mc.player.closeContainer()).ticks(3);
        script.hud(false).server("whole", player -> build(player, 25)).ticks(12).shot("whole").server("side", player -> stand(player, 3.4, 3.4)).firstPerson(135, 2).ticks(8).shot("whole_side")
                .server("behind", player -> stand(player, -1, -4.6)).firstPerson(-10, 4).ticks(8).shot("whole_behind").server("front", player -> stand(player, 0, 4.2)).firstPerson(180, 2).ticks(5);
        open(script.hud(true)).shot("screen_empty").server("stock", player -> {
            stock(player);
            ModConfig.SYNCED.fusionSeconds.set(16);
        }).ticks(6).shot("screen_ready").run("fuse", mc -> press(HeartMenu.FUSE)).ticks(4).run("keys", mc -> {
            for (int i = 0; i < 10; i++) {
                key(InputConstants.KEY_W);
                if (i < 7) key(InputConstants.KEY_UP);
            }
        }).ticks(6).check("the keys turn the valves", () -> menu().valve(false) == 40 && menu().valve(true) == 28).shot("valves_low");
        work(script, 25);
        script.shot("valves_good").run("bad", mc -> {
            press(HeartMenu.VALVES + 100);
            press(HeartMenu.VALVES + Balance.OPEN + 1 + 30);
        }).ticks(20).shot("valves_bad");
        work(script, 4);
        // The same from outside: the menu stays, only the screen is put away.
        script.hud(false);
        look(script, "fusing_early");
        work(script, 30);
        script.shot("fusing_half").run("bad", mc -> press(HeartMenu.VALVES + 15)).ticks(12).film("fusing_bad", 3, 3);
        work(script, 48);
        script.shot("fusing_late");
        for (int i = 0; i < 25; i++) script.run("valves", mc -> {
            balance(false);
            balance(true);
        }).ticks(2);
        script.until("finale", 200, () -> clientHeart().view().finale() != 0).film("finale", 14, 6).until("suit", 60, () -> clientHeart().view().suit()).ticks(10).shot("suit")
                .run("close", mc -> mc.player.closeContainer());
        open(script.hud(true)).shot("screen_suit").run("close", mc -> mc.player.closeContainer()).hud(false);
        script.server("near", player -> stand(player, 0, 2)).ticks(22).shot("open");
        script.server("in", player -> stand(player, 0, 0.1)).until("closes", 20, () -> ModAttachments.form(Minecraft.getInstance().player).scene().isPresent()).film("join", 10, 8).ticks(10)
                .check("it is theirs", () -> ModAttachments.form(Minecraft.getInstance().player).host() == Host.FUSED);
        open(script.hud(true)).shot("screen_yours").run("out", mc -> press(HeartMenu.LIE_DOWN)).hud(false).until("opens", 20, () -> ModAttachments.form(Minecraft.getInstance().player).scene().isPresent()).film("part", 13, 16)
                .ticks(10).check("it is out", () -> ModAttachments.form(Minecraft.getInstance().player).host() == Host.EMPTY);
        return script.server("as before", player -> ModConfig.SYNCED.fusionSeconds.set(60));
    }

    static HeartBlockEntity clientHeart() {
        return (HeartBlockEntity) Minecraft.getInstance().level.getBlockEntity(at);
    }

    private FusionChamber() {}
}
