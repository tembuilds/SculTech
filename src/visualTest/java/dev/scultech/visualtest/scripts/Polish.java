package dev.scultech.visualtest.scripts;

import com.mojang.blaze3d.platform.InputConstants;
import dev.scultech.SculTech;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.Strain;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** Update 2, phase 1: the key hint at every size, and the words JEI finds our items by (needs its jar in run-visual/mods). */
public final class Polish {
    private static Script s;

    public static Script create() {
        s = new Script().hud(true).firstPerson(0, 4).run("no pause", mc -> mc.options.pauseOnLostFocus = false)
                .server("survival", player -> player.setGameMode(GameType.SURVIVAL)).ticks(10).run("no toasts", mc -> mc.gui.toastManager().clear());
        hints();
        if (net.neoforged.fml.ModList.get().isLoaded("jei")) jei();
        return s;
    }

    // ---- hint

    private static void hints() {
        int[][] sizes = {{1, 1280, 720}, {2, 1280, 720}, {3, 1280, 720}, {4, 1280, 960}, {3, 1140, 855}, {3, 960, 720}};
        for (int[] size : sizes) {
            s.run("size", mc -> {
                mc.getWindow().setWindowed(size[1], size[2]);
                mc.options.guiScale().set(size[0]);
            }).ticks(10);
            for (boolean shield : new boolean[] {true, false}) {
                String name = "h_" + size[0] + "_" + size[1] + (shield ? "_shield_" : "_");
                s.server("hand", player -> player.setItemInHand(InteractionHand.OFF_HAND, shield ? new ItemStack(Items.SHIELD) : ItemStack.EMPTY));
                s.run("chat", mc -> mc.gui.hud.getChat().addClientSystemMessage(Component.literal("The lowest line of the chat, long enough to reach over everything on the left side")));
                form(true).shot(name + "suit");
                form(false).shot(name + "symbiote");
            }
        }
        key(InputConstants.KEY_RCONTROL);
        form(false).shot("h_key_small");
        s.run("size", mc -> {
            mc.getWindow().setWindowed(1280, 720);
            mc.options.guiScale().set(3);
        }).ticks(10);
        form(false).shot("h_key_long");
        s.server("hidden", player -> ModAttachments.setForm(player, ModAttachments.form(player).withWorn(Optional.empty()))).ticks(20).shot("h_hidden");
        key(InputConstants.KEY_G);
        s.server("nothing", player -> ModAttachments.setForm(player, FormState.NONE)).run("scale", mc -> mc.options.guiScale().set(2)).ticks(10);
    }

    private static void key(int code) {
        s.run("key", mc -> {
            KeyMapping.get("key.scultech.form").setKey(InputConstants.Type.KEYBOARD.getOrCreate(code));
            KeyMapping.resetMapping();
        }).ticks(3);
    }

    private static Script form(boolean suit) {
        return s.server("form", player -> {
            ModAttachments.setForm(player, suit ? FormState.NONE.withWorn(Optional.of(FormType.RIVET))
                    : new FormState(Host.SYMBIOTE, Optional.of(new Genome(Strain.REAVER, 1, Genome.DEFAULT_COLOUR)), Optional.of(FormType.REAVER), Optional.empty(), 4));
            ModAttachments.setVitals(player, new Vitals(suit ? 187_400 : 0, suit ? 0 : 1_500, 38F, 0L, Map.of(), 0));
        }).ticks(20);
    }

    // ---- JEI

    private static void jei() {
        String[][] searches = {{"press", "die_press"}, {"wrench", "resonator"}, {"wireless", "sculk_node"}, {"energy cable", "flux_conduit"},
                {"generator", "thermal_dynamo"}, {"plate maker", "die_press"}, {"suit station", "gantry_pad"}, {"robot arm", "gantry_arm"}, {"power armor", "rivet_suit"}, {"incubator", "incubation_cradle"},
                {"spore extractor", "biopsy_probe"}, {"egg", "symbiote_spore"}, {"bio suit", "symbiote"}, {"liquid xp", "ichor_bucket"}, {"motor", "servo"}, {"circuit", "logic_board"}, {"manual", "guide_book"}};
        for (String[] search : searches) {
            s.run("search " + search[0], mc -> Jei.search(search[0])).ticks(4).check("JEI finds " + search[1] + " by \"" + search[0] + "\"", () -> Jei.finds(search[1]));
        }
        for (String word : new String[] {"die", "press"}) {
            s.run("search " + word, mc -> Jei.search(word)).ticks(4).check("JEI finds only the press by \"" + word + "\"", () -> Jei.finds("die_press") && !Jei.finds("resonator"));
        }
        s.run("search press", mc -> Jei.search("press")).screen("inventory", () -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(Minecraft.getInstance().player)).ticks(6).shot("j_press")
                .run("empty", mc -> Jei.search("")).screen("none", () -> null).ticks(3);
    }

    /** Apart, so that it is only loaded with JEI. */
    private static final class Jei {
        static void search(String text) {
            mezz.jei.common.Internal.getJeiRuntime().getIngredientFilter().setFilterText('"' + text + '"');
        }

        static boolean finds(String item) {
            List<ItemStack> found = mezz.jei.common.Internal.getJeiRuntime().getIngredientFilter().getFilteredIngredients(mezz.jei.api.constants.VanillaTypes.ITEM_STACK);
            return found.stream().anyMatch(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(SculTech.id(item)));
        }
    }

    private Polish() {}
}
