package dev.scultech.machine;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public class LaserFocuserMenu extends WorkMenu {
    /** Three inputs below each other, the output on the right. */
    public static final int IN_X = 26, IN_Y = 23, OUT_X = 116, OUT_Y = 41;

    public LaserFocuserMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainerData(DATA_COUNT), null);
    }

    LaserFocuserMenu(int id, Inventory inventory, ContainerData data, @Nullable LaserFocuserBlockEntity focuser) {
        super(Machines.LASER_FOCUSER_MENU.get(), id, inventory, data, focuser, new SlotAt(IN_X, IN_Y, Slot.Section.INPUT), new SlotAt(IN_X, IN_Y + 18, Slot.Section.INPUT),
                new SlotAt(IN_X, IN_Y + 36, Slot.Section.INPUT), new SlotAt(OUT_X, OUT_Y, Slot.Section.RESULT));
    }

    @Override
    protected boolean mayPlace(Player player, ItemStack stack) {
        return LaserFocuserBlockEntity.isFocusable(player.level(), stack);
    }

    /** Onto the same kind first, then into a free slot: each kind has only one. */
    @Override
    protected boolean moveIn(ItemStack stack) {
        for (int slot = 0; slot < LaserFocuserBlockEntity.INPUTS; slot++) {
            if (ItemStack.isSameItemSameComponents(slots.get(slot).getItem(), stack)) return moveItemStackTo(stack, slot, slot + 1, false);
        }
        return moveItemStackTo(stack, 0, LaserFocuserBlockEntity.INPUTS, false);
    }
}
