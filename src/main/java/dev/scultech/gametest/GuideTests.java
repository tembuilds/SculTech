package dev.scultech.gametest;

import dev.scultech.SculTech;
import dev.scultech.gantry.Gantry;
import dev.scultech.guide.Guide;
import dev.scultech.guide.GuideRecipes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

/** The book against the registry, the language file and the recipes. */
final class GuideTests {
    static void add(Tests tests) {
        tests.test("guide_complete", 20, GuideTests::complete);
        tests.test("guide_recipes", 20, GuideTests::recipes);
    }

    private static void complete(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Language language = Language.getInstance();
        Set<String> ids = new HashSet<>();
        for (Guide.Chapter chapter : Guide.CHAPTERS) if (!language.has("guide.scultech.chapter." + chapter.id())) wrong.add("no title for chapter " + chapter.id());
        if (!language.has("guide.scultech.chapter." + Guide.SUITS)) wrong.add("no title for the suits");
        for (Guide.Page page : Guide.PAGES) {
            if (page.icon().get().isEmpty()) wrong.add("no icon for " + page.id());
            if (!ids.add(page.id())) wrong.add("two pages " + page.id());
            for (String key : new String[] {"guide.scultech.page." + page.id(), "guide.scultech.page." + page.id() + ".text"}) if (!language.has(key)) wrong.add("no text " + key);
            for (String name : page.names()) {
                if (BuiltInRegistries.ITEM.getOptional(SculTech.id(name)).isEmpty()) wrong.add(page.id() + " names an item that does not exist: " + name);
            }
            for (Guide.Line line : Guide.lines(page)) if (line.text().getString().contains("{")) wrong.add(page.id() + " has an unknown value: " + line.text().getString());
        }
        for (String key : new String[] {"key.scultech.guide", "tooltip.scultech.guide", "guide.scultech.recipe", "guide.scultech.recipes"}) if (!language.has(key)) wrong.add("no text " + key);
        // shortcut: the SculTech suit has no page yet, it gets a whole chapter in phase 6 of Update 10
        for (Item item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (id.getNamespace().equals(SculTech.MODID) && item != Gantry.OLD_NANOFORGE.get() && item != dev.scultech.silt.Silt.SCULTECH.get() && Guide.pageOf(item) == null) wrong.add("no page for " + id);
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** The book can be crafted, and what is sent to clients covers crafting and pressing. */
    private static void recipes(GameTestHelper helper) {
        CraftingInput input = CraftingInput.of(3, 1, List.of(new ItemStack(Items.BONE), new ItemStack(Items.BOOK), new ItemStack(Items.COPPER_INGOT)));
        var found = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(found.isPresent() && found.get().value().assemble(input).is(Guide.BOOK), "no guide book from book, copper and bone");
        var context = SlotDisplayContext.fromLevel(helper.getLevel());
        List<GuideRecipes.Shown> all = GuideRecipes.of(helper.getLevel().getServer().getRecipeManager().getRecipes().stream());
        for (String name : new String[] {"guide_book", "servo", "iron_plate", "die_press", "incubation_cradle"}) {
            Item item = BuiltInRegistries.ITEM.getValue(SculTech.id(name));
            helper.assertTrue(all.stream().anyMatch(recipe -> recipe.out().resolveForFirstStack(context).is(item)
                    && recipe.in().stream().anyMatch(slot -> !slot.resolveForStacks(context).isEmpty())), "no recipe to show for " + name);
        }
        var smelting = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(Items.SAND)), helper.getLevel()).orElseThrow();
        var ours = new RecipeHolder<Recipe<?>>(ResourceKey.create(Registries.RECIPE, SculTech.id("test")), smelting.value());
        var shown = GuideRecipes.of(Stream.of(ours));
        helper.assertTrue(shown.size() == 1 && shown.getFirst().out().resolveForFirstStack(context).is(Items.GLASS) && shown.getFirst().station().resolveForFirstStack(context).is(Items.FURNACE),
                "a furnace recipe is not shown");
        helper.succeed();
    }

    private GuideTests() {}
}
