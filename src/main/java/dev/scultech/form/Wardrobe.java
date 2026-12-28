package dev.scultech.form;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.machine.SlotItems;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * Server only, saved, never synced.
 *
 * @param suit   the suit item itself while it is worn or folded up on the back, else empty. Folded up it also holds its energy
 * @param armour copies of the armour that was moved to the inventory, to find it again afterwards. NOT a store of items
 */
public record Wardrobe(ItemStack suit, List<ItemStack> armour) {
    public static final Wardrobe EMPTY = new Wardrobe(ItemStack.EMPTY, List.of());

    public static final MapCodec<Wardrobe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("suit", ItemStack.EMPTY).forGetter(Wardrobe::suit),
            SlotItems.STACK.listOf().optionalFieldOf("armour", List.of()).forGetter(Wardrobe::armour)
    ).apply(i, Wardrobe::new));
}
