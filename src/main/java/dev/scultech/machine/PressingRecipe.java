package dev.scultech.machine;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/** One item in, one result out, under the die press. */
public record PressingRecipe(Ingredient ingredient, ItemStackTemplate result, int ticks, int energyPerTick) implements Recipe<SingleRecipeInput> {
    public static final MapCodec<PressingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC.fieldOf("ingredient").forGetter(PressingRecipe::ingredient),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(PressingRecipe::result),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("ticks", 60).forGetter(PressingRecipe::ticks),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("energy_per_tick", 40).forGetter(PressingRecipe::energyPerTick))
            .apply(i, PressingRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PressingRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, PressingRecipe::ingredient,
            ItemStackTemplate.STREAM_CODEC, PressingRecipe::result,
            ByteBufCodecs.VAR_INT, PressingRecipe::ticks,
            ByteBufCodecs.VAR_INT, PressingRecipe::energyPerTick,
            PressingRecipe::new);

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input) {
        return result.create();
    }

    @Override
    public boolean isSpecial() {
        return true; // not for the recipe book
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    @Override
    public RecipeSerializer<PressingRecipe> getSerializer() {
        return Machines.PRESSING_SERIALIZER.get();
    }

    @Override
    public RecipeType<PressingRecipe> getType() {
        return Machines.PRESSING.get();
    }
}
