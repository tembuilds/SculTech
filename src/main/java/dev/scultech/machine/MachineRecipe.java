package dev.scultech.machine;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/** One entry in the list of a machine that looks through the list itself. Lists are recipes, so that data packs can change them. */
public interface MachineRecipe extends Recipe<SingleRecipeInput> {
    ItemStackTemplate result();

    @Override
    default boolean matches(SingleRecipeInput input, Level level) {
        return false;
    }

    @Override
    default ItemStack assemble(SingleRecipeInput input) {
        return result().create();
    }

    @Override
    default boolean isSpecial() {
        return true; // not for the recipe book
    }

    @Override
    default boolean showNotification() {
        return false;
    }

    @Override
    default String group() {
        return "";
    }

    @Override
    default PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    default RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }
}
