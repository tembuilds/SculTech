package dev.scultech.client.cradle;

import com.mojang.serialization.MapCodec;
import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.Culture;
import dev.scultech.form.Genome;
import dev.scultech.form.SymbioteData;
import dev.scultech.registry.ModComponents;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** "scultech:glow" in item definitions: the glow colour of the symbiote or spore in the stack. */
public record GlowTint() implements ItemTintSource {
    public static final MapCodec<GlowTint> MAP_CODEC = MapCodec.unit(new GlowTint());

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        SymbioteData symbiote = stack.get(ModComponents.SYMBIOTE);
        Culture culture = stack.get(Cradle.CULTURE);
        return 0xFF000000 | (symbiote != null ? symbiote.genome().colour() : culture != null ? culture.colour() : Genome.DEFAULT_COLOUR);
    }

    @Override
    public MapCodec<GlowTint> type() {
        return MAP_CODEC;
    }
}
