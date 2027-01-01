package dev.scultech.gametest;

import dev.scultech.SculTech;
import dev.scultech.machine.CrystalRecipe;
import dev.scultech.machine.DrillingRecipe;
import dev.scultech.machine.FocusingRecipe;
import dev.scultech.machine.MachineRecipe;
import dev.scultech.machine.Machines;
import dev.scultech.machine.PressingRecipe;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.jspecify.annotations.Nullable;

/** Can everything be made, starting with nothing of ours? */
final class ComponentTests {
    /** Found, grown or researched, never crafted. Creative blocks are recognised by their name. */
    private static final Set<String> NOT_CRAFTED = Set.of("nanoforge", "lifted_spawner", "symbiote_spore", "symbiote", "ichor_bucket", "dna_sample",
            "silt_implant", // the nanobot fabricator makes it inside the player
            "scultech_suit");


    /** needs: any one item of each set. machine: null for a crafting table or a furnace. */
    private record Step(String id, List<Set<Item>> needs, Item makes, @Nullable Item machine) {}

    static void add(Tests tests) {
        tests.test("components_recipe_graph", 20, ComponentTests::graph);
    }

    private static boolean ours(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(SculTech.MODID);
    }

    private static List<Step> steps(GameTestHelper helper) {
        var context = SlotDisplayContext.fromLevel(helper.getLevel());
        List<Step> steps = new ArrayList<>();
        for (RecipeHolder<?> holder : helper.getLevel().recipeAccess().getRecipes()) {
            String id = holder.id().identifier().toString();
            if (!id.startsWith(SculTech.MODID + ":") || holder.value() instanceof CrystalRecipe) continue; // needs one to make another
            Item machine = switch (holder.value()) {
                case PressingRecipe press -> Machines.DIE_PRESS_ITEM.get();
                case FocusingRecipe focus -> Machines.LASER_FOCUSER_ITEM.get();
                case DrillingRecipe ore -> Machines.CORE_DRILL_ITEM.get();
                default -> null;
            };
            boolean fromNothing = holder.value() instanceof DrillingRecipe;
            List<Ingredient> ingredients = holder.value() instanceof PressingRecipe pressing ? List.of(pressing.ingredient())
                    : holder.value() instanceof FocusingRecipe focusing ? focusing.ingredients().stream().map(SizedIngredient::ingredient).toList() : holder.value().placementInfo().ingredients();
            List<ItemStack> results = holder.value() instanceof PressingRecipe pressing ? List.of(pressing.result().create()) : holder.value() instanceof MachineRecipe made ? List.of(made.result().create())
                    : holder.value().display().stream().map(RecipeDisplay::result).map(slot -> slot.resolveForFirstStack(context)).toList();
            helper.assertTrue(ingredients.isEmpty() == fromNothing && !results.isEmpty() && !results.getFirst().isEmpty(), "cannot read " + id);
            List<Set<Item>> needs = ingredients.stream().<Set<Item>>map(i -> new HashSet<>(i.items().map(Holder::value).toList())).toList();
            steps.add(new Step(id, needs, results.getFirst().getItem(), machine));
        }
        return steps;
    }

    /** Adds to what there is until nothing new comes of it. Whatever is not ours counts as there. */
    private static void craftAll(List<Step> steps, Set<Item> made, boolean machines) {
        boolean more = true;
        while (more) {
            more = false;
            for (Step step : steps) {
                if (step.machine != null && !(machines && made.contains(step.machine))) continue;
                if (step.needs.stream().allMatch(any -> any.stream().anyMatch(item -> !ours(item) || made.contains(item)))) more |= made.add(step.makes);
            }
        }
    }

    private static void graph(GameTestHelper helper) {
        List<Step> steps = steps(helper);
        Set<Item> made = new HashSet<>();
        craftAll(steps, made, false);
        for (var needed : List.of(Machines.THERMAL_DYNAMO_ITEM, Machines.FLUX_CONDUIT_ITEM, Machines.DIE_PRESS_ITEM)) {
            helper.assertTrue(made.contains(needed.get()), needed.getId() + " cannot be made without a machine");
        }
        craftAll(steps, made, true);

        for (Step step : steps) {
            for (Set<Item> any : step.needs) {
                helper.assertTrue(any.stream().anyMatch(item -> !ours(item) || made.contains(item)), step.id + " needs one of " + any + ", which nobody can make");
            }
            circle(helper, steps, step.makes, new ArrayList<>());
        }
        for (Item item : BuiltInRegistries.ITEM) {
            if (!ours(item)) continue;
            String name = BuiltInRegistries.ITEM.getKey(item).getPath();
            boolean without = NOT_CRAFTED.contains(name) || name.startsWith("creative_");
            helper.assertTrue(made.contains(item) != without, name + (without ? " has a recipe but should not" : " cannot be made"));
        }
        helper.succeed();
    }

    /** Follows the ingredients down. Fails when something is needed for itself. */
    private static void circle(GameTestHelper helper, List<Step> steps, Item item, List<Item> path) {
        helper.assertFalse(path.contains(item), "a circle: " + path + " needs " + item);
        path.add(item);
        for (Step step : steps) {
            if (step.makes != item) continue;
            for (Set<Item> any : step.needs) for (Item need : any) if (ours(need)) circle(helper, steps, need, path);
        }
        path.removeLast();
    }

    private ComponentTests() {}
}
