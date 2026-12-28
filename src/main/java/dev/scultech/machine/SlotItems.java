package dev.scultech.machine;

import com.mojang.serialization.Codec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/** Slots that keep their number and order when a saved item no longer exists, for example after its mod was removed. */
public class SlotItems extends ItemStacksResourceHandler {
    /** An item that cannot be read becomes an empty stack instead of spoiling everything saved next to it. */
    public static final Codec<ItemStack> STACK = ItemStack.OPTIONAL_CODEC.orElse(ItemStack.EMPTY);

    public SlotItems(int size) {
        super(size);
    }

    @Override
    public void deserialize(ValueInput input) {
        input.read(VALUE_IO_KEY, STACK.listOf()).ifPresent(saved -> {
            for (int i = 0; i < size(); i++) {
                ItemStack stack = i < saved.size() ? saved.get(i) : ItemStack.EMPTY;
                stacks.set(i, stack);
            }
        });
    }
}
