package dev.scultech.research;

import dev.scultech.form.Strain;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** One slot for the vial. It carries the whole research, so there is nothing else to sync. */
public class ResearcherMenu extends AbstractContainerMenu {
    // Buttons. START + ordinal of the strand, PLACE + cell * ORGANS + organ.
    public static final int PULSE = 0, CLEAR = 1, HINT = 2, BRIEFED = 3, START = 10, PLACE = 100, ORGANS = Dish.ORGANS.length();

    public static final int VIAL_X = 40, VIAL_Y = 20, INVENTORY_X = 69, INVENTORY_Y = 150;

    private final Container vial;
    private final @Nullable ResearcherBlockEntity researcher; // null on the client
    /** How many steps can still be shown. The client never learns the solution, so it has to be told. */
    private final DataSlot hintsLeft;

    /** Client side. */
    public ResearcherMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(1), null);
    }

    ResearcherMenu(int containerId, Inventory inventory, Container vial, @Nullable ResearcherBlockEntity researcher) {
        super(Researcher.MENU.get(), containerId);
        this.vial = vial;
        this.researcher = researcher;
        addSlot(new Slot(vial, 0, VIAL_X, VIAL_Y, Slot.Section.INPUT) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Researcher.GENE_VIAL);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        hintsLeft = addDataSlot(researcher == null ? DataSlot.standalone() : new DataSlot() {
            private @Nullable Research counted;
            private int left;

            @Override
            public int get() { // asked every tick, so only counted again when something changed
                Research now = researcher.research();
                if (now != counted) {
                    counted = now;
                    left = now == null ? 0 : now.hintsLeft();
                }
                return left;
            }

            @Override
            public void set(int value) {}
        });
    }

    public int hintsLeft() {
        return hintsLeft.get();
    }

    public ItemStack vial() {
        return vial.getItem(0);
    }

    public @Nullable Research research() {
        return vial().get(Researcher.RESEARCH);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (researcher == null) return false;
        if (button == PULSE) return researcher.pulse(player);
        if (button == CLEAR) return researcher.clear();
        if (button == HINT) return researcher.hint(player);
        if (button == BRIEFED) {
            Researcher.brief(player);
            return true;
        }
        if (button >= PLACE) return researcher.place((button - PLACE) / ORGANS, (button - PLACE) % ORGANS);
        int strain = button - START;
        return strain >= 0 && strain < Strain.values().length && researcher.start(Strain.values()[strain]);
    }

    @Override
    public boolean stillValid(Player player) {
        return researcher != null && Container.stillValidBlockEntity(researcher, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index == 0 ? moveItemStackTo(stack, 1, slots.size(), true) : moveItemStackTo(stack, 0, 1, false);
        boolean putIn = moved && index > 0;
        if (!moved && index > 0) {
            moved = index < 28 ? moveItemStackTo(stack, 28, slots.size(), false) : moveItemStackTo(stack, 1, 28, false);
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return putIn || stack.getCount() == before.getCount() ? ItemStack.EMPTY : before; // empty ends the click: the rest of a stack stays where it is
    }
}
