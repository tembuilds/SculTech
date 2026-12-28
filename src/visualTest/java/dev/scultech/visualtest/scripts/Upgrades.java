package dev.scultech.visualtest.scripts;

import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.Growth;
import dev.scultech.form.Host;
import dev.scultech.form.Strain;
import dev.scultech.form.Upgrade;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;

/** The tree, opened with its key and climbed with the mouse; then what only a real client does: gliding and a longer pounce. */
public final class Upgrades {
    private static double from;
    private static int ticks;

    public static Script create() {
        Script script = new Script().hud(true).look(0, 0).tap("key.scultech.upgrades").ticks(3).check("no symbiote, no screen", () -> Minecraft.getInstance().gui.screen() == null).shot("nobody");
        script.command("gamemode survival").server("reaver", player -> grow(player, FormType.REAVER, 0xFF8A1F, new Growth(List.of(Upgrade.THICK_HIDE, Upgrade.LONG_WHIP, Upgrade.SHARP_CLAWS), 1_350, Optional.empty())))
                .ticks(5).tap("key.scultech.upgrades").ticks(5).shot("tree_open")
                .run("quick healing", mc -> click(23, 137)).ticks(3).shot("tree_can").run("learn", mc -> click(243, 188)).ticks(6)
                .check("learned", () -> growth().learned().contains(Upgrade.QUICK_HEALING) && growth().reserve() == 850).shot("tree_learned")
                .run("heavy lash", mc -> click(135, 103)).ticks(3).shot("tree_dear").run("learn", mc -> click(243, 188)).ticks(4).check("too dear", () -> growth().reserve() == 850)
                .run("devour", mc -> click(171, 35)).ticks(3).shot("tree_locked")
                .tap("key.scultech.upgrades").ticks(3);
        script.run("close", mc -> mc.gui.setScreen(null)).ticks(2);
        script.server("stalker", player -> grow(player, FormType.STALKER, 0x29DFEB, new Growth(Upgrade.of(Strain.STALKER), 12_345, Optional.empty()))).ticks(5).tap("key.scultech.upgrades").ticks(5)
                .run("sky dive", mc -> click(171, 35)).ticks(3).shot("tree_all").run("use", mc -> click(243, 188)).ticks(5).check("switched", () -> growth().has(Upgrade.SKY_DIVE)).shot("tree_switched")
                .run("shade", mc -> click(135, 35)).ticks(2).run("use", mc -> click(243, 188)).ticks(5).run("close", mc -> mc.gui.setScreen(null)).ticks(2);

        script.server("cradle", player -> {
            CradleBlockEntity cradle = Cradle.place(player, player.blockPosition().offset(0, 0, 3), Direction.NORTH);
            cradle.fill(3_500);
            player.openMenu(cradle);
        }).ticks(8).shot("cradle_tabs").run("feed", mc -> cradleClick(40, 10)).ticks(5).check("fed", () -> growth().reserve() == 13_345).run("upgrades", mc -> cradleClick(208, 10)).ticks(5).shot("from_cradle")
                .run("close", mc -> mc.gui.setScreen(null)).server("cradle away", player -> {
                    player.level().removeBlock(player.blockPosition().offset(0, 1, 3), false);
                    player.level().removeBlock(player.blockPosition().offset(0, 0, 3), false);
                }).ticks(3);

        script.hold("key.sneak").ticks(4).shot("hud_sneaking").tap("key.scultech.strike").ticks(3).shot("hud_shaded").release("key.sneak").ticks(3)
                .orbit(180, 10, 4).ticks(4).shot("shaded").firstPerson(0, 0).ticks(160);
        script.run("before the pounce", mc -> from = mc.player.getZ()).tap("key.scultech.strike").ticks(30)
                .check("eleven blocks and a little slide", () -> Minecraft.getInstance().player.getZ() - from > 10 && Minecraft.getInstance().player.getZ() - from < 15);
        script.server("up", player -> player.teleportTo(player.getX(), player.getY() + 20, player.getZ())).ticks(3).hold("key.jump").run("from", mc -> ticks = 0);
        for (int i = 0; i < 100; i++) script.run("falls", mc -> { if (!mc.player.onGround()) ticks++; }).ticks(1);
        return script.release("key.jump").ticks(70).check("glided 20 blocks in about eight seconds, not in two", () -> ticks == 100)
                .check("unhurt", () -> Minecraft.getInstance().player.getHealth() >= 20F).shot("landed");
    }

    private static void grow(ServerPlayer player, FormType form, int colour, Growth growth) {
        Forms.clear(player);
        Forms.host(player, form, colour);
        Forms.wear(player, form);
        var state = ModAttachments.form(player);
        Genome genome = state.genome().orElseThrow();
        ModAttachments.setForm(player, state.withHost(Host.SYMBIOTE, Optional.of(genome.withGrowth(growth))));
    }

    private static Growth growth() {
        return ModAttachments.form(Minecraft.getInstance().player).genome().orElseThrow().growth();
    }

    static void click(int x, int y) {
        press(x, y, 300, 208);
    }

    private static void cradleClick(int x, int y) {
        press(x, y, 248, 223);
    }

    private static void press(int x, int y, int width, int height) {
        var screen = Minecraft.getInstance().gui.screen();
        MouseButtonEvent event = new MouseButtonEvent((screen.width - width) / 2 + x, (screen.height - height) / 2 + y, new MouseButtonInfo(1, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }

    private Upgrades() {}
}
