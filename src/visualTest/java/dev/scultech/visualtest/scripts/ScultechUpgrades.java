package dev.scultech.visualtest.scripts;

import dev.scultech.form.Growth;
import dev.scultech.form.Implanting;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Upgrade;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** The tree of the SculTech suit, climbed with the mouse, and its chapter in the guide with the turning model. */
public final class ScultechUpgrades {
    public static Script create() {
        Script script = new Script().hud(true).look(0, 0).firstPerson(0, 4).command("scultech host scultech").command("gamemode survival").server("half grown", player -> {
            ItemStack suit = Implanting.current(player);
            suit.set(ModComponents.SUIT, Gantry.data(suit).withModules(List.of(SuitModule.RESERVE_CELL, SuitModule.SHOCK_PLATING)).withEnergy(5_000_000));
            suit.set(ModComponents.GROWTH, new Growth(List.of(Upgrade.DEEP_WELL, Upgrade.BARBS), 7_350, Optional.empty()));
            Implanting.change(player, suit);
        }).ticks(20).tap("key.scultech.upgrades").ticks(5).shot("tree_open")
                .run("clear tone", mc -> Upgrades.click(171, 137)).ticks(3).run("learn", mc -> Upgrades.click(243, 188)).ticks(6).check("learned", () -> growth().has(Upgrade.CLEAR_TONE)).shot("tree_learned")
                .run("living beam", mc -> Upgrades.click(41, 69)).ticks(3).shot("tree_module").run("learn", mc -> Upgrades.click(243, 188)).ticks(4).check("not without its module", () -> !growth().has(Upgrade.LIVING_BEAM))
                .run("closed loop", mc -> Upgrades.click(41, 137)).ticks(3).shot("tree_both").run("learn", mc -> Upgrades.click(243, 188)).ticks(6)
                .check("paid with both", () -> growth().has(Upgrade.CLOSED_LOOP) && growth().reserve() == 3_850 && ModAttachments.charge(Minecraft.getInstance().player) == 4_000_000).shot("tree_fused")
                .run("close", mc -> mc.gui.setScreen(null)).ticks(3);
        for (int scale : new int[] {2, 4}) {
            script.run("size", mc -> {
                mc.getWindow().setWindowed(1280, scale == 4 ? 960 : 720);
                mc.options.guiScale().set(scale);
            }).ticks(8);
            for (String id : new String[] {"welcome", "scultech_suit", "fusion_chamber", "fusion", "scultech_sculk", "upgrades_scultech"}) NewPages.page(script, id, scale);
        }
        script.run("size", mc -> {
            mc.getWindow().setWindowed(1280, 720);
            mc.options.guiScale().set(3);
        }).ticks(8);
        return script.run("close", mc -> mc.gui.setScreen(null)).ticks(3);
    }

    private static Growth growth() {
        return ModAttachments.growth(Minecraft.getInstance().player);
    }

    private ScultechUpgrades() {}
}
