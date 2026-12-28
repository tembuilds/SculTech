package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.SculTechScript.freeze;
import static dev.scultech.visualtest.SculTechScript.wear;

import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;
import dev.scultech.visualtest.Script;
import net.minecraft.client.gui.components.EditBox;
import net.neoforged.neoforge.client.gui.modlist.ModListScreen;

/** Do forms still draw next to Sodium and Iris? Put their jars into run-visual/mods first. Also shows our logo in the mod list. */
public final class Compat {
    public static Script create() {
        return new Script().look(0, 0)
                .screen("mod list", () -> ModListScreen.create(null))
                .run("search", mc -> mc.gui.screen().children().forEach(child -> {
                    if (child instanceof EditBox box) box.setValue("SculTech");
                    if (child instanceof net.minecraft.client.gui.components.ObjectSelectionList list && !list.children().isEmpty()) select(list);
                })).ticks(5).shot("compat_mods").screen("none", () -> null)
                .hud(false).orbit(160, 8, 3)
                .server("dress", player -> freeze(player, FormType.RIVET, SceneType.RIVET_DRESS, 60)).ticks(4).shot("compat_dress")
                .server("rivet", player -> wear(player, FormType.RIVET)).ticks(4).shot("compat_rivet")
                .server("manifest", player -> freeze(player, FormType.REAVER, SceneType.SYMBIOTE_MANIFEST, 25)).ticks(4).shot("compat_manifest")
                .server("reaver", player -> wear(player, FormType.REAVER)).ticks(4).shot("compat_reaver")
                .hud(true).firstPerson(0, 10).ticks(4).shot("compat_hand");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void select(net.minecraft.client.gui.components.ObjectSelectionList list) {
        list.setSelected((net.minecraft.client.gui.components.ObjectSelectionList.Entry) list.children().getFirst());
    }
}
