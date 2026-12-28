package dev.scultech.machine;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** One gem on the left, its copies on the right. {@link #use()} is the ichor the copy costs in all, or -1. */
public class IchorGeodeMenu extends WorkMenu {
    public static final int GEM_X = 24, OUT_X = 116, SLOT_Y = 41;

    public IchorGeodeMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainerData(DATA_COUNT), null);
    }

    IchorGeodeMenu(int id, Inventory inventory, ContainerData data, @Nullable IchorGeodeBlockEntity geode) {
        super(Machines.ICHOR_GEODE_MENU.get(), id, inventory, data, geode, new SlotAt(GEM_X, SLOT_Y, Slot.Section.INPUT), new SlotAt(OUT_X, SLOT_Y, Slot.Section.RESULT));
    }

    @Override
    protected boolean mayPlace(Player player, ItemStack stack) {
        return stack.is(CrystalRecipe.GEMS);
    }

    @Override
    protected int most(int slot) {
        return slot == IchorGeodeBlockEntity.GEM ? 1 : super.most(slot);
    }
}
