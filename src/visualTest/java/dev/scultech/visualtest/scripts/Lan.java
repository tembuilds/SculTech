package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Growth;
import dev.scultech.form.Host;
import dev.scultech.form.SceneType;
import dev.scultech.form.Upgrade;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;

/** The host of a game over LAN. A second copy of the project joins with "lanGuest" and looks at it: photo.sh passes on more arguments. */
public final class Lan {
    public static Script create() {
        return Gantry.begin(4).hud(true).server("step off", player -> Gantry.away(player, 3)).run("open to LAN", mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.getSingleplayerServer().setUsesAuthentication(false);
            if (!mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, true, 25599)) throw new IllegalStateException("port in use");
        }).until("a guest", 3_000, () -> players() == 2).ticks(60)
                .server("on the pad", player -> {
                    ServerPlayer guest = guest(player);
                    guest.teleportTo(player.level(), Gantry.at().getX() + 0.5, Gantry.at().getY(), Gantry.at().getZ() + 4.5, java.util.Set.of(), 180F, 5F, true);
                    var suit = Gantry.item(4);
                    suit.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0x12AB9F));
                    suit.set(dev.scultech.registry.ModComponents.SUIT_COLOURS, new dev.scultech.form.SuitPaint.Accents(0xFF336699, 0xFF44FF66));
                    Gantry.pad(player).release(player);
                    player.getInventory().clearContent();
                    if (!Gantry.pad(player).dock(suit)) throw new IllegalStateException("not docked");
                    Gantry.stand(player, 0, 0);
                }).until("dressed by standing there", 300, () -> me().ready() && me().worn().isPresent())
                .server("the guest too", player -> {
                    Forms.wear(guest(player), FormType.REAVER);
                    guest(player).setGameMode(net.minecraft.world.level.GameType.SURVIVAL); // in creative everything is free
                    Forms.nourish(guest(player), 250);
                }).ticks(10).firstPerson(0, 5).ticks(10).shot("lan_guest_seen_by_host")
                .hold("key.scultech.strike").ticks(25).release("key.scultech.strike").ticks(60)
                .until("the guest learned something", 200, () -> other(form -> form.genome().filter(genome -> genome.growth().has(Upgrade.THICK_HIDE)).isPresent()))
                .server("folds up", player -> {
                    Gantry.stand(player, 0, 2);
                    Forms.toggle(player);
                }).ticks(120)
                .server("both off", player -> {
                    Forms.clear(guest(player));
                    Forms.clear(player);
                }).until("the guest leaves", 1_200, () -> players() == 1);
    }

    private static int players() {
        return Minecraft.getInstance().getSingleplayerServer().getPlayerCount();
    }

    private static ServerPlayer guest(ServerPlayer host) {
        return host.level().getServer().getPlayerList().getPlayers().stream().filter(player -> player != host).findFirst().orElseThrow();
    }

    private static FormState me() {
        return ModAttachments.form(Minecraft.getInstance().player);
    }

    /** What the second player gets to know. */
    static boolean other(Predicate<FormState> what) {
        var mc = Minecraft.getInstance();
        return mc.level.players().stream().anyMatch(player -> player != mc.player && what.test(ModAttachments.form(player)));
    }

    static Script guest() {
        return new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false)
                .check("the recipes of the machines came along", () -> !dev.scultech.client.RecipesFromServer.get().byType(dev.scultech.machine.Machines.PRESSING.get()).isEmpty())
                .check("the recipes of the book came along", () -> dev.scultech.guide.GuideRecipes.known.size() > 15)
                .until("sees the other being dressed", 600, () -> other(form -> form.scene().filter(scene -> scene.type() == SceneType.RIVET_DRESS).isPresent()))
                .firstPerson(180, 5).ticks(55).shot("lan_dressing").until("sees the suit", 300, () -> other(form -> form.ready() && form.worn().filter(FormType.RIVET::equals).isPresent())).ticks(3).shot("lan_dressed")
                .until("gets a symbiote", 200, () -> me().worn().filter(FormType.REAVER::equals).isPresent()).film("lan_blast", 24, 2)
                .tap("key.scultech.upgrades").ticks(4).run("thick hide", mc -> Upgrades.click(41, 171)).ticks(2).run("learn", mc -> Upgrades.click(243, 188))
                .until("learned over the network, and paid", 60, () -> me().genome().orElseThrow().growth().equals(new Growth(java.util.List.of(Upgrade.THICK_HIDE), 50, java.util.Optional.empty())))
                .shot("lan_tree").run("close", mc -> mc.gui.setScreen(null))
                .until("the other folds the suit up", 300, () -> other(form -> form.scene().filter(scene -> scene.type() == SceneType.RIVET_EJECT).isPresent())).ticks(17).shot("lan_folding")
                .until("the other carries a painted pack", 60, () -> other(form -> form.stowed() && form.colours().equals(new dev.scultech.form.SuitPaint(0xFF12AB9F, 0xFF336699, 0xFF44FF66)))).ticks(10).shot("lan_pack")
                .until("the other wears nothing", 300, () -> other(form -> form.equals(FormState.NONE.withVigor(form.vigor()))))
                .check("nothing is left on me", () -> me().worn().isEmpty() && me().host() == Host.EMPTY && me().genome().isEmpty()).ticks(5).shot("lan_after");
    }

    private Lan() {}
}
