package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.SculTechScript.freeze;
import static dev.scultech.visualtest.SculTechScript.wear;

import com.mojang.authlib.GameProfile;
import dev.scultech.ModConfig;
import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.CradleBlock;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.Strain;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** The symbiote on a player. "Symbiote" is everything; SymbioteWorn, SymbioteOut, SymbioteCradle, SymbioteLive, SymbioteOwnEyes and SymbioteHost are its parts. */
public final class Symbiote {
    static final int CYAN = 0x29DFEB, RED = 0xFF3B30, VIOLET = 0xB45CFF;

    public static Script create() {
        Script script = start();
        worn(script);
        out(script);
        cradle(script);
        live(script);
        eyes(script);
        host(script);
        return script;
    }

    static Script start() {
        return new Script().look(0, 0).hud(false).run("wide", mc -> mc.options.fov().set(60)).run("no camera cuts", mc -> ModConfig.CLIENT.cameraCuts.set(false));
    }

    static Script host(Script script, FormType type, int colour) {
        Strain strain = Strain.of(type);
        return script.server("host " + type, player -> {
            ModAttachments.setVitals(player, ModAttachments.vitals(player).withIchor(type.capacity));
            ModAttachments.setForm(player,
                FormState.NONE.withHost(Host.SYMBIOTE, Optional.of(new Genome(strain, 1, colour))));
        });
    }

    static String name(FormType type) {
        return type.getSerializedName();
    }

    /** Settled, all around, walking, sneaking, hungry, with someone nasty near. */
    static void worn(Script script) {
        for (FormType type : new FormType[] {FormType.REAVER, FormType.STALKER}) {
            String n = "worn_" + name(type);
            host(script, type, CYAN).server("wear", player -> wear(player, type)).orbit(180, 6, 2.7F).ticks(25).shot(n + "_a_front")
                    .orbit(215, 6, 2.7F).ticks(2).shot(n + "_b_right").orbit(145, 6, 2.7F).ticks(2).shot(n + "_c_left").orbit(90, 4, 2.7F).ticks(2).shot(n + "_d_side")
                    .orbit(25, 12, 2.9F).ticks(2).shot(n + "_e_back")
                    .hold("key.forward").ticks(9).orbit(125, 6, 2.9F).ticks(2).shot(n + "_f_walk").orbit(60, 10, 3F).ticks(3).shot(n + "_g_walk").release("key.forward")
                    .ticks(12).hold("key.sneak").ticks(8).orbit(140, 6, 2.7F).ticks(1).shot(n + "_h_sneak").release("key.sneak").ticks(6);
        }
        // Someone nasty to its left. A husk does not burn in the sun.
        script.command("summon husk ~5 ~ ~1 {NoAI:1b,Silent:1b,Tags:[\"nasty\"]}").orbit(165, 6, 3.4F).ticks(35).shot("worn_threat_stalker_front").orbit(25, 14, 3.6F).ticks(2)
                .shot("worn_threat_stalker_back");
        host(script, FormType.REAVER, CYAN).server("wear", player -> wear(player, FormType.REAVER)).ticks(30).shot("worn_threat_reaver_back")
                .command("kill @e[tag=nasty]");
        // Vanilla's arms under our stance: something in the hand, a blow, a bow, a boat.
        script.command("item replace entity @s weapon.mainhand with iron_sword").orbit(215, 6, 3F).ticks(8).shot("worn_x_sword").tap("key.attack").ticks(2).shot("worn_x_blow").ticks(8)
                .command("item replace entity @s weapon.mainhand with bow").command("give @s arrow").hold("key.use").ticks(12).shot("worn_x_bow").release("key.use").ticks(5)
                .command("item replace entity @s weapon.mainhand with air").tap("key.attack").ticks(3).shot("worn_x_punch").ticks(8)
                .command("summon oak_boat ~ ~ ~ {Tags:[\"ride\"]}").command("ride @s mount @e[tag=ride,limit=1]").ticks(6).shot("worn_x_boat")
                .command("ride @s dismount").command("kill @e[tag=ride]").command("clear @s").ticks(3);
    }

    /** Every scene from outside at its key frames. */
    static void out(Script script) {
        host(script, FormType.REAVER, CYAN).orbit(160, 6, 3.2F).ticks(5);
        manifest(script, FormType.REAVER, 160, 3, 7, 11, 14, 18, 22, 26, 30, 35, 38, 41, 43, 44, 45, 47, 48, 50);
        host(script, FormType.STALKER, VIOLET);
        manifest(script, FormType.STALKER, 215, 12, 20, 28, 38, 45, 49);
        host(script, FormType.REAVER, CYAN).orbit(20, 8, 3.2F);
        manifest(script, FormType.REAVER, 20, 15, 18, 21, 49);
        for (int frame : new int[] {2, 5, 8, 11, 14, 17, 20, 22, 23}) {
            script.orbit(155, 8, 3.0F).server("retract " + frame, player -> freeze(player, FormType.REAVER, SceneType.SYMBIOTE_RETRACT, frame)).ticks(4)
                    .shot(String.format("retract_%03d", frame));
        }
        for (int frame : new int[] {8, 14, 19, 21, 23, 24, 25, 27}) {
            script.orbit(150, 6, 3.2F).server("refuse " + frame, player -> freeze(player, null, SceneType.REFUSE_SUIT, frame)).ticks(4)
                    .shot(String.format("refuse_%03d", frame));
        }
        script.server("nothing", player -> freeze(player, null, SceneType.REFUSE_SYMBIOTE, 12)).ticks(4).shot("refuse_symbiote_012");
    }

