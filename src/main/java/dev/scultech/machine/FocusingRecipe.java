package dev.scultech.machine;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.ModConfig;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** Up to three kinds of items that the laser focuser melts into one. */
public record FocusingRecipe(List<SizedIngredient> ingredients, ItemStackTemplate result, int ticks, int energyPerTick) implements MachineRecipe {
    public static final MapCodec<FocusingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            SizedIngredient.NESTED_CODEC.listOf(1, LaserFocuserBlockEntity.INPUTS).fieldOf("ingredients").forGetter(FocusingRecipe::ingredients),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(FocusingRecipe::result),
            ExtraCodecs.POSITIVE_INT.fieldOf("ticks").forGetter(FocusingRecipe::ticks),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("energy_per_tick").forGetter(FocusingRecipe::energyPerTick))
            .apply(i, FocusingRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, FocusingRecipe> STREAM_CODEC = StreamCodec.composite(
            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), FocusingRecipe::ingredients,
            ItemStackTemplate.STREAM_CODEC, FocusingRecipe::result,
            ByteBufCodecs.VAR_INT, FocusingRecipe::ticks,
            ByteBufCodecs.VAR_INT, FocusingRecipe::energyPerTick,
            FocusingRecipe::new);

    /** FE per tick as the config wants it. */
    public int cost() {
        return (int) Math.min(LaserFocuserBlockEntity.CAPACITY / LaserFocuserBlockEntity.RESERVE, Math.round(energyPerTick * ModConfig.SYNCED.focuserEnergy.get()));
    }

    @Override
    public RecipeSerializer<FocusingRecipe> getSerializer() {
        return Machines.FOCUSING_SERIALIZER.get();
    }

    @Override
    public RecipeType<FocusingRecipe> getType() {
        return Machines.FOCUSING.get();
    }
}
