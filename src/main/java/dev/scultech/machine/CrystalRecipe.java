package dev.scultech.machine;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import org.jspecify.annotations.Nullable;

/**
 * What copies of a gem cost in an ichor crystallarium. Which gems it takes is up to {@link #GEMS} alone: one that is in the tag but has no recipe costs
 * what the config says.
 */
public record CrystalRecipe(ItemStackTemplate result, int baseIchor, int baseTicks) implements MachineRecipe {
    public static final MapCodec<CrystalRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(CrystalRecipe::result),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("ichor").forGetter(CrystalRecipe::baseIchor),
            ExtraCodecs.POSITIVE_INT.fieldOf("ticks").forGetter(CrystalRecipe::baseTicks))
            .apply(i, CrystalRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, CrystalRecipe> STREAM_CODEC = StreamCodec.composite(
            ItemStackTemplate.STREAM_CODEC, CrystalRecipe::result,
            ByteBufCodecs.VAR_INT, CrystalRecipe::baseIchor,
            ByteBufCodecs.VAR_INT, CrystalRecipe::baseTicks,
            CrystalRecipe::new);

    public static final TagKey<Item> GEMS = TagKey.create(Registries.ITEM, SculTech.id("crystallarium_gems"));

    /** What this gem costs. Null: the machine does not take it. */
    public static @Nullable RecipeHolder<CrystalRecipe> of(RecipeMap recipes, ItemStack gem) {
        if (!gem.is(GEMS)) return null;
        RecipeHolder<CrystalRecipe> found = null;
        for (RecipeHolder<CrystalRecipe> recipe : recipes.byType(Machines.CRYSTAL_GROWING.get())) {
            // Two for one gem: always the same of them, whatever order they were loaded in.
            if (gem.is(recipe.value().result.item()) && (found == null || recipe.id().identifier().compareTo(found.id().identifier()) < 0)) found = recipe;
        }
        if (found != null) return found;
        Identifier item = BuiltInRegistries.ITEM.getKey(gem.getItem());
        return new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, SculTech.id("gem/" + item.getNamespace() + "/" + item.getPath())),
                new CrystalRecipe(new ItemStackTemplate(gem.getItem()), ModConfig.SYNCED.gemIchor.get(), ModConfig.SYNCED.gemTicks.get()));
    }

    /** One for each gem, the cheapest first. */
    public static List<RecipeHolder<CrystalRecipe>> all(RecipeMap recipes) {
        List<RecipeHolder<CrystalRecipe>> found = new ArrayList<>();
        for (Holder<Item> gem : BuiltInRegistries.ITEM.getTagOrEmpty(GEMS)) found.add(of(recipes, new ItemStack(gem)));
        return found.stream().sorted(Comparator.<RecipeHolder<CrystalRecipe>>comparingInt(recipe -> recipe.value().baseIchor).thenComparing(recipe -> recipe.id().identifier())).toList();
    }

    /** Copies made at a time. */
    public int count() {
        return result.count();
    }

    /** mB for one time. */
    public int ichor() {
        return (int) Math.round(baseIchor * ModConfig.SYNCED.geodeIchor.get());
    }

    public int ticks() {
        return (int) Math.max(1, Math.round(baseTicks * ModConfig.SYNCED.geodeTime.get()));
    }

    @Override
    public RecipeSerializer<CrystalRecipe> getSerializer() {
        return Machines.CRYSTAL_GROWING_SERIALIZER.get();
    }

    @Override
    public RecipeType<CrystalRecipe> getType() {
        return Machines.CRYSTAL_GROWING.get();
    }
}