    private static void manifest(Script script, FormType type, float angle, int... frames) {
        script.orbit(angle, 6, 3.2F);
        for (int frame : frames) {
            script.server("manifest " + frame, player -> freeze(player, type, SceneType.SYMBIOTE_MANIFEST, frame)).ticks(3)
                    .shot(String.format("manifest_%s_%03d_%03d", name(type), (int) angle, frame));
        }
    }

    /** First person. */
    static void eyes(Script script) {
        script.hud(true);
        for (FormType type : new FormType[] {FormType.REAVER, FormType.STALKER}) {
            host(script, type, CYAN).server("wear", player -> wear(player, type)).firstPerson(0, 10).ticks(10).shot("fp_" + name(type));
        }
        host(script, FormType.REAVER, CYAN).ticks(6).shot("fp_host");
        for (int frame : new int[] {5, 10, 16, 22, 26, 30, 34, 36, 39, 41, 43, 44, 45, 46, 49}) {
            script.server("manifest " + frame, player -> freeze(player, FormType.REAVER, SceneType.SYMBIOTE_MANIFEST, frame)).ticks(4)
                    .shot(String.format("fp_manifest_%03d", frame));
        }
        for (int frame : new int[] {2, 6, 11, 20}) {
            script.server("retract " + frame, player -> freeze(player, FormType.REAVER, SceneType.SYMBIOTE_RETRACT, frame)).ticks(4)
                    .shot(String.format("fp_retract_%03d", frame));
        }
        script.run("less flashing", mc -> ModConfig.CLIENT.lessFlashing.set(true));
        for (int frame : new int[] {36, 45, 46, 47}) {
            script.server("manifest " + frame, player -> freeze(player, FormType.REAVER, SceneType.SYMBIOTE_MANIFEST, frame)).ticks(4)
                    .shot(String.format("fp_calm_%03d", frame));
        }
        script.run("normal again", mc -> ModConfig.CLIENT.lessFlashing.set(false));
        script.server("settle", player -> ModAttachments.setForm(player, ModAttachments.form(player).withWorn(Optional.empty()).withScene(Optional.empty()))).hud(false);
    }

    /** With a cradle two blocks in front: the first bond and letting go. Seen from the player's left, both in the picture. */
    static void cradle(Script script) {
        host(script, FormType.REAVER, CYAN).server("cradle", Symbiote::placeCradle).orbit(68, 10, 4.6F).ticks(10);
        for (int frame : new int[] {1, 3, 5, 7, 9, 10, 12, 14, 17, 20, 23, 28, 34}) {
            script.server("bond " + frame, player -> at(player, FormType.REAVER, SceneType.SYMBIOTE_FIRST_BOND, frame)).ticks(3).shot(String.format("bond_%03d", frame));
        }
        for (int frame : new int[] {4, 10, 25, 42, 48, 60, 70, 76, 82, 90, 98}) {
            script.server("sever " + frame, player -> at(player, null, SceneType.SEVERANCE, frame)).ticks(3).shot(String.format("sever_%03d", frame));
        }
        script.hud(true).firstPerson(0, 12).ticks(3);
        for (int frame : new int[] {3, 6, 8, 9, 11, 13, 18, 25}) {
            script.server("bond " + frame, player -> at(player, FormType.REAVER, SceneType.SYMBIOTE_FIRST_BOND, frame)).ticks(3).shot(String.format("fp_bond_%03d", frame));
        }
        for (int frame : new int[] {8, 30, 50, 65, 83, 92}) {
            script.server("sever " + frame, player -> at(player, null, SceneType.SEVERANCE, frame)).ticks(3).shot(String.format("fp_sever_%03d", frame));
        }
        script.hud(false).server("tidy up", Symbiote::removeCradle);
    }

