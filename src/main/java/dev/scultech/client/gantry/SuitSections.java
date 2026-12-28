package dev.scultech.client.gantry;

import com.mojang.serialization.MapCodec;
import dev.scultech.gantry.Gantry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** "scultech:suit_sections" in the suit's item model: 0 a bare core .. 4 (Rivet) or 8 (Starling) finished. */
record SuitSections() implements RangeSelectItemModelProperty {
    static final MapCodec<SuitSections> CODEC = MapCodec.unit(new SuitSections());

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        return Gantry.data(stack).sections();
    }

    @Override
    public MapCodec<SuitSections> type() {
        return CODEC;
    }
}
