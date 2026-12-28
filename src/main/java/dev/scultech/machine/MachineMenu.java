package dev.scultech.machine;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import org.jspecify.annotations.Nullable;

/** The machine's slots first (index = slot in the handler), then the player's. Numbers travel as data slots. */
public abstract class MachineMenu extends AbstractContainerMenu {
    public static final int INVENTORY_Y = 94;

    protected final ContainerData data;
    private final @Nullable MachineBlockEntity machine; // null on the client
    private final int own;

    protected MachineMenu(MenuType<?> type, int id, Inventory inventory, ContainerData data, @Nullable MachineBlockEntity machine, SlotAt... slots) {
        super(type, id);
        this.data = data;
        this.machine = machine;
        own = slots.length;
        ItemStacksResourceHandler items = machine != null ? machine.items : new ItemStacksResourceHandler(own);
        for (int i = 0; i < own; i++) {
            SlotAt at = slots[i];
            int index = i;
            addSlot(new ResourceHandlerSlot(items, items::set, i, at.x, at.y, at.section) {
                @Override
                public boolean mayPlace(ItemStack stack) { // the same answer on both sides, without a block entity
                    return at.section != Section.RESULT && MachineMenu.this.mayPlace(inventory.player, stack);
                }

                @Override
                public int getMaxStackSize() {
                    return Math.min(most(index), super.getMaxStackSize());
                }

                @Override
                public int getMaxStackSize(ItemStack stack) {
                    return Math.min(most(index), super.getMaxStackSize(stack));
                }
            });
        }
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        addDataSlots(data);
    }

    protected record SlotAt(int x, int y, Slot.Section section) {}

    protected abstract boolean mayPlace(Player player, ItemStack stack);

    /** How many of anything players may put into this slot. */
    protected int most(int slot) {
        return Integer.MAX_VALUE;
    }

    /** Shift-click from the inventory. */
    protected boolean moveIn(ItemStack stack) {
        return moveItemStackTo(stack, 0, 1, false);
    }

    @Override
    public boolean stillValid(Player player) {
        return machine != null && Container.stillValidBlockEntity(machine, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int hotbar = slots.size() - 9;
        boolean moved = index < own ? moveItemStackTo(stack, own, slots.size(), true)
                : mayPlace(player, stack) && moveIn(stack)
                || (index < hotbar ? moveItemStackTo(stack, hotbar, slots.size(), false) : moveItemStackTo(stack, own, hotbar, false));
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged(); // a ResourceHandlerSlot hands out copies: this writes the changed copy back
        slot.onTake(player, before);
        return before;
    }
}
