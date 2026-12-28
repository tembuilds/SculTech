package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.SculTechScript.freeze;

import dev.scultech.form.FormState;
import dev.scultech.form.SceneType;
import dev.scultech.form.Strain;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Own eyes while a suit folds or unfolds: the second hand may only show if it holds something. */
public final class Hands {
    private static final String[] HOLDING = {"empty", "main", "off", "both"};

    public static Script create() {
        Script script = new Script().firstPerson(0, 10).run("no camera cuts", mc -> dev.scultech.ModConfig.CLIENT.cameraCuts.set(false));
        for (int i = 0; i < HOLDING.length; i++) {
            int hold = i;
            script.server("hold " + HOLDING[i], player -> {
                ModAttachments.setForm(player, FormState.NONE);
                player.getInventory().clearContent();
                if (hold % 2 == 1) player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Items.IRON_SWORD));
                if (hold >= 2) player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH));
            }).ticks(15).shot(HOLDING[i] + "_0_before");
            scene(script, HOLDING[i], FormType.RIVET, SceneType.RIVET_UNFOLD, 5, 20);
            scene(script, HOLDING[i], FormType.RIVET, SceneType.RIVET_EJECT, 5, 15);
            scene(script, HOLDING[i], FormType.RIVET, SceneType.RIVET_UNDRESS, 30);
            for (Strain strain : Strain.values()) {
                scene(script, HOLDING[i], strain.form(), SceneType.SYMBIOTE_MANIFEST, 12, 40);
                scene(script, HOLDING[i], strain.form(), SceneType.SYMBIOTE_RETRACT, 4, 18);
            }
        }
        return script;
    }

    private static void scene(Script script, String holding, FormType form, SceneType scene, int... frames) {
        for (int frame : frames) {
            script.server("freeze " + scene + frame, player -> freeze(player, form, scene, frame)).ticks(3)
                    .shot(holding + "_" + form.getSerializedName() + "_" + scene.name().toLowerCase(java.util.Locale.ROOT) + "_" + frame);
        }
    }

    private Hands() {}
}