    /** The real thing, not frozen: bond at a cradle, take it off, put it on, change of mind halfway, let go. Fails if one of them does not end as it should. */
    static void live(Script script) {
        script.server("cradle", Symbiote::placeCradle).orbit(68, 10, 4.6F).ticks(20)
                .server("bond", player -> dev.scultech.form.Forms.bond(player, new Genome(Strain.STALKER, 1, CYAN), FormType.STALKER.capacity, cradle(player)))
                .film("live_bond", 22, 4).ticks(6).check("bonded and out", () -> worn() == FormType.STALKER && scene() == null)
                .orbit(100, 6, 3F).server("toggle", dev.scultech.form.Forms::toggle).film("live_retract", 9, 3).ticks(6).check("hidden", () -> worn() == null && scene() == null)
                .server("toggle", dev.scultech.form.Forms::toggle).film("live_manifest", 13, 4).ticks(6).check("out", () -> worn() == FormType.STALKER && scene() == null)
                // Halfway off, and back on after all.
                .server("toggle", dev.scultech.form.Forms::toggle).ticks(12).server("toggle", dev.scultech.form.Forms::toggle).film("live_change_of_mind", 6, 2).ticks(20)
                .check("out again", () -> worn() == FormType.STALKER && scene() == null)
                .server("toggle", dev.scultech.form.Forms::toggle).ticks(32).check("hidden again", () -> worn() == null && scene() == null)
                .orbit(68, 10, 4.6F).server("sever", player -> {
                    if (player.level().getBlockEntity(cradle(player)) instanceof dev.scultech.cradle.CradleBlockEntity entity) entity.fill(4_000);
                    dev.scultech.form.Forms.sever(player, cradle(player));
                }).film("live_sever", 21, 5).ticks(10).check("gone", () -> ModAttachments.form(Minecraft.getInstance().player).genome().isEmpty() && worn() == null && scene() == null)
                .server("tidy up", Symbiote::removeCradle);
    }

    private static FormType worn() {
        return ModAttachments.form(Minecraft.getInstance().player).worn().orElse(null);
    }

    private static Scene scene() {
        return ModAttachments.form(Minecraft.getInstance().player).scene().orElse(null);
    }

    private static void placeCradle(ServerPlayer player) {
        BlockPos at = cradle(player);
        var state = Cradle.INCUBATION_CRADLE.get().defaultBlockState();
        player.level().setBlockAndUpdate(at, state.setValue(CradleBlock.HALF, DoubleBlockHalf.LOWER));
        player.level().setBlockAndUpdate(at.above(), state.setValue(CradleBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private static void removeCradle(ServerPlayer player) {
        ModAttachments.setForm(player, FormState.NONE);
        player.level().removeBlock(cradle(player), false);
        player.level().removeBlock(cradle(player).above(), false);
    }

    private static BlockPos cradle(ServerPlayer player) {
        return player.blockPosition().offset(0, 0, 2);
    }

    /** Frozen, and facing the cradle. */
    private static void at(ServerPlayer player, FormType worn, SceneType type, float frame) {
        ModAttachments.setForm(player, ModAttachments.form(player).withWorn(Optional.ofNullable(worn)).withScene(Optional.of(
                new Scene(type, player.level().getGameTime(), frame, 0F, player.position(), 0F, Optional.of(cradle(player)), 1))));
    }

    /** Hidden ones on a slim and a wide body, invisible ones, slim arms. */
    static void host(Script script) {
        script.server("nobody", player -> ModAttachments.setForm(player, FormState.NONE)).look(180, 0)
                .run("models", mc -> {
                    line(mc, 0, PlayerModelType.WIDE, form(FormType.REAVER, RED));
                    line(mc, 1, PlayerModelType.SLIM, form(FormType.REAVER, CYAN));
                    line(mc, 2, PlayerModelType.SLIM, form(FormType.REAVER, RED).withWorn(Optional.of(FormType.REAVER)));
                    line(mc, 3, PlayerModelType.SLIM, form(FormType.STALKER, VIOLET).withWorn(Optional.of(FormType.STALKER)));
                    line(mc, 4, PlayerModelType.WIDE, form(FormType.STALKER, RED).withWorn(Optional.of(FormType.STALKER)).withVigor(1));
                    line(mc, 5, PlayerModelType.WIDE, form(FormType.REAVER, 0x1D1D21).withWorn(Optional.of(FormType.REAVER)).withVigor(0));
                    line(mc, 6, PlayerModelType.WIDE, form(FormType.REAVER, CYAN).withWorn(Optional.of(FormType.REAVER))).setInvisible(true);
                }).firstPerson(180, 5).ticks(15).shot("line_a").ticks(9).shot("line_b")
                .run("nobody left", mc -> {
                    for (int i = 0; i < 7; i++) mc.level.removeEntity(-7000 - i, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                });
    }

    private static FormState form(FormType type, int colour) {
        return FormState.NONE.withHost(Host.SYMBIOTE, Optional.of(new Genome(type == FormType.STALKER ? Strain.STALKER : Strain.REAVER, 1, colour)));
    }

    /** Someone who only exists on this client, in front of the player, facing him. */
    private static RemotePlayer line(Minecraft mc, int place, PlayerModelType model, FormState form) {
        UUID id = new UUID(place, 0);
        for (long i = 0; DefaultPlayerSkin.get(id).model() != model; i++) id = new UUID(place, i);
        RemotePlayer someone = new RemotePlayer(mc.level, new GameProfile(id, "Someone" + place));
        someone.setId(-7000 - place);
        double x = mc.player.getX() + (place % 4 - 1.5) * 1.5 + (place > 3 ? 0.75 : 0), z = mc.player.getZ() - 3.4 - place / 4 * 2.2;
        someone.snapTo(x, mc.player.getY(), z, 0F, 0F);
        someone.setYBodyRot(0F);
        someone.setYHeadRot(0F);
        someone.setData(ModAttachments.FORM, form);
        mc.level.addEntity(someone);
        return someone;
    }
}
