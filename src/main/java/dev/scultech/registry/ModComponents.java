package dev.scultech.registry;

import dev.scultech.SculTech;
import dev.scultech.form.Growth;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitPaint;
import dev.scultech.form.SymbioteData;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModComponents {
    public static final DeferredRegister.DataComponents TYPES =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SculTech.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SuitData>> SUIT = TYPES.registerComponentType("suit",
            b -> b.persistent(SuitData.CODEC).networkSynchronized(SuitData.STREAM_CODEC).ignoreSwapAnimation());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SymbioteData>> SYMBIOTE = TYPES.registerComponentType("symbiote",
            b -> b.persistent(SymbioteData.CODEC).networkSynchronized(SymbioteData.STREAM_CODEC).ignoreSwapAnimation());

    /** Of a SILT that was taken out: how many it has left. Missing = all, see Nanobots. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> NANOBOTS = TYPES.registerComponentType("nanobots",
            b -> b.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).ignoreSwapAnimation());

    /** What the sculk half of a SculTech suit has learned. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Growth>> GROWTH = TYPES.registerComponentType("growth",
            b -> b.persistent(Growth.CODEC).networkSynchronized(Growth.STREAM_CODEC).ignoreSwapAnimation());

    /** Of a painted suit, beside dyed_color. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SuitPaint.Accents>> SUIT_COLOURS = TYPES.registerComponentType("suit_colours",
            b -> b.persistent(SuitPaint.Accents.CODEC).networkSynchronized(SuitPaint.Accents.STREAM_CODEC).ignoreSwapAnimation());

    private ModComponents() {}
}
