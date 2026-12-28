package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.List;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** Dressed by walking onto the pad and by the button, the key hint, the empty hand of a host, and the JEI pages if its jar is in run-visual/mods. */
public final class Update {
    public static Script create() {
        Script script = Gantry.begin(4).hud(true).server("in front, armoured", player -> {
            player.setGameMode(GameType.SURVIVAL);
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            Gantry.stand(player, 0, 3);
        }).firstPerson(180, 10).ticks(10).server("screen", player -> player.openMenu(Gantry.pad(player))).ticks(8).shot("u_screen_ready")
                .run("close", mc -> mc.player.closeContainer()).ticks(3).hold("key.forward").until("on the pad", 40, () -> net.minecraft.client.Minecraft.getInstance().player.getZ() < Gantry.at().getZ() + 0.8).release("key.forward").until("the scene starts by itself", 60, () -> scene(SceneType.RIVET_DRESS))
                .orbit(200, 10, 4).ticks(50).shot("u_dressing").ticks(90)
                .check("wears it", () -> ModAttachments.form(net.minecraft.client.Minecraft.getInstance().player).worn().filter(FormType.RIVET::equals).isPresent())
                .shot("u_dressed").firstPerson(180, 5).ticks(5).shot("u_hint_suit")
                .server("take it off", player -> Forms.clear(player)).ticks(5);
        script.server("host", player -> {
            Gantry.stand(player, 0, 3);
            Forms.host(player, FormType.REAVER, Genome.DEFAULT_COLOUR);
        }).ticks(10).shot("u_hidden_hand").hold("key.scultech.form").ticks(18).release("key.scultech.form").ticks(70).shot("u_hint_worn")
                .server("gone", player -> Forms.clear(player)).ticks(5).shot("u_gone");
        if (net.neoforged.fml.ModList.get().isLoaded("jei")) {
            for (String page : new String[] {"pressing", "welding", "research", "growing"}) {
                script.run(page, mc -> Jei.show(page)).ticks(10).shot("u_jei_" + page);
            }
            List<String> all = new java.util.ArrayList<>();
            script.server("list our recipes", player -> player.level().getServer().getRecipeManager().getRecipes().stream().map(recipe -> recipe.id().identifier())
                    .filter(id -> id.getNamespace().equals("scultech")).forEach(id -> all.add(id.toString()))).ticks(5)
                    .check("JEI knows every recipe", () -> !all.isEmpty() && Jei.missing(all).isEmpty());
        }
        return script;
    }

    private static boolean scene(SceneType type) {
        return ModAttachments.form(net.minecraft.client.Minecraft.getInstance().player).scene().filter(scene -> scene.type() == type).isPresent();
    }

    /** Apart, so that it is only loaded with JEI. */
    private static final class Jei {
        static List<String> missing(List<String> all) {
            var recipes = mezz.jei.common.Internal.getJeiRuntime().getRecipeManager();
            java.util.Set<String> known = new java.util.HashSet<>();
            recipes.createRecipeCategoryLookup().get().forEach(category -> recipes.createRecipeLookup(category.getRecipeType()).get().forEach(recipe -> {
                if (recipe instanceof net.minecraft.world.item.crafting.RecipeHolder<?> holder) known.add(holder.id().identifier().toString());
            }));
            List<String> missing = all.stream().filter(id -> !known.contains(id)).toList();
            com.mojang.logging.LogUtils.getLogger().info("JEI: {} of our {} recipes, missing {}", all.size() - missing.size(), all.size(), missing);
            return missing;
        }

        static void show(String page) {
            var runtime = mezz.jei.common.Internal.getJeiRuntime();
            IRecipeType<?> type = runtime.getRecipeManager().getRecipeType(dev.scultech.SculTech.id(page)).orElseThrow();
            runtime.getRecipesGui().showTypes(List.of(type));
        }
    }
}
