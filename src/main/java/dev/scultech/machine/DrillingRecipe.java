package dev.scultech.machine;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/** An ore a core drill can bring up. One of weight 2 comes twice as often as one of weight 1. */
public record DrillingRecipe(ItemStackTemplate result, int weight) implements MachineRecipe {
    public static final MapCodec<DrillingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(DrillingRecipe::result),
            ExtraCodecs.intRange(1, 1_000_000).fieldOf("weight").forGetter(DrillingRecipe::weight))
            .apply(i, DrillingRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, DrillingRecipe> STREAM_CODEC = StreamCodec.composite(
            ItemStackTemplate.STREAM_CODEC, DrillingRecipe::result,
            ByteBufCodecs.VAR_INT, DrillingRecipe::weight,
            DrillingRecipe::new);

    @Override
    public RecipeSerializer<DrillingRecipe> getSerializer() {
        return Machines.DRILLING_SERIALIZER.get();
    }

    @Override
    public RecipeType<DrillingRecipe> getType() {
        return Machines.DRILLING.get();
    }
}
