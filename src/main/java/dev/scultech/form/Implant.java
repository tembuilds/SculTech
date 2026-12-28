package dev.scultech.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.machine.SlotItems;
import java.util.Map;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * What lives in a player with {@link Host#NANITES}. Server only, saved, never synced. Changed by {@link Implanting} and {@link Deploying} only.
 *
 * @param item   the implant itself, with its modules, colours and energy. Not to be changed: work on a copy. While it is deployed the energy is in the
 *               {@link Vitals} and here is none: ask {@link Implanting#current}
 * @param armour what the wearer had on when it was deployed. The pieces themselves, they are nowhere else
 */
public record Implant(ItemStack item, Map<EquipmentSlot, ItemStack> armour) {
    public static final Implant EMPTY = new Implant(ItemStack.EMPTY, Map.of());

    public static final MapCodec<Implant> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("item", ItemStack.EMPTY).forGetter(Implant::item),
            Codec.unboundedMap(EquipmentSlot.CODEC, SlotItems.STACK).optionalFieldOf("armour", Map.of()).forGetter(Implant::armour)
    ).apply(i, Implant::new));

    Implant withItem(ItemStack other) {
        return new Implant(other, armour);
    }

    Implant withArmour(Map<EquipmentSlot, ItemStack> pieces) {
        return new Implant(item, Map.copyOf(pieces));
    }
}
