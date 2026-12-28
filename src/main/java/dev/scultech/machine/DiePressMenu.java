package dev.scultech.machine;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public class DiePressMenu extends MachineMenu {
    public static final int ENERGY = 0, PROGRESS = 1, TOTAL = 2, USE = 3, DATA_COUNT = 4;
    public static final int IN_X = 48, OUT_X = 116, SLOT_Y = 41;

    public DiePressMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainerData(DATA_COUNT), null);
    }

    DiePressMenu(int id, Inventory inventory, ContainerData data, @Nullable DiePressBlockEntity press) {
        super(Machines.DIE_PRESS_MENU.get(), id, inventory, data, press,
                new SlotAt(IN_X, SLOT_Y, Slot.Section.INPUT), new SlotAt(OUT_X, SLOT_Y, Slot.Section.RESULT));
    }

    @Override
    protected boolean mayPlace(Player player, ItemStack stack) {
        return DiePressBlockEntity.isPressable(player.level(), stack);
    }

    public int energy() {
        return data.get(ENERGY);
    }

    public int progress() {
        return data.get(PROGRESS);
    }

    public int total() {
        return Math.max(1, data.get(TOTAL));
    }

    /** FE per tick right now, 0 while it stands still, -1 while it waits for more energy. */
    public int use() {
        return data.get(USE);
    }
}
